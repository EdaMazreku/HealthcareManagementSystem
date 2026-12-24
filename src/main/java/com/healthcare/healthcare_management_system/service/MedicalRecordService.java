package com.healthcare.healthcare_management_system.service;

import com.healthcare.healthcare_management_system.entity.Doctor;
import com.healthcare.healthcare_management_system.entity.MedicalRecord;
import com.healthcare.healthcare_management_system.entity.Patient;
import com.healthcare.healthcare_management_system.repository.DoctorRepository;
import com.healthcare.healthcare_management_system.repository.MedicalRecordRepository;
import com.healthcare.healthcare_management_system.repository.PatientRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;

    public MedicalRecordService(
            MedicalRecordRepository medicalRecordRepository,
            DoctorRepository doctorRepository,
            PatientRepository patientRepository) {

        this.medicalRecordRepository = medicalRecordRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
    }

    @Transactional(readOnly = true)
    public List<MedicalRecord> getAllMedicalRecords() {
        return medicalRecordRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<MedicalRecord> getMedicalRecordById(Long id) {

        if (id == null) {
            return Optional.empty();
        }

        return medicalRecordRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<MedicalRecord> getRecordsByPatient(Long patientId) {

        if (patientId == null) {
            throw new IllegalArgumentException(
                    "Patient ID is required.");
        }

        return medicalRecordRepository.findByPatientId(patientId);
    }

    @Transactional(readOnly = true)
    public List<MedicalRecord> getRecordsByDoctor(Long doctorId) {

        if (doctorId == null) {
            throw new IllegalArgumentException(
                    "Doctor ID is required.");
        }

        return medicalRecordRepository.findByDoctorId(doctorId);
    }

    @Transactional(readOnly = true)
    public List<MedicalRecord> getRecordsByDoctorEmail(String email) {

        String normalizedEmail = validateEmail(email, "Doctor");

        return medicalRecordRepository.findByDoctor_EmailIgnoreCase(
                normalizedEmail);
    }

    // Patient can only view their own medical records.
    @Transactional(readOnly = true)
    public List<MedicalRecord> getRecordsByPatientEmail(String email) {

        String normalizedEmail = validateEmail(email, "Patient");

        Patient patient = patientRepository
                .findByUserEmail(normalizedEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Patient profile not found."));

        if (!patient.isActive()) {
            throw new IllegalArgumentException(
                    "Patient account is not active.");
        }

        return medicalRecordRepository
                .findByPatient_User_EmailIgnoreCase(normalizedEmail);
    }

    // Patient can only access an individual record belonging to them.
    @Transactional(readOnly = true)
    public MedicalRecord getMedicalRecordByIdForPatient(
            Long id,
            String patientEmail) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Medical record ID is required.");
        }

        String normalizedEmail = validateEmail(
                patientEmail, "Patient");

        MedicalRecord record = medicalRecordRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Medical record not found."));

        Patient patient = patientRepository
                .findByUserEmail(normalizedEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Patient profile not found."));

        if (!patient.isActive() ||
                record.getPatient() == null ||
                !record.getPatient().getId().equals(patient.getId())) {

            throw new IllegalArgumentException(
                    "You are not authorized to access this medical record.");
        }

        return record;
    }

    // Admin creates a record.
    @Transactional
    public MedicalRecord saveMedicalRecord(MedicalRecord record) {

        validateRecord(record);

        Patient patient = getActivePatient(
                record.getPatient().getId());

        Doctor doctor = getActiveDoctor(
                record.getDoctor().getId());

        record.setPatient(patient);
        record.setDoctor(doctor);

        normalizeRecordFields(record);

        return medicalRecordRepository.save(record);
    }

    // Doctor creates a record under their own profile.
    @Transactional
    public MedicalRecord saveMedicalRecordForDoctor(
            MedicalRecord record,
            String doctorEmail) {

        validateRecord(record);

        Doctor doctor = getDoctorByEmail(doctorEmail);

        if (!doctor.isActive()) {
            throw new IllegalArgumentException(
                    "Doctor account is not active.");
        }

        Patient patient = getActivePatient(
                record.getPatient().getId());

        record.setPatient(patient);
        record.setDoctor(doctor);

        normalizeRecordFields(record);

        return medicalRecordRepository.save(record);
    }

    @Transactional(readOnly = true)
    public MedicalRecord getMedicalRecordByIdForDoctor(
            Long id,
            String doctorEmail) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Medical record ID is required.");
        }

        Doctor doctor = getDoctorByEmail(doctorEmail);

        MedicalRecord record = medicalRecordRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Medical record not found."));

        checkOwnership(record, doctor);

        return record;
    }

    // Doctor updates only their own records.
    @Transactional
    public MedicalRecord updateMedicalRecordForDoctor(
            Long id,
            MedicalRecord updatedRecord,
            String doctorEmail) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Medical record ID is required.");
        }

        validateRecord(updatedRecord);

        Doctor doctor = getDoctorByEmail(doctorEmail);

        MedicalRecord existing = medicalRecordRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Medical record not found."));

        checkOwnership(existing, doctor);

        Patient patient = getActivePatient(
                updatedRecord.getPatient().getId());

        existing.setPatient(patient);
        existing.setRecordDate(updatedRecord.getRecordDate());
        existing.setDiagnosis(updatedRecord.getDiagnosis().trim());
        existing.setTreatment(normalizeText(updatedRecord.getTreatment()));
        existing.setNotes(normalizeText(updatedRecord.getNotes()));

        return medicalRecordRepository.save(existing);
    }

    @Transactional
    public void deleteMedicalRecordForDoctor(
            Long id,
            String doctorEmail) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Medical record ID is required.");
        }

        Doctor doctor = getDoctorByEmail(doctorEmail);

        MedicalRecord record = medicalRecordRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Medical record not found."));

        checkOwnership(record, doctor);

        medicalRecordRepository.delete(record);
    }

    // Admin updates a record.
    @Transactional
    public MedicalRecord updateMedicalRecord(
            Long id,
            MedicalRecord updatedRecord) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Medical record ID is required.");
        }

        validateRecord(updatedRecord);

        MedicalRecord existing = medicalRecordRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Medical record not found: " + id));

        Patient patient = getActivePatient(
                updatedRecord.getPatient().getId());

        Doctor doctor = getActiveDoctor(
                updatedRecord.getDoctor().getId());

        existing.setPatient(patient);
        existing.setDoctor(doctor);
        existing.setRecordDate(updatedRecord.getRecordDate());
        existing.setDiagnosis(updatedRecord.getDiagnosis().trim());
        existing.setTreatment(normalizeText(updatedRecord.getTreatment()));
        existing.setNotes(normalizeText(updatedRecord.getNotes()));

        return medicalRecordRepository.save(existing);
    }

    // Admin deletes a record.
    @Transactional
    public void deleteMedicalRecord(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Medical record ID is required.");
        }

        MedicalRecord record = medicalRecordRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Medical record not found: " + id));

        medicalRecordRepository.delete(record);
    }

    private Doctor getDoctorByEmail(String email) {

        String normalizedEmail = validateEmail(email, "Doctor");

        return doctorRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Doctor profile not found."));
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
                    "Doctor account is not active.");
        }

        return doctor;
    }

    private Patient getActivePatient(Long patientId) {

        if (patientId == null) {
            throw new IllegalArgumentException(
                    "Patient is required.");
        }

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Patient not found."));

        if (!patient.isActive()) {
            throw new IllegalArgumentException(
                    "Patient account is not active.");
        }

        return patient;
    }

    private void checkOwnership(
            MedicalRecord record,
            Doctor doctor) {

        if (record.getDoctor() == null ||
                !record.getDoctor().getId().equals(doctor.getId())) {

            throw new IllegalArgumentException(
                    "You are not authorized to access this medical record.");
        }
    }

    private void validateRecord(MedicalRecord record) {

        if (record == null) {
            throw new IllegalArgumentException(
                    "Medical record is required.");
        }

        if (record.getPatient() == null ||
                record.getPatient().getId() == null) {

            throw new IllegalArgumentException(
                    "Patient is required.");
        }

        if (record.getRecordDate() == null) {
            throw new IllegalArgumentException(
                    "Record date is required.");
        }

        if (record.getRecordDate().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Medical record date cannot be in the future.");
        }

        if (record.getDiagnosis() == null ||
                record.getDiagnosis().isBlank()) {

            throw new IllegalArgumentException(
                    "Diagnosis is required.");
        }

        if (record.getDiagnosis().trim().length() > 1000) {
            throw new IllegalArgumentException(
                    "Diagnosis cannot exceed 1000 characters.");
        }

        if (record.getTreatment() != null &&
                record.getTreatment().length() > 2000) {

            throw new IllegalArgumentException(
                    "Treatment cannot exceed 2000 characters.");
        }

        if (record.getNotes() != null &&
                record.getNotes().length() > 2000) {

            throw new IllegalArgumentException(
                    "Notes cannot exceed 2000 characters.");
        }
    }

    private String validateEmail(String email, String accountType) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    accountType + " email is required.");
        }

        return email.trim();
    }

    private String normalizeText(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    private void normalizeRecordFields(MedicalRecord record) {

        record.setDiagnosis(record.getDiagnosis().trim());
        record.setTreatment(normalizeText(record.getTreatment()));
        record.setNotes(normalizeText(record.getNotes()));
    }
}
