package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.entity.Patient;
import com.healthcare.healthcare_management_system.repository.AppointmentRepository;

import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/doctor/patients")
public class DoctorPatientController {

    private final AppointmentRepository appointmentRepository;

    public DoctorPatientController(
            AppointmentRepository appointmentRepository) {

        this.appointmentRepository = appointmentRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public String getDoctorPatients(
            @RequestParam(required = false) String keyword,
            Model model,
            Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            throw new AccessDeniedException(
                    "Authentication is required."
            );
        }

        String doctorEmail = authentication.getName();

        // Retrieve only patients associated with this doctor.
        List<Patient> patients =
                appointmentRepository.findPatientsByDoctorEmail(doctorEmail);

        // Search within this doctor's patients only.
        if (keyword != null && !keyword.isBlank()) {

            String search = keyword.trim().toLowerCase(Locale.ROOT);

            patients = patients.stream()
                    .filter(patient ->
                            containsIgnoreCase(patient.getFirstName(), search) ||
                                    containsIgnoreCase(patient.getLastName(), search) ||
                                    containsIgnoreCase(patient.getEmail(), search)
                    )
                    .toList();
        }

        model.addAttribute("patients", patients);
        model.addAttribute(
                "keyword",
                keyword == null ? "" : keyword.trim()
        );
        model.addAttribute("totalPatients", patients.size());

        return "doctor/patients/list";
    }

    private boolean containsIgnoreCase(String value, String search) {

        return value != null &&
                value.toLowerCase(Locale.ROOT).contains(search);
    }
}
