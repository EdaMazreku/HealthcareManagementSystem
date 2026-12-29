package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.entity.Patient;
import com.healthcare.healthcare_management_system.service.PatientService;

import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/patients")
public class PatientController {

    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    // PREPARE PATIENT LIST
    private void prepareListModel(
            Model model,
            String keyword) {

        model.addAttribute(
                "patients",
                patientService.searchPatients(keyword)
        );

        model.addAttribute("keyword", keyword);
    }

    // DISPLAY PATIENTS
    @GetMapping
    public String getAllPatients(
            @RequestParam(required = false) String keyword,
            Model model) {

        prepareListModel(model, keyword);

        Patient patient = new Patient();
        patient.setActive(true);

        model.addAttribute("patient", patient);
        model.addAttribute("openPatientModal", false);
        model.addAttribute("editingPatient", false);

        return "admin/patients/list";
    }

    // SHOW CREATE FORM
    @GetMapping("/new")
    public String showCreateForm(Model model) {

        prepareListModel(model, null);

        Patient patient = new Patient();
        patient.setActive(true);

        model.addAttribute("patient", patient);
        model.addAttribute("openPatientModal", true);
        model.addAttribute("editingPatient", false);

        return "admin/patients/list";
    }

    // SAVE PATIENT
    @PostMapping("/save")
    public String savePatient(
            @Valid @ModelAttribute("patient") Patient patient,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {

        if (patient.getEmail() != null &&
                !patient.getEmail().isBlank() &&
                patientService.emailExists(patient.getEmail())) {

            result.rejectValue(
                    "email",
                    "duplicate",
                    "This email is already registered."
            );
        }

        if (result.hasErrors()) {

            prepareListModel(model, null);

            model.addAttribute("patient", patient);
            model.addAttribute("openPatientModal", true);
            model.addAttribute("editingPatient", false);

            return "admin/patients/list";
        }

        try {
            patientService.savePatient(patient);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Patient was added successfully."
            );

            return "redirect:/patients";

        } catch (IllegalArgumentException exception) {

            prepareListModel(model, null);

            model.addAttribute("patient", patient);
            model.addAttribute("openPatientModal", true);
            model.addAttribute("editingPatient", false);
            model.addAttribute("errorMessage", exception.getMessage());

            return "admin/patients/list";
        }
    }

    // SHOW EDIT FORM
    @GetMapping("/edit/{id}")
    public String showEditForm(
            @PathVariable Long id,
            Model model) {

        Patient patient = patientService.getPatientById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Patient not found."));

        prepareListModel(model, null);

        model.addAttribute("patient", patient);
        model.addAttribute("openPatientModal", true);
        model.addAttribute("editingPatient", true);

        return "admin/patients/list";
    }

    // UPDATE PATIENT
    @PostMapping("/update/{id}")
    public String updatePatient(
            @PathVariable Long id,
            @Valid @ModelAttribute("patient") Patient patient,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {

        patient.setId(id);

        if (patient.getEmail() != null &&
                !patient.getEmail().isBlank() &&
                patientService.getPatientByEmail(patient.getEmail())
                        .filter(existing -> !existing.getId().equals(id))
                        .isPresent()) {

            result.rejectValue(
                    "email",
                    "duplicate",
                    "This email is already used by another patient."
            );
        }

        if (result.hasErrors()) {

            prepareListModel(model, null);

            model.addAttribute("patient", patient);
            model.addAttribute("openPatientModal", true);
            model.addAttribute("editingPatient", true);

            return "admin/patients/list";
        }

        try {
            patientService.updatePatient(id, patient);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Patient was updated successfully."
            );

            return "redirect:/patients";

        } catch (IllegalArgumentException exception) {

            prepareListModel(model, null);

            model.addAttribute("patient", patient);
            model.addAttribute("openPatientModal", true);
            model.addAttribute("editingPatient", true);
            model.addAttribute("errorMessage", exception.getMessage());

            return "admin/patients/list";
        }
    }

    // DEACTIVATE PATIENT
    @PostMapping("/deactivate/{id}")
    public String deactivatePatient(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        patientService.deactivatePatient(id);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Patient was deactivated successfully."
        );

        return "redirect:/patients";
    }

    // DELETE ENDPOINT - PRESERVES EXISTING SOFT-DEACTIVATION BEHAVIOR
    @PostMapping("/delete/{id}")
    public String deletePatient(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        patientService.deactivatePatient(id);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Patient was deactivated successfully."
        );

        return "redirect:/patients";
    }
}
