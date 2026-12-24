package com.healthcare.healthcare_management_system.repository;

import com.healthcare.healthcare_management_system.entity.Doctor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    List<Doctor> findByActiveTrue();

    Optional<Doctor> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Query("""
        SELECT d FROM Doctor d
        LEFT JOIN d.specialty s
        WHERE
            (:keyword IS NULL OR
                LOWER(d.firstName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                LOWER(d.lastName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
                LOWER(d.email) LIKE LOWER(CONCAT('%', :keyword, '%')))
            AND (:specialtyId IS NULL OR s.id = :specialtyId)
            AND (:active IS NULL OR d.active = :active)
        ORDER BY d.lastName, d.firstName
        """)
    List<Doctor> searchDoctors(
            @Param("keyword") String keyword,
            @Param("specialtyId") Long specialtyId,
            @Param("active") Boolean active
    );
}