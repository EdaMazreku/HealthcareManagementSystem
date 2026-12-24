package com.healthcare.healthcare_management_system.service;

import com.healthcare.healthcare_management_system.entity.Role;
import com.healthcare.healthcare_management_system.entity.User;
import com.healthcare.healthcare_management_system.repository.PatientRepository;
import com.healthcare.healthcare_management_system.repository.RoleRepository;
import com.healthcare.healthcare_management_system.repository.UserRepository;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class UserService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile(
                    "^[A-Z0-9.!#$%&'*+/=?^_`{|}~-]+@" +
                            "[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?" +
                            "(?:\\.[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?)+$",
                    Pattern.CASE_INSENSITIVE
            );

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PatientRepository patientRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<User> getUserById(Long id) {

        if (id == null) {
            return Optional.empty();
        }

        return userRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<User> getUserByEmail(String email) {

        if (email == null || email.isBlank()) {
            return Optional.empty();
        }

        return userRepository.findByEmailIgnoreCase(
                normalizeEmail(email));
    }

    // Register a new patient account with an encrypted password.
    @Transactional
    public User registerUser(User user) {

        validateUser(user);

        String email = normalizeEmail(user.getEmail());

        if (emailExistsNormalized(email)) {
            throw new IllegalArgumentException(
                    "Email is already registered.");
        }

        if (user.getPassword() == null ||
                user.getPassword().isBlank()) {

            throw new IllegalArgumentException(
                    "Password is required.");
        }

        validatePassword(user.getPassword());

        // Public registration is restricted to PATIENT accounts.
        Role patientRole = roleRepository.findByNameIgnoreCase("PATIENT")
                .orElseThrow(() ->
                        new IllegalStateException(
                                "PATIENT role not found."));

        user.setId(null);
        user.setFirstName(user.getFirstName().trim());
        user.setLastName(user.getLastName().trim());
        user.setEmail(email);
        user.setRole(patientRole);
        user.setActive(true);
        user.setPassword(
                passwordEncoder.encode(user.getPassword()));

        return userRepository.save(user);
    }

    // Update user details without changing the existing password or role.
    @Transactional
    public User updateUser(Long id, User updatedUser) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "User ID is required.");
        }

        validateUser(updatedUser);

        User existingUser = userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found with ID: " + id));

        String email = normalizeEmail(updatedUser.getEmail());

        if (userRepository.existsByEmailIgnoreCaseAndIdNot(
                email, id)) {

            throw new IllegalArgumentException(
                    "Email is already used by another user.");
        }

        // Prevent role changes through this general-purpose service.
        if (updatedUser.getRole() != null &&
                (existingUser.getRole() == null ||
                        !existingUser.getRole().getName().equalsIgnoreCase(
                                updatedUser.getRole().getName()))) {

            throw new IllegalArgumentException(
                    "User role cannot be changed through this service.");
        }

        existingUser.setFirstName(updatedUser.getFirstName().trim());
        existingUser.setLastName(updatedUser.getLastName().trim());
        existingUser.setEmail(email);

        // Password is intentionally not changed here.
        // Use changePassword() for password updates.

        return userRepository.save(existingUser);
    }

    // Change password using BCrypt.
    @Transactional
    public void changePassword(Long id, String newPassword) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "User ID is required.");
        }

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found with ID: " + id));

        validatePassword(newPassword);

        user.setPassword(
                passwordEncoder.encode(newPassword));

        userRepository.save(user);
    }

    // Deactivate a user account safely.
    @Transactional
    public void deactivateUser(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "User ID is required.");
        }

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found with ID: " + id));

        if (!user.isActive()) {
            return;
        }

        if (user.getRole() != null &&
                "ADMIN".equalsIgnoreCase(user.getRole().getName())) {

            preventSelfDeactivation(user);
            preventLastActiveAdminDeactivation();
        }

        user.setActive(false);
        userRepository.save(user);

        // Synchronize the linked patient profile.
        patientRepository.findByUserId(user.getId())
                .ifPresent(patient -> {
                    patient.setActive(false);
                    patientRepository.save(patient);
                });
    }

    // Delete a user account only if no patient profile is linked.
    @Transactional
    public void deleteUser(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "User ID is required.");
        }

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found with ID: " + id));

        if (user.getRole() != null &&
                "ADMIN".equalsIgnoreCase(user.getRole().getName())) {

            throw new IllegalArgumentException(
                    "Administrator accounts cannot be deleted.");
        }

        if (patientRepository.findByUserId(id).isPresent()) {
            throw new IllegalArgumentException(
                    "This user has a linked patient profile. " +
                            "Deactivate the account instead of deleting it.");
        }

        userRepository.delete(user);
    }

    @Transactional(readOnly = true)
    public boolean emailExists(String email) {

        if (email == null || email.isBlank()) {
            return false;
        }

        return emailExistsNormalized(normalizeEmail(email));
    }

    private boolean emailExistsNormalized(String normalizedEmail) {
        return userRepository.existsByEmailIgnoreCase(normalizedEmail);
    }

    private void preventSelfDeactivation(User user) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null ||
                !authentication.isAuthenticated()) {
            return;
        }

        String currentEmail = authentication.getName();

        if (currentEmail != null &&
                normalizeEmail(currentEmail).equals(
                        normalizeEmail(user.getEmail()))) {

            throw new IllegalArgumentException(
                    "You cannot deactivate your own administrator account.");
        }
    }

    private void preventLastActiveAdminDeactivation() {

        long activeAdmins =
                userRepository.countByRole_NameIgnoreCaseAndActiveTrue(
                        "ADMIN");

        if (activeAdmins <= 1) {
            throw new IllegalArgumentException(
                    "The last active administrator cannot be deactivated.");
        }
    }

    // Validate user information.
    private void validateUser(User user) {

        if (user == null) {
            throw new IllegalArgumentException(
                    "User information is required.");
        }

        if (user.getFirstName() == null ||
                user.getFirstName().isBlank()) {

            throw new IllegalArgumentException(
                    "First name is required.");
        }

        if (user.getLastName() == null ||
                user.getLastName().isBlank()) {

            throw new IllegalArgumentException(
                    "Last name is required.");
        }

        if (user.getFirstName().trim().length() > 100) {
            throw new IllegalArgumentException(
                    "First name cannot exceed 100 characters.");
        }

        if (user.getLastName().trim().length() > 100) {
            throw new IllegalArgumentException(
                    "Last name cannot exceed 100 characters.");
        }

        if (user.getEmail() == null ||
                user.getEmail().isBlank()) {

            throw new IllegalArgumentException(
                    "Email is required.");
        }

        String email = normalizeEmail(user.getEmail());

        if (email.length() > 254 ||
                !EMAIL_PATTERN.matcher(email).matches()) {

            throw new IllegalArgumentException(
                    "Please enter a valid email address.");
        }
    }

    private void validatePassword(String password) {

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException(
                    "Password is required.");
        }

        if (password.length() < 8) {
            throw new IllegalArgumentException(
                    "Password must contain at least 8 characters.");
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
