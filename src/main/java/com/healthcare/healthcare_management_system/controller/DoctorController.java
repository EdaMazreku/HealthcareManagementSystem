package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.entity.Doctor;
import com.healthcare.healthcare_management_system.service.DoctorService;
import com.healthcare.healthcare_management_system.service.SpecialtyService;

import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/doctors")
public class DoctorController {

    private final DoctorService doctorService;
    private final SpecialtyService specialtyService;

    public DoctorController(
            DoctorService doctorService,
            SpecialtyService specialtyService) {

        this.doctorService = doctorService;
        this.specialtyService = specialtyService;
    }

    // DISPLAY DOCTORS
    @GetMapping
    public String getAllDoctors(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long specialtyId,
            @RequestParam(required = false) Boolean active,
            Model model) {

        prepareListModel(model, keyword, specialtyId, active);

        Doctor doctor = new Doctor();
        doctor.setActive(true);

        model.addAttribute("doctor", doctor);
        model.addAttribute("openDoctorModal", false);
        model.addAttribute("editingDoctor", false);

        addFormData(model);

        return "admin/doctors/list";
    }

    // SHOW CREATE FORM
    @GetMapping("/new")
    public String showCreateForm(Model model) {

        prepareListModel(model, null, null, null);

        Doctor doctor = new Doctor();
        doctor.setActive(true);

        model.addAttribute("doctor", doctor);
        model.addAttribute("openDoctorModal", true);
        model.addAttribute("editingDoctor", false);

        addFormData(model);

        return "admin/doctors/list";
    }

    // SAVE DOCTOR
    @PostMapping("/save")
    public String saveDoctor(
            @Valid @ModelAttribute("doctor") Doctor doctor,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {

        validateSpecialty(doctor, result);

        if (doctor.getEmail() != null &&
                !doctor.getEmail().isBlank() &&
                doctorService.emailExists(doctor.getEmail())) {

            result.rejectValue(
                    "email",
                    "duplicate",
                    "This email is already registered."
            );
        }

        if (result.hasErrors()) {

            prepareListModel(model, null, null, null);

            model.addAttribute("openDoctorModal", true);
            model.addAttribute("editingDoctor", false);

            addFormData(model);

            return "admin/doctors/list";
        }

        try {
            doctorService.saveDoctor(doctor);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Doctor was added successfully."
            );

            return "redirect:/doctors";

        } catch (IllegalArgumentException exception) {

            prepareListModel(model, null, null, null);

            model.addAttribute("doctor", doctor);
            model.addAttribute("openDoctorModal", true);
            model.addAttribute("editingDoctor", false);
            model.addAttribute("errorMessage", exception.getMessage());

            addFormData(model);

            return "admin/doctors/list";
        }
    }

    // SHOW EDIT MODAL
    @GetMapping("/edit/{id}")
    public String showEditForm(
            @PathVariable Long id,
            Model model) {

        Doctor doctor = doctorService.getDoctorById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Doctor not found.")
                );

        prepareListModel(model, null, null, null);

        model.addAttribute("doctor", doctor);
        model.addAttribute("openDoctorModal", true);
        model.addAttribute("editingDoctor", true);

        addFormData(model);

        return "admin/doctors/list";
    }

    // UPDATE DOCTOR
    @PostMapping("/update/{id}")
    public String updateDoctor(
            @PathVariable Long id,
            @Valid @ModelAttribute("doctor") Doctor doctor,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {

        doctor.setId(id);

        validateSpecialty(doctor, result);

        if (doctor.getEmail() != null &&
                !doctor.getEmail().isBlank() &&
                doctorService.emailExistsForAnotherDoctor(
                        doctor.getEmail(), id)) {

            result.rejectValue(
                    "email",
                    "duplicate",
                    "This email is already used by another doctor."
            );
        }

        if (result.hasErrors()) {

            prepareListModel(model, null, null, null);

            model.addAttribute("doctor", doctor);
            model.addAttribute("openDoctorModal", true);
            model.addAttribute("editingDoctor", true);

            addFormData(model);

            return "admin/doctors/list";
        }

        try {
            doctorService.updateDoctor(id, doctor);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Doctor was updated successfully."
            );

            return "redirect:/doctors";

        } catch (IllegalArgumentException exception) {

            prepareListModel(model, null, null, null);

            model.addAttribute("doctor", doctor);
            model.addAttribute("openDoctorModal", true);
            model.addAttribute("editingDoctor", true);
            model.addAttribute("errorMessage", exception.getMessage());

            addFormData(model);

            return "admin/doctors/list";
        }
    }

    // DEACTIVATE DOCTOR
    @PostMapping("/delete/{id}")
    public String deleteDoctor(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        doctorService.deleteDoctor(id);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Doctor was deactivated successfully."
        );

        return "redirect:/doctors";
    }

    // VALIDATE SPECIALTY
    private void validateSpecialty(
            Doctor doctor,
            BindingResult result) {

        if (doctor.getSpecialty() == null ||
                doctor.getSpecialty().getId() == null) {

            result.rejectValue(
                    "specialty.id",
                    "required",
                    "Please select a specialty."
            );
        }
    }

    // PREPARE DOCTOR LIST
    private void prepareListModel(
            Model model,
            String keyword,
            Long specialtyId,
            Boolean active) {

        model.addAttribute(
                "doctors",
                doctorService.searchDoctors(
                        keyword,
                        specialtyId,
                        active
                )
        );

        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedSpecialty", specialtyId);
        model.addAttribute("selectedActive", active);
    }

    // LOAD ACTIVE SPECIALTIES
    private void addFormData(Model model) {

        model.addAttribute(
                "specialties",
                specialtyService.getAllSpecialties()
                        .stream()
                        .filter(specialty -> specialty.isActive())
                        .toList()
        );
    }
}
