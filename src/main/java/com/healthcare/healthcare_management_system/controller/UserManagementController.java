package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.entity.Doctor;
import com.healthcare.healthcare_management_system.entity.Patient;
import com.healthcare.healthcare_management_system.entity.Role;
import com.healthcare.healthcare_management_system.entity.User;
import com.healthcare.healthcare_management_system.repository.DoctorRepository;
import com.healthcare.healthcare_management_system.repository.PatientRepository;
import com.healthcare.healthcare_management_system.repository.RoleRepository;
import com.healthcare.healthcare_management_system.repository.SpecialtyRepository;
import com.healthcare.healthcare_management_system.service.UserManagementService;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/admin/users")
public class UserManagementController {

    private static final List<String> ALLOWED_ROLES =
            List.of("ADMIN", "DOCTOR", "PATIENT");

    private final UserManagementService userManagementService;
    private final RoleRepository roleRepository;
    private final SpecialtyRepository specialtyRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;

    public UserManagementController(
            UserManagementService userManagementService,
            RoleRepository roleRepository,
            SpecialtyRepository specialtyRepository,
            DoctorRepository doctorRepository,
            PatientRepository patientRepository) {

        this.userManagementService = userManagementService;
        this.roleRepository = roleRepository;
        this.specialtyRepository = specialtyRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
    }

    private String normalizeRoleName(String roleName) {
        return roleName == null
                ? ""
                : roleName.trim().toUpperCase(Locale.ROOT);
    }

    private void prepareListModel(
            Model model,
            String keyword,
            String selectedRole) {

        List<User> users = userManagementService.searchUsers(keyword);

        if (selectedRole != null && !selectedRole.isBlank()) {
            users = users.stream()
                    .filter(user -> user.getRole() != null)
                    .filter(user -> normalizeRoleName(
                            user.getRole().getName()
                    ).equals(normalizeRoleName(selectedRole)))
                    .toList();
        }

        model.addAttribute("users", users);
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedRole", selectedRole);

        model.addAttribute(
                "roles",
                roleRepository.findAll().stream()
                        .filter(role -> ALLOWED_ROLES.contains(
                                normalizeRoleName(role.getName())
                        ))
                        .toList()
        );

        model.addAttribute(
                "specialties",
                specialtyRepository.findAll().stream()
                        .filter(specialty -> specialty.isActive())
                        .toList()
        );
    }

    private void prepareModal(
            Model model,
            User user,
            boolean editing,
            String keyword,
            String selectedRole) {

        prepareListModel(model, keyword, selectedRole);

        model.addAttribute("user", user);
        model.addAttribute("openUserModal", true);
        model.addAttribute("editingUser", editing);

        if (!model.containsAttribute("selectedSpecialtyId")) {
            model.addAttribute("selectedSpecialtyId", null);
        }

        if (!model.containsAttribute("profilePhone")) {
            model.addAttribute("profilePhone", null);
        }

        if (!model.containsAttribute("profileDateOfBirth")) {
            model.addAttribute("profileDateOfBirth", null);
        }

        if (!model.containsAttribute("profileAddress")) {
            model.addAttribute("profileAddress", null);
        }
    }

    private void loadProfileData(User user, Model model) {

        Long selectedSpecialtyId = null;
        String phone = null;
        LocalDate dateOfBirth = null;
        String address = null;

        if (user.getRole() != null) {

            String roleName = normalizeRoleName(
                    user.getRole().getName()
            );

            if ("DOCTOR".equals(roleName)) {

                Doctor doctor = doctorRepository
                        .findByEmailIgnoreCase(user.getEmail())
                        .orElse(null);

                if (doctor != null) {
                    if (doctor.getSpecialty() != null) {
                        selectedSpecialtyId =
                                doctor.getSpecialty().getId();
                    }

                    phone = doctor.getPhone();
                }
            }

            if ("PATIENT".equals(roleName)) {

                Patient patient = patientRepository
                        .findByUserId(user.getId())
                        .orElseGet(() ->
                                patientRepository
                                        .findByEmailIgnoreCase(user.getEmail())
                                        .orElse(null)
                        );

                if (patient != null) {
                    phone = patient.getPhone();
                    dateOfBirth = patient.getDateOfBirth();
                    address = patient.getAddress();
                }
            }
        }

        model.addAttribute("selectedSpecialtyId", selectedSpecialtyId);
        model.addAttribute("profilePhone", phone);
        model.addAttribute("profileDateOfBirth", dateOfBirth);
        model.addAttribute("profileAddress", address);
    }

    private void addSubmittedProfileData(
            Model model,
            Long specialtyId,
            String phone,
            LocalDate dateOfBirth,
            String address) {

        model.addAttribute("selectedSpecialtyId", specialtyId);
        model.addAttribute("profilePhone", phone);
        model.addAttribute("profileDateOfBirth", dateOfBirth);
        model.addAttribute("profileAddress", address);
    }

    @GetMapping
    public String getAllUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            Model model) {

        prepareListModel(model, keyword, role);

        User user = new User();
        user.setActive(true);

        model.addAttribute("user", user);
        model.addAttribute("openUserModal", false);
        model.addAttribute("editingUser", false);

        return "admin/users/list";
    }

    @GetMapping("/new")
    public String showCreateForm(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            Model model) {

        User user = new User();
        user.setActive(true);

        prepareModal(model, user, false, keyword, role);

        return "admin/users/list";
    }

    @PostMapping("/save")
    public String saveUser(
            @ModelAttribute("user") User user,
            @RequestParam(required = false) Long specialtyId,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) LocalDate dateOfBirth,
            @RequestParam(required = false) String address,
            @RequestParam Long roleId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {
            Role selectedRole = roleRepository.findById(roleId)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Selected role was not found."
                            )
                    );

            if (!ALLOWED_ROLES.contains(
                    normalizeRoleName(selectedRole.getName()))) {

                throw new IllegalArgumentException(
                        "The selected role is not allowed."
                );
            }

            user.setRole(selectedRole);
            user.setId(null);

            userManagementService.createUser(
                    user,
                    specialtyId,
                    phone,
                    dateOfBirth,
                    address
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "User created successfully."
            );

            return "redirect:/admin/users";

        } catch (IllegalArgumentException exception) {

            prepareModal(model, user, false, keyword, role);

            addSubmittedProfileData(
                    model,
                    specialtyId,
                    phone,
                    dateOfBirth,
                    address
            );

            model.addAttribute(
                    "errorMessage",
                    exception.getMessage()
            );

            return "admin/users/list";

        } catch (DataIntegrityViolationException exception) {

            prepareModal(model, user, false, keyword, role);

            addSubmittedProfileData(
                    model,
                    specialtyId,
                    phone,
                    dateOfBirth,
                    address
            );

            model.addAttribute(
                    "errorMessage",
                    "The user could not be created because the information conflicts with existing data."
            );

            return "admin/users/list";
        }
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(
            @PathVariable Long id,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            Model model) {

        User user = userManagementService.getUserById(id);
        user.setPassword("");

        prepareModal(model, user, true, keyword, role);
        loadProfileData(user, model);

        return "admin/users/list";
    }

    @PostMapping("/update/{id}")
    public String updateUser(
            @PathVariable Long id,
            @ModelAttribute("user") User user,
            @RequestParam(required = false) Long specialtyId,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) LocalDate dateOfBirth,
            @RequestParam(required = false) String address,
            @RequestParam Long roleId,
            @RequestParam(required = false) String newPassword,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {
            Role selectedRole = roleRepository.findById(roleId)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Selected role was not found."
                            )
                    );

            if (!ALLOWED_ROLES.contains(
                    normalizeRoleName(selectedRole.getName()))) {

                throw new IllegalArgumentException(
                        "The selected role is not allowed."
                );
            }

            user.setRole(selectedRole);

            userManagementService.updateUser(
                    id,
                    user,
                    specialtyId,
                    phone,
                    dateOfBirth,
                    address,
                    newPassword
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "User updated successfully."
            );

            return "redirect:/admin/users";

        } catch (IllegalArgumentException exception) {

            user.setId(id);
            user.setPassword("");

            prepareModal(model, user, true, keyword, role);

            addSubmittedProfileData(
                    model,
                    specialtyId,
                    phone,
                    dateOfBirth,
                    address
            );

            model.addAttribute(
                    "errorMessage",
                    exception.getMessage()
            );

            return "admin/users/list";

        } catch (DataIntegrityViolationException exception) {

            user.setId(id);
            user.setPassword("");

            prepareModal(model, user, true, keyword, role);

            addSubmittedProfileData(
                    model,
                    specialtyId,
                    phone,
                    dateOfBirth,
                    address
            );

            model.addAttribute(
                    "errorMessage",
                    "The user could not be updated because the information conflicts with existing data."
            );

            return "admin/users/list";
        }
    }

    @PostMapping("/status/{id}")
    public String changeUserStatus(
            @PathVariable Long id,
            @RequestParam boolean active,
            RedirectAttributes redirectAttributes) {

        try {
            userManagementService.changeUserStatus(id, active);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    active
                            ? "User activated successfully."
                            : "User deactivated successfully."
            );

        } catch (IllegalArgumentException exception) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    exception.getMessage()
            );
        }

        return "redirect:/admin/users";
    }
}
