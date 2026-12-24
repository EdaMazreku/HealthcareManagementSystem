package com.healthcare.healthcare_management_system.service;

import com.healthcare.healthcare_management_system.entity.Patient;
import com.healthcare.healthcare_management_system.entity.User;
import com.healthcare.healthcare_management_system.repository.PatientRepository;
import com.healthcare.healthcare_management_system.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class PatientService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile(
                    "^[A-Z0-9.!#$%&'*+/=?^_`{|}~-]+@" +
                            "[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?" +
                            "(?:\\.[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?)+$",
                    Pattern.CASE_INSENSITIVE
            );

    private final PatientRepository patientRepository;
    private final UserRepository userRepository;

    public PatientService(
            PatientRepository patientRepository,
            UserRepository userRepository) {

        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<Patient> getAllPatients() {
        return patientRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Patient> getPatientById(Long id) {

        if (id == null) {
            return Optional.empty();
        }

        return patientRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<Patient> getPatientByEmail(String email) {

        if (email == null || email.isBlank()) {
            return Optional.empty();
        }

        return patientRepository.findByEmailIgnoreCase(
                normalizeEmail(email));
    }

    @Transactional(readOnly = true)
    public Optional<Patient> getPatientByUserEmail(String email) {

        if (email == null || email.isBlank()) {
            return Optional.empty();
        }

        return patientRepository.findByUser_EmailIgnoreCase(
                normalizeEmail(email));
    }

    // Create a patient.
    @Transactional
    public Patient savePatient(Patient patient) {

        validatePatient(patient);

        String email = normalizeEmail(patient.getEmail());

        if (patientRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException(
                    "A patient with this email already exists.");
        }

        User linkedUser = patient.getUser();

        // If a User account is linked, its email must match.
        if (linkedUser != null) {

            if (linkedUser.getId() == null ||
                    linkedUser.getEmail() == null ||
                    !normalizeEmail(linkedUser.getEmail()).equals(email)) {

                throw new IllegalArgumentException(
                        "Patient email must match the linked user account email.");
            }
        }

        // Prevent using an email belonging to another User account.
        boolean anotherUserUsesEmail;

        if (linkedUser == null) {

            anotherUserUsesEmail =
                    userRepository.existsByEmailIgnoreCase(email);

        } else {

            anotherUserUsesEmail =
                    userRepository.existsByEmailIgnoreCaseAndIdNot(
                            email,
                            linkedUser.getId());
        }

        if (anotherUserUsesEmail) {
            throw new IllegalArgumentException(
                    "This email is already used by another user.");
        }

        normalizePatientFields(patient);

        return patientRepository.save(patient);
    }

    // Update an existing patient.
    @Transactional
    public Patient updatePatient(Long id, Patient updatedPatient) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Patient ID is required.");
        }

        validatePatient(updatedPatient);

        Patient existingPatient = patientRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Patient not found with ID: " + id));

        String email = normalizeEmail(updatedPatient.getEmail());

        // Check for duplicate patient email, excluding current patient.
        if (patientRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new IllegalArgumentException(
                    "This email is already used by another patient.");
        }

        User linkedUser = existingPatient.getUser();

        // Check whether another User account uses this email.
        boolean anotherUserUsesEmail;

        if (linkedUser == null) {

            anotherUserUsesEmail =
                    userRepository.existsByEmailIgnoreCase(email);

        } else {

            anotherUserUsesEmail =
                    userRepository.existsByEmailIgnoreCaseAndIdNot(
                            email,
                            linkedUser.getId());
        }

        if (anotherUserUsesEmail) {
            throw new IllegalArgumentException(
                    "This email is already used by another user.");
        }

        // Normalize patient information.
        String firstName = updatedPatient.getFirstName().trim();
        String lastName = updatedPatient.getLastName().trim();
        String phone = normalizeOptionalText(updatedPatient.getPhone());
        String address = normalizeOptionalText(updatedPatient.getAddress());

        // Update patient information.
        existingPatient.setFirstName(firstName);
        existingPatient.setLastName(lastName);
        existingPatient.setEmail(email);
        existingPatient.setPhone(phone);
        existingPatient.setDateOfBirth(updatedPatient.getDateOfBirth());
        existingPatient.setAddress(address);
        existingPatient.setActive(updatedPatient.isActive());

        // Keep the linked User account synchronized.
        if (linkedUser != null) {

            linkedUser.setFirstName(firstName);
            linkedUser.setLastName(lastName);
            linkedUser.setEmail(email);
            linkedUser.setActive(updatedPatient.isActive());

            userRepository.save(linkedUser);
        }

        return patientRepository.save(existingPatient);
    }

    // Deactivate patient instead of deleting the account.
    @Transactional
    public void deactivatePatient(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Patient ID is required.");
        }

        Patient patient = patientRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Patient not found with ID: " + id));

        if (!patient.isActive() &&
                (patient.getUser() == null ||
                        !patient.getUser().isActive())) {
            return;
        }

        patient.setActive(false);

        if (patient.getUser() != null) {
            patient.getUser().setActive(false);
            userRepository.save(patient.getUser());
        }

        patientRepository.save(patient);
    }

    // Delete patient only if no User account is linked.
    @Transactional
    public void deletePatient(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Patient ID is required.");
        }

        Patient patient = patientRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Patient not found with ID: " + id));

        if (patient.getUser() != null) {
            throw new IllegalArgumentException(
                    "This patient has a linked user account. " +
                            "Deactivate the patient instead of deleting.");
        }

        patientRepository.delete(patient);
    }

    @Transactional(readOnly = true)
    public boolean emailExists(String email) {

        if (email == null || email.isBlank()) {
            return false;
        }

        return patientRepository.existsByEmailIgnoreCase(
                normalizeEmail(email));
    }

    @Transactional(readOnly = true)
    public long countActivePatients() {

        return patientRepository.findAll()
                .stream()
                .filter(Patient::isActive)
                .count();
    }

    @Transactional(readOnly = true)
    public List<Patient> searchPatients(String keyword) {

        if (keyword == null || keyword.isBlank()) {
            return getAllPatients();
        }

        String search = keyword.trim();

        return patientRepository
                .findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
                        search,
                        search,
                        search
                );
    }

    // Validate patient information.
    private void validatePatient(Patient patient) {

        if (patient == null) {
            throw new IllegalArgumentException(
                    "Patient data is required.");
        }

        if (patient.getEmail() == null ||
                patient.getEmail().isBlank()) {

            throw new IllegalArgumentException(
                    "Patient email is required.");
        }

        String email = normalizeEmail(patient.getEmail());

        if (email.length() > 254 ||
                !EMAIL_PATTERN.matcher(email).matches()) {

            throw new IllegalArgumentException(
                    "Please enter a valid email address.");
        }

        if (patient.getFirstName() == null ||
                patient.getFirstName().isBlank()) {

            throw new IllegalArgumentException(
                    "First name is required.");
        }

        if (patient.getLastName() == null ||
                patient.getLastName().isBlank()) {

            throw new IllegalArgumentException(
                    "Last name is required.");
        }

        if (patient.getPhone() != null &&
                patient.getPhone().trim().length() > 20) {

            throw new IllegalArgumentException(
                    "Phone number cannot exceed 20 characters.");
        }

        if (patient.getAddress() != null &&
                patient.getAddress().trim().length() > 255) {

            throw new IllegalArgumentException(
                    "Address cannot exceed 255 characters.");
        }
    }

    // Normalize email.
    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Email is required.");
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }

    // Normalize optional text fields.
    private String normalizeOptionalText(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    // Normalize patient fields before saving.
    private void normalizePatientFields(Patient patient) {

        patient.setFirstName(patient.getFirstName().trim());
        patient.setLastName(patient.getLastName().trim());
        patient.setEmail(normalizeEmail(patient.getEmail()));
        patient.setPhone(normalizeOptionalText(patient.getPhone()));
        patient.setAddress(normalizeOptionalText(patient.getAddress()));
    }
}
