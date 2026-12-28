package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.entity.Doctor;
import com.healthcare.healthcare_management_system.entity.User;
import com.healthcare.healthcare_management_system.service.DoctorService;
import com.healthcare.healthcare_management_system.service.DoctorProfileService;
import com.healthcare.healthcare_management_system.service.UserService;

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

@Controller
@RequestMapping("/doctor/profile")
public class DoctorProfileController {

    private final DoctorService doctorService;
    private final UserService userService;
    private final DoctorProfileService doctorProfileService;
    private final PasswordEncoder passwordEncoder;

    public DoctorProfileController(
            DoctorService doctorService,
            UserService userService,
            DoctorProfileService doctorProfileService,
            PasswordEncoder passwordEncoder) {

        this.doctorService = doctorService;
        this.userService = userService;
        this.doctorProfileService = doctorProfileService;
        this.passwordEncoder = passwordEncoder;
    }

    // DISPLAY DOCTOR PROFILE
    @GetMapping
    public String getProfile(
            Authentication authentication,
            Model model) {

        String email = getAuthenticatedEmail(authentication);

        Doctor doctor = doctorService.getDoctorByEmail(email);

        User user = getUserByEmail(email);

        model.addAttribute("doctor", doctor);
        model.addAttribute("user", user);

        return "doctor/profile";
    }

    // UPDATE PROFILE
    @PostMapping("/update")
    public String updateProfile(
            Authentication authentication,
            @RequestParam String firstName,
            @RequestParam String lastName,
            @RequestParam(required = false) String phone,
            RedirectAttributes redirectAttributes) {

        String email = getAuthenticatedEmail(authentication);

        try {
            doctorProfileService.updateProfile(
                    email,
                    firstName,
                    lastName,
                    phone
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

        return "redirect:/doctor/profile";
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

            if (!passwordEncoder.matches(
                    currentPassword,
                    user.getPassword())) {

                redirectAttributes.addFlashAttribute(
                        "passwordError",
                        "The current password is incorrect."
                );

                return "redirect:/doctor/profile";
            }

            if (newPassword.length() < 8) {

                redirectAttributes.addFlashAttribute(
                        "passwordError",
                        "The new password must contain at least 8 characters."
                );

                return "redirect:/doctor/profile";
            }

            if (!newPassword.equals(confirmPassword)) {

                redirectAttributes.addFlashAttribute(
                        "passwordError",
                        "The new passwords do not match."
                );

                return "redirect:/doctor/profile";
            }

            if (passwordEncoder.matches(
                    newPassword,
                    user.getPassword())) {

                redirectAttributes.addFlashAttribute(
                        "passwordError",
                        "The new password must be different from the current password."
                );

                return "redirect:/doctor/profile";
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

        return "redirect:/doctor/profile";
    }

    // GET AUTHENTICATED USER EMAIL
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

    // GET USER BY EMAIL
    private User getUserByEmail(String email) {

        return userService.getUserByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User account not found."
                        ));
    }
}
