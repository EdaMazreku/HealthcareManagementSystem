package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.entity.DoctorAvailability;
import com.healthcare.healthcare_management_system.service.DoctorAvailabilityService;

import jakarta.validation.Valid;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.DayOfWeek;

@Controller
@RequestMapping("/doctor-availability")
public class DoctorPortalAvailabilityController {

    private final DoctorAvailabilityService availabilityService;

    public DoctorPortalAvailabilityController(
            DoctorAvailabilityService availabilityService) {

        this.availabilityService = availabilityService;
    }

    // DISPLAY DOCTOR AVAILABILITY
    @GetMapping
    public String list(
            Model model,
            Authentication authentication) {

        String doctorEmail = getDoctorEmail(authentication);

        prepareListModel(model, doctorEmail);

        model.addAttribute(
                "availability",
                new DoctorAvailability()
        );

        model.addAttribute("openAvailabilityModal", false);
        model.addAttribute("editingAvailability", false);

        return "doctor/availability/list";
    }

    // SAVE AVAILABILITY
    @PostMapping("/save")
    public String save(
            @Valid @ModelAttribute("availability")
            DoctorAvailability availability,
            BindingResult bindingResult,
            Authentication authentication,
            Model model,
            RedirectAttributes redirectAttributes) {

        String doctorEmail = getDoctorEmail(authentication);

        if (bindingResult.hasErrors()) {

            prepareListModel(model, doctorEmail);

            model.addAttribute("openAvailabilityModal", true);
            model.addAttribute("editingAvailability", false);
            model.addAttribute(
                    "errorMessage",
                    "Please check the entered information."
            );

            return "doctor/availability/list";
        }

        try {
            availabilityService.saveForDoctor(
                    availability,
                    doctorEmail
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Your availability was added successfully."
            );

            return "redirect:/doctor-availability";

        } catch (IllegalArgumentException exception) {

            prepareListModel(model, doctorEmail);

            model.addAttribute("availability", availability);
            model.addAttribute("openAvailabilityModal", true);
            model.addAttribute("editingAvailability", false);
            model.addAttribute("errorMessage", exception.getMessage());

            return "doctor/availability/list";
        }
    }

    // UPDATE AVAILABILITY
    @PostMapping("/update/{id}")
    public String update(
            @PathVariable Long id,
            @Valid @ModelAttribute("availability")
            DoctorAvailability availability,
            BindingResult bindingResult,
            Authentication authentication,
            Model model,
            RedirectAttributes redirectAttributes) {

        String doctorEmail = getDoctorEmail(authentication);

        availability.setId(id);

        if (bindingResult.hasErrors()) {

            prepareListModel(model, doctorEmail);

            model.addAttribute("availability", availability);
            model.addAttribute("openAvailabilityModal", true);
            model.addAttribute("editingAvailability", true);
            model.addAttribute(
                    "errorMessage",
                    "Please check the entered information."
            );

            return "doctor/availability/list";
        }

        try {
            availabilityService.updateForDoctor(
                    id,
                    availability,
                    doctorEmail
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Your availability was updated successfully."
            );

            return "redirect:/doctor-availability";

        } catch (IllegalArgumentException exception) {

            prepareListModel(model, doctorEmail);

            model.addAttribute("availability", availability);
            model.addAttribute("openAvailabilityModal", true);
            model.addAttribute("editingAvailability", true);
            model.addAttribute("errorMessage", exception.getMessage());

            return "doctor/availability/list";
        }
    }

    // DEACTIVATE AVAILABILITY
    @PostMapping("/delete/{id}")
    public String deactivate(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        String doctorEmail = getDoctorEmail(authentication);

        availabilityService.deactivateForDoctor(
                id,
                doctorEmail
        );

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Your availability was deactivated successfully."
        );

        return "redirect:/doctor-availability";
    }

    // PREPARE LIST AND FORM DATA
    private void prepareListModel(
            Model model,
            String doctorEmail) {

        model.addAttribute(
                "availabilities",
                availabilityService.getByDoctorEmail(doctorEmail)
        );

        model.addAttribute(
                "daysOfWeek",
                DayOfWeek.values()
        );
    }

    // GET AUTHENTICATED DOCTOR EMAIL
    private String getDoctorEmail(Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            throw new AccessDeniedException(
                    "Authentication is required."
            );
        }

        return authentication.getName();
    }
}
