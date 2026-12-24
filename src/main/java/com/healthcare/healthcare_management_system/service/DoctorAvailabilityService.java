package com.healthcare.healthcare_management_system.service;

import com.healthcare.healthcare_management_system.entity.Doctor;
import com.healthcare.healthcare_management_system.entity.DoctorAvailability;
import com.healthcare.healthcare_management_system.repository.DoctorAvailabilityRepository;
import com.healthcare.healthcare_management_system.repository.DoctorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DoctorAvailabilityService {

    private final DoctorAvailabilityRepository availabilityRepository;
    private final DoctorRepository doctorRepository;

    public DoctorAvailabilityService(
            DoctorAvailabilityRepository availabilityRepository,
            DoctorRepository doctorRepository) {

        this.availabilityRepository = availabilityRepository;
        this.doctorRepository = doctorRepository;
    }

    @Transactional(readOnly = true)
    public List<DoctorAvailability> getAll() {
        return availabilityRepository.findAll();
    }


    @Transactional(readOnly = true)
    public List<DoctorAvailability> searchAvailability(
            String keyword,
            Long doctorId,
            java.time.DayOfWeek dayOfWeek,
            Boolean active) {

        String searchKeyword =
                (keyword == null || keyword.isBlank())
                        ? null
                        : keyword.trim();

        return availabilityRepository.searchAvailability(
                searchKeyword,
                doctorId,
                dayOfWeek,
                active
        );
    }

    @Transactional(readOnly = true)
    public List<DoctorAvailability> getByDoctor(Long doctorId) {

        if (doctorId == null) {
            throw new IllegalArgumentException(
                    "Doctor ID is required.");
        }

        return availabilityRepository.findByDoctorId(doctorId);
    }

    @Transactional(readOnly = true)
    public List<DoctorAvailability> getActiveAvailability() {
        return availabilityRepository.findByActiveTrue();
    }

    @Transactional(readOnly = true)
    public DoctorAvailability getById(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Availability ID is required.");
        }

        return availabilityRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Availability not found: " + id));
    }

    @Transactional
    public DoctorAvailability save(
            DoctorAvailability availability) {

        validateAvailability(availability, null);

        Doctor doctor = getActiveDoctor(
                availability.getDoctor().getId());

        availability.setDoctor(doctor);

        return availabilityRepository.save(availability);
    }

    @Transactional
    public DoctorAvailability update(
            Long id,
            DoctorAvailability updatedAvailability) {

        DoctorAvailability existing = getById(id);

        validateAvailability(updatedAvailability, id);

        Doctor doctor = getActiveDoctor(
                updatedAvailability.getDoctor().getId());

        existing.setDoctor(doctor);
        existing.setDayOfWeek(updatedAvailability.getDayOfWeek());
        existing.setStartTime(updatedAvailability.getStartTime());
        existing.setEndTime(updatedAvailability.getEndTime());
        existing.setActive(updatedAvailability.isActive());

        return availabilityRepository.save(existing);
    }

    // Deactivate availability instead of physically deleting it.
    @Transactional
    public void delete(Long id) {

        DoctorAvailability availability = getById(id);

        availability.setActive(false);

        availabilityRepository.save(availability);
    }

    private Doctor getActiveDoctor(Long doctorId) {

        if (doctorId == null) {
            throw new IllegalArgumentException(
                    "Doctor is required.");
        }

        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Doctor not found."));

        if (!doctor.isActive()) {
            throw new IllegalArgumentException(
                    "Cannot assign availability to an inactive doctor.");
        }

        return doctor;
    }

    private void validateAvailability(
            DoctorAvailability availability,
            Long excludedId) {

        if (availability == null) {
            throw new IllegalArgumentException(
                    "Availability information is required.");
        }

        if (availability.getDoctor() == null ||
                availability.getDoctor().getId() == null ||
                availability.getDayOfWeek() == null ||
                availability.getStartTime() == null ||
                availability.getEndTime() == null) {

            throw new IllegalArgumentException(
                    "All availability fields are required.");
        }

        if (!availability.getStartTime()
                .isBefore(availability.getEndTime())) {

            throw new IllegalArgumentException(
                    "End time must be later than start time.");
        }

        // Only active schedules need overlap validation.
        if (!availability.isActive()) {
            return;
        }

        Long doctorId = availability.getDoctor().getId();

        boolean overlapping;

        if (excludedId == null) {

            overlapping = availabilityRepository
                    .existsByDoctorIdAndDayOfWeekAndActiveTrueAndStartTimeLessThanAndEndTimeGreaterThan(
                            doctorId,
                            availability.getDayOfWeek(),
                            availability.getEndTime(),
                            availability.getStartTime()
                    );

        } else {

            overlapping = availabilityRepository
                    .existsByDoctorIdAndDayOfWeekAndActiveTrueAndStartTimeLessThanAndEndTimeGreaterThanAndIdNot(
                            doctorId,
                            availability.getDayOfWeek(),
                            availability.getEndTime(),
                            availability.getStartTime(),
                            excludedId
                    );
        }

        if (overlapping) {
            throw new IllegalArgumentException(
                    "This doctor already has an overlapping availability.");
        }
    }


    @Transactional(readOnly = true)
    public List<DoctorAvailability> getByDoctorEmail(String email) {

        Doctor doctor = getActiveDoctorByEmail(email);

        return availabilityRepository.findByDoctorId(doctor.getId());
    }

    @Transactional
    public DoctorAvailability saveForDoctor(
            DoctorAvailability availability,
            String doctorEmail) {

        Doctor doctor = getActiveDoctorByEmail(doctorEmail);

        if (availability == null) {
            throw new IllegalArgumentException(
                    "Availability information is required.");
        }

        // Doctor is determined from the authenticated account.
        // The submitted form cannot assign another doctor.
        availability.setDoctor(doctor);

        validateAvailability(availability, null);

        return availabilityRepository.save(availability);
    }

    @Transactional
    public DoctorAvailability updateForDoctor(
            Long id,
            DoctorAvailability updatedAvailability,
            String doctorEmail) {

        Doctor doctor = getActiveDoctorByEmail(doctorEmail);

        DoctorAvailability existing = getById(id);

        if (existing.getDoctor() == null ||
                !existing.getDoctor().getId().equals(doctor.getId())) {

            throw new IllegalArgumentException(
                    "You are not authorized to modify this availability.");
        }

        if (updatedAvailability == null) {
            throw new IllegalArgumentException(
                    "Availability information is required.");
        }

        // Always retain the authenticated doctor's identity.
        updatedAvailability.setDoctor(doctor);

        validateAvailability(updatedAvailability, id);

        existing.setDayOfWeek(updatedAvailability.getDayOfWeek());
        existing.setStartTime(updatedAvailability.getStartTime());
        existing.setEndTime(updatedAvailability.getEndTime());
        existing.setActive(updatedAvailability.isActive());

        return availabilityRepository.save(existing);
    }

    @Transactional
    public void deactivateForDoctor(Long id, String doctorEmail) {

        Doctor doctor = getActiveDoctorByEmail(doctorEmail);

        DoctorAvailability availability = getById(id);

        if (availability.getDoctor() == null ||
                !availability.getDoctor().getId().equals(doctor.getId())) {

            throw new IllegalArgumentException(
                    "You are not authorized to modify this availability.");
        }

        availability.setActive(false);

        availabilityRepository.save(availability);
    }

    private Doctor getActiveDoctorByEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Doctor email is required.");
        }

        Doctor doctor = doctorRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Doctor profile not found."));

        if (!doctor.isActive()) {
            throw new IllegalArgumentException(
                    "Doctor account is not active.");
        }

        return doctor;
    }

}
