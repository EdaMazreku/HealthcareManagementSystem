package com.healthcare.healthcare_management_system.service;

import com.healthcare.healthcare_management_system.entity.Appointment;
import com.healthcare.healthcare_management_system.entity.AppointmentStatus;
import com.healthcare.healthcare_management_system.entity.Doctor;
import com.healthcare.healthcare_management_system.entity.DoctorAvailability;
import com.healthcare.healthcare_management_system.entity.Patient;
import com.healthcare.healthcare_management_system.repository.AppointmentRepository;
import com.healthcare.healthcare_management_system.repository.DoctorAvailabilityRepository;
import com.healthcare.healthcare_management_system.repository.DoctorRepository;
import com.healthcare.healthcare_management_system.repository.PatientRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class AppointmentService {

    private static final long MINIMUM_APPOINTMENT_INTERVAL_MINUTES = 15;

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final DoctorAvailabilityRepository availabilityRepository;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            DoctorRepository doctorRepository,
            PatientRepository patientRepository,
            DoctorAvailabilityRepository availabilityRepository) {

        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.availabilityRepository = availabilityRepository;
    }

    @Transactional(readOnly = true)
    public List<Appointment> getAllAppointments() {
        return appointmentRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Appointment> getAppointmentById(Long id) {
        return appointmentRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<Appointment> getAppointmentsByPatient(Long patientId) {
        return appointmentRepository.findByPatientId(patientId);
    }

    @Transactional(readOnly = true)
    public List<Appointment> getAppointmentsByDoctor(Long doctorId) {
        return appointmentRepository.findByDoctorId(doctorId);
    }

    @Transactional(readOnly = true)
    public List<Appointment> getAppointmentsByPatientEmail(String email) {
        return appointmentRepository.findByPatient_User_EmailIgnoreCase(
                email.trim()
        );
    }

    @Transactional(readOnly = true)
    public List<Appointment> getAppointmentsByDoctorEmail(String email) {
        return appointmentRepository.findByDoctor_EmailIgnoreCase(
                email.trim()
        );
    }

    // Admin cancels an appointment without deleting its history.
    @Transactional
    public void deleteAppointment(Long id) {

        Appointment appointment = getAppointmentOrThrow(id);

        cancelScheduledAppointment(appointment);
    }

    // Doctor can cancel only their own appointments.
    @Transactional
    public void deleteAppointmentByDoctor(
            Long appointmentId,
            String doctorEmail) {

        Doctor doctor = getDoctorByEmail(doctorEmail);

        Appointment appointment = getAppointmentOrThrow(appointmentId);

        checkDoctorOwnership(appointment, doctor);

        cancelScheduledAppointment(appointment);
    }

    // Patient books an appointment.
    @Transactional
    public Appointment bookAppointment(
            String patientEmail,
            Long doctorId,
            LocalDate appointmentDate,
            LocalTime appointmentTime,
            String notes) {

        if (patientEmail == null || patientEmail.isBlank()) {
            throw new IllegalArgumentException(
                    "Patient email is required.");
        }

        Patient patient = patientRepository
                .findByUserEmail(patientEmail.trim())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Patient profile not found."));

        return createAppointment(
                patient,
                doctorId,
                appointmentDate,
                appointmentTime,
                notes
        );
    }

    // Shared appointment creation logic.
    private Appointment createAppointment(
            Patient patient,
            Long doctorId,
            LocalDate appointmentDate,
            LocalTime appointmentTime,
            String notes) {

        if (patient == null || patient.getId() == null) {
            throw new IllegalArgumentException(
                    "Valid patient information is required.");
        }

        if (!patient.isActive()) {
            throw new IllegalArgumentException(
                    "Patient account is not active.");
        }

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
                    "Doctor is not active.");
        }

        if (appointmentDate == null) {
            throw new IllegalArgumentException(
                    "Appointment date is required.");
        }

        if (appointmentTime == null) {
            throw new IllegalArgumentException(
                    "Appointment time is required.");
        }

        if (appointmentDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Appointment date cannot be in the past.");
        }

        LocalDateTime appointmentDateTime =
                LocalDateTime.of(appointmentDate, appointmentTime);

        if (!appointmentDateTime.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "Appointment time must be in the future.");
        }

        if (notes != null && notes.length() > 500) {
            throw new IllegalArgumentException(
                    "Notes cannot exceed 500 characters.");
        }

        // Check doctor's active availability.
        DayOfWeek day = appointmentDate.getDayOfWeek();

        List<DoctorAvailability> schedules =
                availabilityRepository
                        .findByDoctorIdAndActiveTrue(doctorId);

        boolean available = schedules.stream().anyMatch(schedule ->

                schedule.getDayOfWeek() == day &&
                        !appointmentTime.isBefore(schedule.getStartTime()) &&
                        appointmentTime.isBefore(schedule.getEndTime())
        );

        if (!available) {
            throw new IllegalArgumentException(
                    "Doctor is not available on the selected day or time.");
        }

        // Prevent appointments within a 15-minute interval
        boolean timeConflict = appointmentRepository
                .findByDoctorId(doctorId)
                .stream()
                .filter(existingAppointment ->
                        existingAppointment.getAppointmentDate()
                                .equals(appointmentDate))
                .filter(existingAppointment ->
                        existingAppointment.getStatus()
                                != AppointmentStatus.CANCELLED)
                .anyMatch(existingAppointment -> {

                    long minutesDifference = Math.abs(
                            Duration.between(
                                    existingAppointment.getAppointmentTime(),
                                    appointmentTime
                            ).toMinutes()
                    );

                    return minutesDifference
                            < MINIMUM_APPOINTMENT_INTERVAL_MINUTES;
                });

        if (timeConflict) {
            throw new IllegalArgumentException(
                    "This doctor already has an appointment within the selected 15-minute interval. Please choose another time."
            );
        }

        Appointment appointment = new Appointment();

        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(appointmentDate);
        appointment.setAppointmentTime(appointmentTime);
        appointment.setNotes(notes == null ? null : notes.trim());
        appointment.setStatus(AppointmentStatus.SCHEDULED);

        return appointmentRepository.save(appointment);
    }

    // Patient can cancel only their own appointment.
    @Transactional
    public Appointment cancelAppointment(
            Long appointmentId,
            String patientEmail) {

        if (patientEmail == null || patientEmail.isBlank()) {
            throw new IllegalArgumentException(
                    "Patient email is required.");
        }

        Appointment appointment = getAppointmentOrThrow(appointmentId);

        Patient patient = appointment.getPatient();

        if (patient == null ||
                patient.getUser() == null ||
                patient.getUser().getEmail() == null ||
                !patient.getUser().getEmail().trim()
                        .equalsIgnoreCase(patientEmail.trim())) {

            throw new IllegalArgumentException(
                    "You are not authorized to cancel this appointment.");
        }

        cancelScheduledAppointment(appointment);

        return appointment;
    }

    // Admin books an appointment for a patient.
    @Transactional
    public Appointment bookAppointmentForPatient(
            Long patientId,
            Long doctorId,
            LocalDate appointmentDate,
            LocalTime appointmentTime,
            String notes) {

        if (patientId == null) {
            throw new IllegalArgumentException(
                    "Patient ID is required.");
        }

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Patient not found."));

        return createAppointment(
                patient,
                doctorId,
                appointmentDate,
                appointmentTime,
                notes
        );
    }

    // Admin completes an appointment.
    @Transactional
    public void completeAppointment(Long appointmentId) {

        Appointment appointment = getAppointmentOrThrow(appointmentId);

        completeScheduledAppointment(appointment);
    }

    // Doctor completes only their own appointments.
    @Transactional
    public void completeAppointmentByDoctor(
            Long appointmentId,
            String doctorEmail) {

        Doctor doctor = getDoctorByEmail(doctorEmail);

        Appointment appointment = getAppointmentOrThrow(appointmentId);

        checkDoctorOwnership(appointment, doctor);

        completeScheduledAppointment(appointment);
    }

    // Count appointments by status.
    @Transactional(readOnly = true)
    public long countAppointmentsByStatus(AppointmentStatus status) {

        if (status == null) {
            throw new IllegalArgumentException(
                    "Appointment status is required.");
        }

        return appointmentRepository.findAll().stream()
                .filter(appointment -> appointment.getStatus() == status)
                .count();
    }

    // Get the next five scheduled appointments.
    @Transactional(readOnly = true)
    public List<Appointment> getUpcomingAppointments() {

        LocalDateTime now = LocalDateTime.now();

        return appointmentRepository.findAll().stream()
                .filter(appointment ->
                        appointment.getStatus() == AppointmentStatus.SCHEDULED)
                .filter(appointment -> {
                    LocalDateTime dateTime = LocalDateTime.of(
                            appointment.getAppointmentDate(),
                            appointment.getAppointmentTime());

                    return !dateTime.isBefore(now);
                })
                .sorted((a, b) -> {

                    int dateComparison = a.getAppointmentDate()
                            .compareTo(b.getAppointmentDate());

                    if (dateComparison != 0) {
                        return dateComparison;
                    }

                    return a.getAppointmentTime()
                            .compareTo(b.getAppointmentTime());
                })
                .limit(5)
                .toList();
    }

    // Search appointments.
    @Transactional(readOnly = true)
    public List<Appointment> searchAppointments(
            String doctorEmail,
            String keyword,
            AppointmentStatus status,
            LocalDate appointmentDate) {

        String search = (keyword == null || keyword.isBlank())
                ? null
                : keyword.trim();

        String normalizedDoctorEmail =
                (doctorEmail == null || doctorEmail.isBlank())
                        ? null
                        : doctorEmail.trim().toLowerCase(Locale.ROOT);

        return appointmentRepository.searchAppointments(
                normalizedDoctorEmail,
                search,
                status,
                appointmentDate
        );
    }

    // Shared helper methods.
    private Appointment getAppointmentOrThrow(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Appointment ID is required.");
        }

        return appointmentRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Appointment not found."));
    }

    private Doctor getDoctorByEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Doctor email is required.");
        }

        return doctorRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Doctor profile not found."));
    }

    private void checkDoctorOwnership(
            Appointment appointment,
            Doctor doctor) {

        if (appointment.getDoctor() == null ||
                !appointment.getDoctor().getId().equals(doctor.getId())) {

            throw new IllegalArgumentException(
                    "You are not authorized to access this appointment.");
        }
    }

    private void cancelScheduledAppointment(Appointment appointment) {

        if (appointment.getStatus() != AppointmentStatus.SCHEDULED) {
            throw new IllegalArgumentException(
                    "Only scheduled appointments can be cancelled.");
        }

        appointment.setStatus(AppointmentStatus.CANCELLED);

        appointmentRepository.save(appointment);
    }

    private void completeScheduledAppointment(Appointment appointment) {

        if (appointment.getStatus() != AppointmentStatus.SCHEDULED) {
            throw new IllegalArgumentException(
                    "Only scheduled appointments can be completed.");
        }

        LocalDateTime appointmentDateTime = LocalDateTime.of(
                appointment.getAppointmentDate(),
                appointment.getAppointmentTime());

        if (appointmentDateTime.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "A future appointment cannot be marked as completed.");
        }

        appointment.setStatus(AppointmentStatus.COMPLETED);

        appointmentRepository.save(appointment);
    }

    @Transactional(readOnly = true)
    public List<Patient> getPatientsByDoctorEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Doctor email is required.");
        }

        return appointmentRepository.findPatientsByDoctorEmail(
                email.trim()
        );
    }

    @Transactional(readOnly = true)
    public List<Appointment> getAppointmentsForCalendar(
            LocalDate startDate,
            LocalDate endDate) {

        if (startDate == null || endDate == null ||
                !endDate.isAfter(startDate)) {

            throw new IllegalArgumentException(
                    "A valid calendar date range is required.");
        }

        return appointmentRepository.findAppointmentsForCalendar(
                startDate,
                endDate
        );
    }
}
