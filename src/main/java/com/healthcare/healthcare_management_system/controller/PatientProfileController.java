package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.entity.Patient;
import com.healthcare.healthcare_management_system.entity.User;
import com.healthcare.healthcare_management_system.service.PatientService;
import com.healthcare.healthcare_management_system.service.UserService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/patient/profile")
public class PatientProfileController {

    private final PatientService patientService;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    public PatientProfileController(
            PatientService patientService,
            UserService userService,
            PasswordEncoder passwordEncoder) {

        this.patientService = patientService;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
    }

    // DISPLAY PATIENT PROFILE
    @GetMapping
    public String getProfile(
            Authentication authentication,
            Model model) {

        String email = getAuthenticatedEmail(authentication);

        Patient patient = getPatientByEmail(email);
        User user = getUserByEmail(email);

        if (!patient.isActive()) {
            throw new AccessDeniedException(
                    "Patient account is not active."
            );
        }

        model.addAttribute("patient", patient);
        model.addAttribute("user", user);

        return "patient/profile";
    }

    // UPDATE PATIENT PROFILE
    @PostMapping("/update")
    public String updateProfile(
            Authentication authentication,
            @RequestParam String firstName,
            @RequestParam String lastName,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate dateOfBirth,
            @RequestParam(required = false) String address,
            RedirectAttributes redirectAttributes) {

        String email = getAuthenticatedEmail(authentication);

        try {
            Patient patient = getPatientByEmail(email);

            if (!patient.isActive()) {
                throw new IllegalArgumentException(
                        "Patient account is not active."
                );
            }

            patient.setFirstName(firstName);
            patient.setLastName(lastName);
            patient.setPhone(phone);
            patient.setDateOfBirth(dateOfBirth);
            patient.setAddress(address);

            patientService.updatePatient(
                    patient.getId(),
                    patient
            );

            redirectAttributes.addFlashAttribute(
                    "profileSuccess",
                    "Your profile has been updated successfully."
            );

        } catch (IllegalArgumentException exception) {

            redirectAttributes.addFlashAttribute(
                    "profileError",
                    exception.getMessage()
            );
        }

        return "redirect:/patient/profile";
    }

    // CHANGE PASSWORD
    @PostMapping("/password")
    public String changePassword(
            Authentication authentication,
            @RequestParam String currentPassword,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            RedirectAttributes redirectAttributes) {

        String email = getAuthenticatedEmail(authentication);

        try {
            User user = getUserByEmail(email);

            Patient patient = getPatientByEmail(email);

            if (!patient.isActive() || !user.isActive()) {
                throw new IllegalArgumentException(
                        "Patient account is not active."
                );
            }

            if (!passwordEncoder.matches(
                    currentPassword,
                    user.getPassword())) {

                redirectAttributes.addFlashAttribute(
                        "passwordError",
                        "The current password is incorrect."
                );

                return "redirect:/patient/profile";
            }

            if (newPassword.length() < 8) {

                redirectAttributes.addFlashAttribute(
                        "passwordError",
                        "The new password must contain at least 8 characters."
                );

                return "redirect:/patient/profile";
            }

            if (!newPassword.equals(confirmPassword)) {

                redirectAttributes.addFlashAttribute(
                        "passwordError",
                        "The new passwords do not match."
                );

                return "redirect:/patient/profile";
            }

            if (passwordEncoder.matches(
                    newPassword,
                    user.getPassword())) {

                redirectAttributes.addFlashAttribute(
                        "passwordError",
                        "The new password must be different from the current password."
                );

                return "redirect:/patient/profile";
            }

            userService.changePassword(
                    user.getId(),
                    newPassword
            );

            redirectAttributes.addFlashAttribute(
                    "passwordSuccess",
                    "Your password has been changed successfully."
            );

        } catch (IllegalArgumentException exception) {

            redirectAttributes.addFlashAttribute(
                    "passwordError",
                    exception.getMessage()
            );
        }

        return "redirect:/patient/profile";
    }

    // GET AUTHENTICATED EMAIL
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

    // GET PATIENT BY USER EMAIL
    private Patient getPatientByEmail(String email) {

        return patientService.getPatientByUserEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Patient account not found."
                        ));
    }

    // GET USER BY EMAIL
    private User getUserByEmail(String email) {

        return userService.getUserByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User account not found."
                        ));
    }
}
