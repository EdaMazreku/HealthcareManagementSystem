package com.healthcare.healthcare_management_system.service;

import com.healthcare.healthcare_management_system.entity.Doctor;
import com.healthcare.healthcare_management_system.entity.Patient;
import com.healthcare.healthcare_management_system.entity.Role;
import com.healthcare.healthcare_management_system.entity.Specialty;
import com.healthcare.healthcare_management_system.entity.User;
import com.healthcare.healthcare_management_system.repository.DoctorRepository;
import com.healthcare.healthcare_management_system.repository.PatientRepository;
import com.healthcare.healthcare_management_system.repository.RoleRepository;
import com.healthcare.healthcare_management_system.repository.SpecialtyRepository;
import com.healthcare.healthcare_management_system.repository.UserRepository;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class UserManagementService {

    private static final List<String> ALLOWED_ROLES =
            List.of("ADMIN", "DOCTOR", "PATIENT");

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile(
                    "^[A-Z0-9.!#$%&'*+/=?^_`{|}~-]+@" +
                            "[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?" +
                            "(?:\\.[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?)+$",
                    Pattern.CASE_INSENSITIVE
            );

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final SpecialtyRepository specialtyRepository;
    private final PasswordEncoder passwordEncoder;

    public UserManagementService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            SpecialtyRepository specialtyRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.specialtyRepository = specialtyRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<User> searchUsers(String keyword) {

        if (keyword == null || keyword.isBlank()) {
            return getAllUsers();
        }

        String search = keyword.trim();

        return userRepository
                .findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
                        search, search, search);
    }

    @Transactional(readOnly = true)
    public User getUserById(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "User ID is required.");
        }

        return userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found with ID: " + id));
    }

    @Transactional
    public User createUser(
            User user,
            Long specialtyId,
            String phone,
            LocalDate dateOfBirth,
            String address) {

        validateUserData(user);
        validateProfileData(phone, dateOfBirth, address);

        String email = normalizeEmail(user.getEmail());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException(
                    "Email is already used by another user.");
        }

        if (user.getPassword() == null ||
                user.getPassword().isBlank()) {

            throw new IllegalArgumentException(
                    "Password is required.");
        }

        validatePassword(user.getPassword());

        Role role = getAllowedRole(user.getRole());

        user.setFirstName(user.getFirstName().trim());
        user.setLastName(user.getLastName().trim());
        user.setEmail(email);
        user.setRole(role);
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        User savedUser = userRepository.save(user);

        synchronizeProfile(
                savedUser,
                null,
                specialtyId,
                phone,
                dateOfBirth,
                address);

        return savedUser;
    }

    @Transactional
    public User updateUser(
            Long id,
            User updatedUser,
            Long specialtyId,
            String phone,
            LocalDate dateOfBirth,
            String address,
            String newPassword) {

        validateUserData(updatedUser);
        validateProfileData(phone, dateOfBirth, address);

        User existingUser = getUserById(id);

        String email = normalizeEmail(updatedUser.getEmail());

        if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new IllegalArgumentException(
                    "Email is already used by another user.");
        }

        Role newRole = getAllowedRole(updatedUser.getRole());

        String oldRoleName = existingUser.getRole() == null
                ? ""
                : existingUser.getRole().getName();

        String newRoleName = newRole.getName();

        boolean leavingAdminRole =
                "ADMIN".equalsIgnoreCase(oldRoleName) &&
                        !"ADMIN".equalsIgnoreCase(newRoleName);

        boolean deactivating =
                existingUser.isActive() && !updatedUser.isActive();

        if (leavingAdminRole || deactivating) {
            preventSelfModification(existingUser);
            preventLastActiveAdminChange(existingUser);
        }

        String oldEmail = normalizeEmail(existingUser.getEmail());

        existingUser.setFirstName(updatedUser.getFirstName().trim());
        existingUser.setLastName(updatedUser.getLastName().trim());
        existingUser.setEmail(email);
        existingUser.setRole(newRole);
        existingUser.setActive(updatedUser.isActive());

        if (newPassword != null && !newPassword.isBlank()) {
            validatePassword(newPassword);
            existingUser.setPassword(
                    passwordEncoder.encode(newPassword));
        }

        User savedUser = userRepository.save(existingUser);

        synchronizeProfile(
                savedUser,
                oldEmail,
                specialtyId,
                phone,
                dateOfBirth,
                address);

        return savedUser;
    }

    @Transactional
    public void changeUserStatus(Long id, boolean active) {

        User user = getUserById(id);

        if (user.isActive() == active) {
            return;
        }

        if (!active && user.getRole() != null &&
                "ADMIN".equalsIgnoreCase(user.getRole().getName())) {

            preventSelfModification(user);
            preventLastActiveAdminChange(user);
        }

        user.setActive(active);
        userRepository.save(user);

        updateExistingProfilesStatus(user, active);
    }

    private void synchronizeProfile(
            User user,
            String oldEmail,
            Long specialtyId,
            String phone,
            LocalDate dateOfBirth,
            String address) {

        String roleName = user.getRole().getName();

        if ("PATIENT".equalsIgnoreCase(roleName)) {

            synchronizePatient(
                    user, oldEmail, phone, dateOfBirth, address);

            deactivateDoctorProfile(oldEmail, user.getEmail());

        } else if ("DOCTOR".equalsIgnoreCase(roleName)) {

            synchronizeDoctor(
                    user, oldEmail, specialtyId, phone);

            deactivatePatientProfile(user);

        } else {

            deactivatePatientProfile(user);
            deactivateDoctorProfile(oldEmail, user.getEmail());
        }
    }

    private void synchronizePatient(
            User user,
            String oldEmail,
            String phone,
            LocalDate dateOfBirth,
            String address) {

        Patient patient = patientRepository.findByUserId(user.getId())
                .orElse(null);

        if (patient == null) {
            patient = findPatientByEmail(user.getEmail());
        }

        if (patient == null && oldEmail != null) {
            patient = findPatientByEmail(oldEmail);
        }

        if (patient != null &&
                patient.getUser() != null &&
                !patient.getUser().getId().equals(user.getId())) {

            throw new IllegalArgumentException(
                    "This patient profile belongs to another user.");
        }

        if (patient == null) {
            patient = new Patient();
        }

        patient.setFirstName(user.getFirstName());
        patient.setLastName(user.getLastName());
        patient.setEmail(user.getEmail());
        patient.setActive(user.isActive());
        patient.setUser(user);

        if (phone != null) {
            patient.setPhone(phone.trim().isEmpty() ? null : phone.trim());
        }

        if (dateOfBirth != null) {
            patient.setDateOfBirth(dateOfBirth);
        }

        if (address != null) {
            patient.setAddress(address.trim().isEmpty() ? null : address.trim());
        }

        patientRepository.save(patient);
    }

    private void synchronizeDoctor(
            User user,
            String oldEmail,
            Long specialtyId,
            String phone) {

        Doctor doctor = doctorRepository
                .findByEmailIgnoreCase(user.getEmail())
                .orElse(null);

        Doctor oldDoctor = null;

        if (oldEmail != null) {
            oldDoctor = doctorRepository
                    .findByEmailIgnoreCase(oldEmail)
                    .orElse(null);
        }

        boolean emailChanged = oldEmail != null &&
                !normalizeEmail(oldEmail).equals(
                        normalizeEmail(user.getEmail()));

        if (emailChanged && doctor != null && oldDoctor == null) {
            throw new IllegalArgumentException(
                    "The new email address already belongs to another doctor profile.");
        }

        if (doctor != null && oldDoctor != null &&
                !doctor.getId().equals(oldDoctor.getId())) {

            throw new IllegalArgumentException(
                    "Two different doctor profiles use the old and new email addresses.");
        }

        if (doctor == null) {
            doctor = oldDoctor;
        }

        Specialty specialty;

        if (specialtyId != null) {

            specialty = specialtyRepository.findById(specialtyId)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Specialty not found."));

            if (!specialty.isActive()) {
                throw new IllegalArgumentException(
                        "Cannot assign an inactive specialty.");
            }

        } else if (doctor != null) {

            specialty = doctor.getSpecialty();

            if (specialty == null) {
                throw new IllegalArgumentException(
                        "The doctor must have a specialty.");
            }

        } else {

            throw new IllegalArgumentException(
                    "A specialty is required for a new doctor.");
        }

        if (doctor == null) {
            doctor = new Doctor();
        }

        doctor.setFirstName(user.getFirstName());
        doctor.setLastName(user.getLastName());
        doctor.setEmail(user.getEmail());
        doctor.setSpecialty(specialty);
        doctor.setActive(user.isActive());

        if (phone != null) {
            doctor.setPhone(phone.trim().isEmpty() ? null : phone.trim());
        }

        doctorRepository.save(doctor);
    }

    private Patient findPatientByEmail(String email) {

        if (email == null || email.isBlank()) {
            return null;
        }

        return patientRepository
                .findByEmailIgnoreCase(normalizeEmail(email))
                .orElse(null);
    }

    private void deactivatePatientProfile(User user) {

        patientRepository.findByUserId(user.getId())
                .ifPresent(patient -> {
                    patient.setActive(false);
                    patientRepository.save(patient);
                });
    }

    private void deactivateDoctorProfile(
            String oldEmail, String currentEmail) {

        if (oldEmail != null) {
            doctorRepository.findByEmailIgnoreCase(oldEmail)
                    .ifPresent(doctor -> {
                        doctor.setActive(false);
                        doctorRepository.save(doctor);
                    });
        }

        if (currentEmail != null &&
                (oldEmail == null ||
                        !normalizeEmail(oldEmail).equals(
                                normalizeEmail(currentEmail)))) {

            doctorRepository.findByEmailIgnoreCase(currentEmail)
                    .ifPresent(doctor -> {
                        doctor.setActive(false);
                        doctorRepository.save(doctor);
                    });
        }
    }

    private void updateExistingProfilesStatus(
            User user, boolean active) {

        String roleName = user.getRole() == null
                ? ""
                : user.getRole().getName();

        patientRepository.findByUserId(user.getId())
                .ifPresent(patient -> {

                    boolean patientActive =
                            active && "PATIENT".equalsIgnoreCase(roleName);

                    patient.setActive(patientActive);
                    patientRepository.save(patient);
                });

        doctorRepository.findByEmailIgnoreCase(user.getEmail())
                .ifPresent(doctor -> {

                    boolean doctorActive =
                            active && "DOCTOR".equalsIgnoreCase(roleName);

                    doctor.setActive(doctorActive);
                    doctorRepository.save(doctor);
                });
    }

    private Role getAllowedRole(Role requestedRole) {

        if (requestedRole == null ||
                requestedRole.getName() == null ||
                requestedRole.getName().isBlank()) {

            throw new IllegalArgumentException(
                    "User role is required.");
        }

        String roleName = requestedRole.getName().trim()
                .toUpperCase(Locale.ROOT);

        if (!ALLOWED_ROLES.contains(roleName)) {
            throw new IllegalArgumentException(
                    "Invalid user role.");
        }

        return roleRepository.findByNameIgnoreCase(roleName)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Role not found: " + roleName));
    }

    private void validateUserData(User user) {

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

    private void validateProfileData(
            String phone,
            LocalDate dateOfBirth,
            String address) {

        if (phone != null && phone.trim().length() > 20) {
            throw new IllegalArgumentException(
                    "Phone number cannot exceed 20 characters.");
        }

        if (dateOfBirth != null &&
                !dateOfBirth.isBefore(LocalDate.now())) {

            throw new IllegalArgumentException(
                    "Date of birth must be in the past.");
        }

        if (address != null && address.trim().length() > 255) {
            throw new IllegalArgumentException(
                    "Address cannot exceed 255 characters.");
        }
    }

    private void validatePassword(String password) {

        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException(
                    "Password must contain at least 8 characters.");
        }
    }

    private void preventSelfModification(User user) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null ||
                !authentication.isAuthenticated()) {
            return;
        }

        if (authentication.getName() != null &&
                normalizeEmail(authentication.getName())
                        .equals(normalizeEmail(user.getEmail()))) {

            throw new IllegalArgumentException(
                    "You cannot deactivate or change the role of your own administrator account.");
        }
    }

    private void preventLastActiveAdminChange(User user) {

        if (user.getRole() != null &&
                "ADMIN".equalsIgnoreCase(user.getRole().getName()) &&
                user.isActive()) {

            long activeAdmins =
                    userRepository
                            .countByRole_NameIgnoreCaseAndActiveTrue("ADMIN");

            if (activeAdmins <= 1) {
                throw new IllegalArgumentException(
                        "The last active administrator cannot be deactivated or demoted.");
            }
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
