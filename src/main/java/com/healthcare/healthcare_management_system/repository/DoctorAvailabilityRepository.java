package com.healthcare.healthcare_management_system.repository;

import com.healthcare.healthcare_management_system.entity.DoctorAvailability;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

public interface DoctorAvailabilityRepository
        extends JpaRepository<DoctorAvailability, Long> {

    List<DoctorAvailability> findByDoctorId(Long doctorId);

    List<DoctorAvailability> findByActiveTrue();

    List<DoctorAvailability> findByDoctorIdAndActiveTrue(Long doctorId);

    boolean existsByDoctorIdAndDayOfWeekAndActiveTrueAndStartTimeLessThanAndEndTimeGreaterThan(
            Long doctorId,
            DayOfWeek dayOfWeek,
            LocalTime endTime,
            LocalTime startTime
    );

    boolean existsByDoctorIdAndDayOfWeekAndActiveTrueAndStartTimeLessThanAndEndTimeGreaterThanAndIdNot(
            Long doctorId,
            DayOfWeek dayOfWeek,
            LocalTime endTime,
            LocalTime startTime,
            Long id
    );

    // Search and filter doctor availability.
    @EntityGraph(attributePaths = {"doctor"})
    @Query("""
        SELECT a
        FROM DoctorAvailability a
        JOIN a.doctor d
        WHERE
            (
                :keyword IS NULL OR
                LOWER(d.firstName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                LOWER(d.lastName) LIKE LOWER(CONCAT('%', :keyword, '%'))
            )
            AND (:doctorId IS NULL OR d.id = :doctorId)
            AND (:dayOfWeek IS NULL OR a.dayOfWeek = :dayOfWeek)
            AND (:active IS NULL OR a.active = :active)
        ORDER BY d.firstName ASC, a.dayOfWeek ASC, a.startTime ASC
        """)
    List<DoctorAvailability> searchAvailability(
            @Param("keyword") String keyword,
            @Param("doctorId") Long doctorId,
            @Param("dayOfWeek") DayOfWeek dayOfWeek,
            @Param("active") Boolean active
    );
}
