package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.entity.DoctorAvailability;
import com.healthcare.healthcare_management_system.service.DoctorAvailabilityService;
import com.healthcare.healthcare_management_system.service.DoctorService;

import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.DayOfWeek;

@Controller
@RequestMapping("/admin/doctor-availability")
public class DoctorAvailabilityController {

    private final DoctorAvailabilityService availabilityService;
    private final DoctorService doctorService;

    public DoctorAvailabilityController(
            DoctorAvailabilityService availabilityService,
            DoctorService doctorService) {

        this.availabilityService = availabilityService;
        this.doctorService = doctorService;
    }

    @GetMapping
    public String list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) DayOfWeek dayOfWeek,
            @RequestParam(required = false) Boolean active,
            Model model) {

        prepareFilteredListModel(
                model, keyword, doctorId, dayOfWeek, active
        );

        model.addAttribute("availability", new DoctorAvailability());
        model.addAttribute("openAvailabilityModal", false);
        model.addAttribute("editingAvailability", false);

        addFormData(model);

        return "admin/availability/list";
    }

    @GetMapping("/new")
    public String showForm(Model model) {

        prepareListModel(model);

        DoctorAvailability availability = new DoctorAvailability();
        availability.setActive(true);

        model.addAttribute("availability", availability);
        model.addAttribute("openAvailabilityModal", true);
        model.addAttribute("editingAvailability", false);

        addFormData(model);

        return "admin/availability/list";
    }

    @PostMapping("/save")
    public String save(
            @Valid @ModelAttribute("availability") DoctorAvailability availability,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            prepareListModel(model);
            addFormData(model);

            model.addAttribute("openAvailabilityModal", true);
            model.addAttribute("editingAvailability", false);
            model.addAttribute(
                    "errorMessage",
                    "Ju lutem kontrolloni të dhënat e plotësuara."
            );

            return "admin/availability/list";
        }

        try {
            availabilityService.save(availability);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Disponueshmëria e mjekut u shtua me sukses."
            );

            return "redirect:/admin/doctor-availability";

        } catch (IllegalArgumentException exception) {

            prepareListModel(model);
            addFormData(model);

            model.addAttribute("availability", availability);
            model.addAttribute("openAvailabilityModal", true);
            model.addAttribute("editingAvailability", false);
            model.addAttribute("errorMessage", exception.getMessage());

            return "admin/availability/list";
        }
    }

    @GetMapping("/edit/{id}")
    public String edit(
            @PathVariable Long id,
            Model model) {

        prepareListModel(model);

        model.addAttribute(
                "availability",
                availabilityService.getById(id)
        );

        model.addAttribute("openAvailabilityModal", true);
        model.addAttribute("editingAvailability", true);

        addFormData(model);

        return "admin/availability/list";
    }

    @PostMapping("/update/{id}")
    public String update(
            @PathVariable Long id,
            @Valid @ModelAttribute("availability") DoctorAvailability availability,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {

        availability.setId(id);

        if (bindingResult.hasErrors()) {
            prepareListModel(model);
            addFormData(model);

            model.addAttribute("openAvailabilityModal", true);
            model.addAttribute("editingAvailability", true);
            model.addAttribute(
                    "errorMessage",
                    "Ju lutem kontrolloni të dhënat e plotësuara."
            );

            return "admin/availability/list";
        }

        try {
            availabilityService.update(id, availability);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Disponueshmëria e mjekut u përditësua me sukses."
            );

            return "redirect:/admin/doctor-availability";

        } catch (IllegalArgumentException exception) {

            prepareListModel(model);
            addFormData(model);

            model.addAttribute("availability", availability);
            model.addAttribute("openAvailabilityModal", true);
            model.addAttribute("editingAvailability", true);
            model.addAttribute("errorMessage", exception.getMessage());

            return "admin/availability/list";
        }
    }

    @PostMapping("/delete/{id}")
    public String delete(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        availabilityService.delete(id);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Disponueshmëria u fshi me sukses."
        );

        return "redirect:/admin/doctor-availability";
    }

    @GetMapping("/filter")
    public String filterAvailability(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) DayOfWeek dayOfWeek,
            @RequestParam(required = false) Boolean active,
            Model model) {

        prepareFilteredListModel(
                model, keyword, doctorId, dayOfWeek, active
        );

        return "admin/availability/list :: availabilityResults";
    }

    private void prepareListModel(Model model) {

        model.addAttribute(
                "availabilities",
                availabilityService.getAll()
        );
    }

    private void prepareFilteredListModel(
            Model model,
            String keyword,
            Long doctorId,
            DayOfWeek dayOfWeek,
            Boolean active) {

        model.addAttribute(
                "availabilities",
                availabilityService.searchAvailability(
                        keyword,
                        doctorId,
                        dayOfWeek,
                        active
                )
        );

        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedDoctorId", doctorId);
        model.addAttribute("selectedDay", dayOfWeek);
        model.addAttribute("selectedActive", active);
    }

    private void addFormData(Model model) {

        model.addAttribute(
                "doctors",
                doctorService.getActiveDoctors()
        );

        model.addAttribute(
                "daysOfWeek",
                DayOfWeek.values()
        );
    }
}
