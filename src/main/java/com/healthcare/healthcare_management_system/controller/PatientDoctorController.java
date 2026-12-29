package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.service.DoctorService;
import com.healthcare.healthcare_management_system.service.SpecialtyService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/patient/doctors")
public class PatientDoctorController {

    private final DoctorService doctorService;
    private final SpecialtyService specialtyService;

    public PatientDoctorController(
            DoctorService doctorService,
            SpecialtyService specialtyService) {
        this.doctorService = doctorService;
        this.specialtyService = specialtyService;
    }

    @GetMapping
    public String findDoctors(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long specialtyId,
            HttpServletRequest request,
            Model model) {

        model.addAttribute(
                "doctors",
                doctorService.searchDoctors(keyword, specialtyId, true)
        );

        model.addAttribute(
                "specialties",
                specialtyService.getActiveSpecialties()
        );

        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedSpecialty", specialtyId);

        if ("XMLHttpRequest".equals(
                request.getHeader("X-Requested-With"))) {
            return "patient/doctors/list :: doctorResults";
        }

        return "patient/doctors/list";
    }
}
