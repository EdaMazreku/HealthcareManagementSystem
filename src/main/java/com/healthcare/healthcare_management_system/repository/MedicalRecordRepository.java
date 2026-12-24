package com.healthcare.healthcare_management_system.repository;

import com.healthcare.healthcare_management_system.entity.MedicalRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MedicalRecordRepository
        extends JpaRepository<MedicalRecord, Long> {

    List<MedicalRecord> findByPatientId(Long patientId);

    List<MedicalRecord> findByDoctorId(Long doctorId);

    List<MedicalRecord> findByDoctor_EmailIgnoreCase(String email);

    List<MedicalRecord> findByPatient_User_EmailIgnoreCase(String email);
}
