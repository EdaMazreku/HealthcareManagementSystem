package com.healthcare.healthcare_management_system.repository;

import com.healthcare.healthcare_management_system.entity.Appointment;
import com.healthcare.healthcare_management_system.entity.AppointmentStatus;
import com.healthcare.healthcare_management_system.entity.Patient;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface AppointmentRepository
        extends JpaRepository<Appointment, Long> {

    List<Appointment> findByPatientId(Long patientId);

    List<Appointment> findByDoctorId(Long doctorId);

    List<Appointment> findByPatient_User_EmailIgnoreCase(String email);

    List<Appointment> findByDoctor_EmailIgnoreCase(String email);

    boolean existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
            Long doctorId,
            LocalDate appointmentDate,
            LocalTime appointmentTime,
            AppointmentStatus status
    );

    boolean existsByIdAndDoctorId(Long id, Long doctorId);

    @Query("""
        SELECT a FROM Appointment a
        JOIN a.patient p
        JOIN a.doctor d
        WHERE
            (:doctorEmail IS NULL OR LOWER(d.email) = LOWER(:doctorEmail))
            AND (
                :keyword IS NULL OR
                LOWER(p.firstName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                LOWER(p.lastName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                LOWER(d.firstName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                LOWER(d.lastName) LIKE LOWER(CONCAT('%', :keyword, '%'))
            )
            AND (:status IS NULL OR a.status = :status)
            AND (:appointmentDate IS NULL OR a.appointmentDate = :appointmentDate)
        ORDER BY a.appointmentDate DESC, a.appointmentTime DESC
        """)
    List<Appointment> searchAppointments(
            @Param("doctorEmail") String doctorEmail,
            @Param("keyword") String keyword,
            @Param("status") AppointmentStatus status,
            @Param("appointmentDate") LocalDate appointmentDate
    );

    @Query("""
    SELECT DISTINCT a.patient
    FROM Appointment a
    WHERE LOWER(a.doctor.email) = LOWER(:doctorEmail)
    AND a.patient.active = true
    ORDER BY a.patient.firstName ASC
    """)
    List<Patient> findPatientsByDoctorEmail(
            @Param("doctorEmail") String doctorEmail
    );

    @EntityGraph(attributePaths = {"patient", "doctor"})
    @Query("""
    SELECT a
    FROM Appointment a
    WHERE a.appointmentDate >= :startDate
      AND a.appointmentDate < :endDate
    ORDER BY a.appointmentDate ASC, a.appointmentTime ASC
    """)
    List<Appointment> findAppointmentsForCalendar(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}
