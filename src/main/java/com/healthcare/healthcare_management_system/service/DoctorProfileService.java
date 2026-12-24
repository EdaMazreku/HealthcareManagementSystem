package com.healthcare.healthcare_management_system.service;

import com.healthcare.healthcare_management_system.entity.Doctor;
import com.healthcare.healthcare_management_system.entity.User;
import com.healthcare.healthcare_management_system.repository.DoctorRepository;
import com.healthcare.healthcare_management_system.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DoctorProfileService {

    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;

    public DoctorProfileService(
            DoctorRepository doctorRepository,
            UserRepository userRepository) {

        this.doctorRepository = doctorRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void updateProfile(
            String email,
            String firstName,
            String lastName,
            String phone) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Email is required.");
        }

        email = email.trim();

        if (firstName == null || firstName.isBlank()) {
            throw new IllegalArgumentException(
                    "First name is required.");
        }

        firstName = firstName.trim();

        if (firstName.length() > 100) {
            throw new IllegalArgumentException(
                    "First name cannot exceed 100 characters.");
        }

        if (lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException(
                    "Last name is required.");
        }

        lastName = lastName.trim();

        if (lastName.length() > 100) {
            throw new IllegalArgumentException(
                    "Last name cannot exceed 100 characters.");
        }

        phone = phone == null ? null : phone.trim();

        if (phone != null && phone.isBlank()) {
            phone = null;
        }

        if (phone != null && phone.length() > 20) {
            throw new IllegalArgumentException(
                    "Phone number cannot exceed 20 characters.");
        }

        // Find doctor account.
        Doctor doctor = doctorRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Doctor account not found."));

        // Find corresponding user account.
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User account not found."));

        // Update doctor profile.
        doctor.setFirstName(firstName);
        doctor.setLastName(lastName);
        doctor.setPhone(phone);

        // Keep user information synchronized.
        user.setFirstName(firstName);
        user.setLastName(lastName);

        doctorRepository.save(doctor);
        userRepository.save(user);
    }
}
