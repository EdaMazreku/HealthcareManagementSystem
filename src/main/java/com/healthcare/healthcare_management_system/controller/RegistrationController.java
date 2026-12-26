package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.entity.User;
import com.healthcare.healthcare_management_system.service.RegistrationService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;

@Controller
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(
            RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping("/register")
    public String showRegistrationForm(Model model) {
        model.addAttribute("user", new User());
        return "register";
    }

    @PostMapping("/register")
    public String registerUser(
            @ModelAttribute("user") User user,
            Model model) {

        if (user.getEmail() != null &&
                !user.getEmail().isBlank()) {
            user.setEmail(
                    user.getEmail().trim().toLowerCase(Locale.ROOT));
        }

        try {
            registrationService.registerPatient(user);
            return "redirect:/login?registered";

        } catch (IllegalArgumentException |
                 IllegalStateException exception) {

            model.addAttribute("error", exception.getMessage());
            return "register";
        }
    }
}
