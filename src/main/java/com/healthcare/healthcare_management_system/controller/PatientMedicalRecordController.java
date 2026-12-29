package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.service.MedicalRecordService;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/patient/medical-records")
public class PatientMedicalRecordController {

    private final MedicalRecordService medicalRecordService;

    public PatientMedicalRecordController(
            MedicalRecordService medicalRecordService) {

        this.medicalRecordService = medicalRecordService;
    }

    // DISPLAY MEDICAL RECORDS BELONGING TO THE LOGGED-IN PATIENT
    @GetMapping
    public String getMyMedicalRecords(
            Model model,
            Authentication authentication) {

        String patientEmail = getAuthenticatedEmail(authentication);

        model.addAttribute(
                "medicalRecords",
                medicalRecordService.getRecordsByPatientEmail(
                        patientEmail
                )
        );

        return "patient/medical-records/patient-list";
    }

    // DISPLAY A SPECIFIC MEDICAL RECORD
    @GetMapping("/{id}")
    public String viewMedicalRecord(
            @PathVariable Long id,
            Model model,
            Authentication authentication) {

        String patientEmail = getAuthenticatedEmail(authentication);

        model.addAttribute(
                "medicalRecord",
                medicalRecordService.getMedicalRecordByIdForPatient(
                        id,
                        patientEmail
                )
        );

        return "medical-records/patient-detail";
    }

    // CHECK AUTHENTICATION
    private String getAuthenticatedEmail(
            Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            throw new AccessDeniedException(
                    "Authentication is required."
            );
        }

        return authentication.getName();
    }
}
