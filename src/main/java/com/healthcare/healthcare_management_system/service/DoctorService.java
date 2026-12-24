package com.healthcare.healthcare_management_system.service;

import com.healthcare.healthcare_management_system.entity.Doctor;
import com.healthcare.healthcare_management_system.entity.Specialty;
import com.healthcare.healthcare_management_system.repository.DoctorRepository;
import com.healthcare.healthcare_management_system.repository.SpecialtyRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final SpecialtyRepository specialtyRepository;

    public DoctorService(
            DoctorRepository doctorRepository,
            SpecialtyRepository specialtyRepository) {

        this.doctorRepository = doctorRepository;
        this.specialtyRepository = specialtyRepository;
    }

    @Transactional(readOnly = true)
    public boolean emailExists(String email) {

        if (email == null || email.isBlank()) {
            return false;
        }

        return doctorRepository.existsByEmailIgnoreCase(
                normalizeEmail(email));
    }

    @Transactional(readOnly = true)
    public boolean emailExistsForAnotherDoctor(
            String email, Long id) {

        if (email == null || email.isBlank() || id == null) {
            return false;
        }

        return doctorRepository.existsByEmailIgnoreCaseAndIdNot(
                normalizeEmail(email), id);
    }

    @Transactional(readOnly = true)
    public List<Doctor> getAllDoctors() {
        return doctorRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Doctor> getActiveDoctors() {
        return doctorRepository.findByActiveTrue();
    }

    @Transactional(readOnly = true)
    public Optional<Doctor> getDoctorById(Long id) {

        if (id == null) {
            return Optional.empty();
        }

        return doctorRepository.findById(id);
    }

    @Transactional
    public Doctor saveDoctor(Doctor doctor) {

        validateDoctor(doctor);

        String email = normalizeEmail(doctor.getEmail());

        if (doctorRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException(
                    "A doctor with this email already exists.");
        }

        Specialty specialty = getActiveSpecialty(
                doctor.getSpecialty().getId());

        doctor.setFirstName(doctor.getFirstName().trim());
        doctor.setLastName(doctor.getLastName().trim());
        doctor.setEmail(email);
        doctor.setPhone(normalizePhone(doctor.getPhone()));
        doctor.setSpecialty(specialty);

        return doctorRepository.save(doctor);
    }

    @Transactional
    public Doctor updateDoctor(
            Long id,
            Doctor updatedDoctor) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Doctor ID is required.");
        }

        validateDoctor(updatedDoctor);

        Doctor existingDoctor = doctorRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Doctor not found with ID: " + id));

        String email = normalizeEmail(updatedDoctor.getEmail());

        if (doctorRepository.existsByEmailIgnoreCaseAndIdNot(
                email, id)) {

            throw new IllegalArgumentException(
                    "This email is already used by another doctor.");
        }

        Specialty specialty = getActiveSpecialty(
                updatedDoctor.getSpecialty().getId());

        existingDoctor.setFirstName(
                updatedDoctor.getFirstName().trim());

        existingDoctor.setLastName(
                updatedDoctor.getLastName().trim());

        existingDoctor.setEmail(email);
        existingDoctor.setPhone(
                normalizePhone(updatedDoctor.getPhone()));

        existingDoctor.setSpecialty(specialty);
        existingDoctor.setActive(updatedDoctor.isActive());

        return doctorRepository.save(existingDoctor);
    }

    // Deactivate doctor instead of physically deleting history.
    @Transactional
    public void deleteDoctor(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Doctor ID is required.");
        }

        Doctor doctor = doctorRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Doctor not found with ID: " + id));

        doctor.setActive(false);

        doctorRepository.save(doctor);
    }

    @Transactional(readOnly = true)
    public long countActiveDoctors() {
        return doctorRepository.findByActiveTrue().size();
    }

    @Transactional(readOnly = true)
    public List<Doctor> searchDoctors(
            String keyword,
            Long specialtyId,
            Boolean active) {

        String search = (keyword == null || keyword.isBlank())
                ? null
                : keyword.trim();

        return doctorRepository.searchDoctors(
                search,
                specialtyId,
                active
        );
    }

    private Specialty getActiveSpecialty(Long specialtyId) {

        if (specialtyId == null) {
            throw new IllegalArgumentException(
                    "Doctor specialty is required.");
        }

        Specialty specialty = specialtyRepository.findById(specialtyId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Specialty not found."));

        if (!specialty.isActive()) {
            throw new IllegalArgumentException(
                    "Cannot assign an inactive specialty to a doctor.");
        }

        return specialty;
    }

    private void validateDoctor(Doctor doctor) {

        if (doctor == null) {
            throw new IllegalArgumentException(
                    "Doctor information is required.");
        }

        if (doctor.getFirstName() == null ||
                doctor.getFirstName().isBlank()) {

            throw new IllegalArgumentException(
                    "Doctor first name is required.");
        }

        if (doctor.getLastName() == null ||
                doctor.getLastName().isBlank()) {

            throw new IllegalArgumentException(
                    "Doctor last name is required.");
        }

        if (doctor.getEmail() == null ||
                doctor.getEmail().isBlank()) {

            throw new IllegalArgumentException(
                    "Doctor email is required.");
        }

        if (doctor.getSpecialty() == null ||
                doctor.getSpecialty().getId() == null) {

            throw new IllegalArgumentException(
                    "Doctor specialty is required.");
        }

        if (doctor.getPhone() != null &&
                doctor.getPhone().trim().length() > 20) {

            throw new IllegalArgumentException(
                    "Phone number cannot exceed 20 characters.");
        }
    }

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Doctor email is required.");
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizePhone(String phone) {

        if (phone == null || phone.isBlank()) {
            return null;
        }

        String normalizedPhone = phone.trim();

        if (normalizedPhone.length() > 20) {
            throw new IllegalArgumentException(
                    "Phone number cannot exceed 20 characters.");
        }

        return normalizedPhone;
    }

    @Transactional(readOnly = true)
    public Doctor getDoctorByEmail(String email) {

        String normalizedEmail = normalizeEmail(email);

        Doctor doctor = doctorRepository.findByEmailIgnoreCase(
                normalizedEmail
        ).orElseThrow(() ->
                new IllegalArgumentException(
                        "Doctor profile not found."));

        if (!doctor.isActive()) {
            throw new IllegalArgumentException(
                    "Doctor account is not active.");
        }

        return doctor;
    }
}
