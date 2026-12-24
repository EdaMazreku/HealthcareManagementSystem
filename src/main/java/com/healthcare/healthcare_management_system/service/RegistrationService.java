package com.healthcare.healthcare_management_system.service;

import com.healthcare.healthcare_management_system.entity.Patient;
import com.healthcare.healthcare_management_system.entity.User;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {

    private final UserService userService;
    private final PatientService patientService;

    public RegistrationService(
            UserService userService,
            PatientService patientService) {

        this.userService = userService;
        this.patientService = patientService;
    }

    @Transactional
    public User registerPatient(User user) {

        // Register the user account.
        User savedUser = userService.registerUser(user);

        // Create the linked patient profile.
        Patient patient = new Patient();

        patient.setFirstName(savedUser.getFirstName());
        patient.setLastName(savedUser.getLastName());
        patient.setEmail(savedUser.getEmail());
        patient.setUser(savedUser);
        patient.setActive(true);

        patientService.savePatient(patient);

        return savedUser;
    }
}
