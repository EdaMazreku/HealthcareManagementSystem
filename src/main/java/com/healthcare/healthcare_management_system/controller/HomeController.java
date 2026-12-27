package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.entity.Appointment;
import com.healthcare.healthcare_management_system.entity.AppointmentStatus;
import com.healthcare.healthcare_management_system.entity.Doctor;
import com.healthcare.healthcare_management_system.entity.Patient;
import com.healthcare.healthcare_management_system.entity.MedicalRecord;

import com.healthcare.healthcare_management_system.service.AppointmentService;
import com.healthcare.healthcare_management_system.service.DoctorService;
import com.healthcare.healthcare_management_system.service.MedicalRecordService;
import com.healthcare.healthcare_management_system.service.PatientService;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Controller
public class HomeController {

    private final PatientService patientService;
    private final DoctorService doctorService;
    private final AppointmentService appointmentService;
    private final MedicalRecordService medicalRecordService;

    public HomeController(
            PatientService patientService,
            DoctorService doctorService,
            AppointmentService appointmentService,
            MedicalRecordService medicalRecordService) {

        this.patientService = patientService;
        this.doctorService = doctorService;
        this.appointmentService = appointmentService;
        this.medicalRecordService = medicalRecordService;
    }

    // HOME PAGE
    @GetMapping("/")
    public String home() {
        return "home";
    }

    // ADMIN DASHBOARD
    @GetMapping("/admin/dashboard")
    public String adminDashboard(Model model) {

        model.addAttribute(
                "activePatients",
                patientService.countActivePatients()
        );

        model.addAttribute(
                "activeDoctors",
                doctorService.countActiveDoctors()
        );

        model.addAttribute(
                "scheduledAppointments",
                appointmentService.countAppointmentsByStatus(
                        AppointmentStatus.SCHEDULED
                )
        );

        model.addAttribute(
                "completedAppointments",
                appointmentService.countAppointmentsByStatus(
                        AppointmentStatus.COMPLETED
                )
        );

        model.addAttribute(
                "cancelledAppointments",
                appointmentService.countAppointmentsByStatus(
                        AppointmentStatus.CANCELLED
                )
        );

        model.addAttribute(
                "upcomingAppointments",
                appointmentService.getUpcomingAppointments()
        );

        return "admin/dashboard";
    }

    // DOCTOR DASHBOARD
    @GetMapping("/doctor/dashboard")
    public String doctorDashboard(
            Authentication authentication,
            Model model) {

        String doctorEmail = getAuthenticatedEmail(authentication);

        Doctor doctor = doctorService.getDoctorByEmail(doctorEmail);

        if (!doctor.isActive()) {
            throw new AccessDeniedException(
                    "Doctor account is not active."
            );
        }

        List<Appointment> appointments =
                appointmentService.getAppointmentsByDoctorEmail(
                        doctorEmail
                );

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        long totalAppointments = appointments.size();

        long scheduledAppointments = appointments.stream()
                .filter(a -> a.getStatus() == AppointmentStatus.SCHEDULED)
                .count();

        long completedAppointments = appointments.stream()
                .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED)
                .count();

        long todayAppointments = appointments.stream()
                .filter(a -> a.getAppointmentDate().equals(today))
                .filter(a -> a.getStatus() == AppointmentStatus.SCHEDULED)
                .count();

        List<Appointment> upcomingAppointments = appointments.stream()
                .filter(a -> a.getStatus() == AppointmentStatus.SCHEDULED)
                .filter(a -> !LocalDateTime.of(
                        a.getAppointmentDate(),
                        a.getAppointmentTime()
                ).isBefore(now))
                .sorted(
                        Comparator.comparing(Appointment::getAppointmentDate)
                                .thenComparing(Appointment::getAppointmentTime)
                )
                .limit(5)
                .toList();

        List<MedicalRecord> recentMedicalRecords =
                medicalRecordService.getRecordsByDoctorEmail(doctorEmail)
                        .stream()
                        .sorted(
                                Comparator.comparing(
                                        MedicalRecord::getRecordDate,
                                        Comparator.reverseOrder()
                                )
                        )
                        .limit(5)
                        .toList();

        model.addAttribute("doctor", doctor);

        model.addAttribute("totalAppointments", totalAppointments);
        model.addAttribute("scheduledAppointments", scheduledAppointments);
        model.addAttribute("completedAppointments", completedAppointments);
        model.addAttribute("todayAppointments", todayAppointments);

        model.addAttribute(
                "myPatients",
                appointmentService.getPatientsByDoctorEmail(doctorEmail).size()
        );

        model.addAttribute(
                "upcomingAppointments",
                upcomingAppointments
        );

        model.addAttribute(
                "recentMedicalRecords",
                recentMedicalRecords
        );

        return "doctor/dashboard";
    }

    // PATIENT DASHBOARD
    @GetMapping("/patient/dashboard")
    public String patientDashboard(
            Authentication authentication,
            Model model) {

        String patientEmail = getAuthenticatedEmail(authentication);

        Patient patient = patientService.getPatientByUserEmail(patientEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Patient profile not found."
                        )
                );

        if (!patient.isActive()) {
            throw new AccessDeniedException(
                    "Patient account is not active."
            );
        }

        List<Appointment> appointments =
                appointmentService.getAppointmentsByPatientEmail(
                        patientEmail
                );

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        long totalAppointments = appointments.size();

        long scheduledAppointments = appointments.stream()
                .filter(a -> a.getStatus() == AppointmentStatus.SCHEDULED)
                .count();

        long completedAppointments = appointments.stream()
                .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED)
                .count();

        long cancelledAppointments = appointments.stream()
                .filter(a -> a.getStatus() == AppointmentStatus.CANCELLED)
                .count();

        List<Appointment> upcomingAppointments = appointments.stream()
                .filter(a -> a.getStatus() == AppointmentStatus.SCHEDULED)
                .filter(a -> !LocalDateTime.of(
                        a.getAppointmentDate(),
                        a.getAppointmentTime()
                ).isBefore(now))
                .sorted(
                        Comparator.comparing(Appointment::getAppointmentDate)
                                .thenComparing(Appointment::getAppointmentTime)
                )
                .limit(5)
                .toList();

        List<MedicalRecord> medicalRecords =
                medicalRecordService.getRecordsByPatientEmail(patientEmail);

        List<MedicalRecord> recentMedicalRecords =
                medicalRecords.stream()
                        .sorted(
                                Comparator.comparing(
                                        MedicalRecord::getRecordDate,
                                        Comparator.reverseOrder()
                                )
                        )
                        .limit(5)
                        .toList();

        // DASHBOARD DATA
        model.addAttribute("patient", patient);

        model.addAttribute("totalAppointments", totalAppointments);
        model.addAttribute("scheduledAppointments", scheduledAppointments);
        model.addAttribute("completedAppointments", completedAppointments);
        model.addAttribute("cancelledAppointments", cancelledAppointments);

        model.addAttribute("upcomingAppointments", upcomingAppointments);

        model.addAttribute("totalMedicalRecords", medicalRecords.size());
        model.addAttribute("recentMedicalRecords", recentMedicalRecords);

        model.addAttribute("today", today);

        return "patient/dashboard";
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
}
