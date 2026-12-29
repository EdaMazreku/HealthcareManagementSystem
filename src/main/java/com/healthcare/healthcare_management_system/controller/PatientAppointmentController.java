package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.dto.AppointmentCalendarEvent;
import com.healthcare.healthcare_management_system.entity.Appointment;
import com.healthcare.healthcare_management_system.entity.AppointmentStatus;
import com.healthcare.healthcare_management_system.entity.Patient;
import com.healthcare.healthcare_management_system.service.AppointmentService;
import com.healthcare.healthcare_management_system.service.DoctorService;
import com.healthcare.healthcare_management_system.service.PatientService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;

@Controller
@RequestMapping("/patient/appointments")
public class PatientAppointmentController {

    private final AppointmentService appointmentService;
    private final PatientService patientService;
    private final DoctorService doctorService;

    public PatientAppointmentController(
            AppointmentService appointmentService,
            PatientService patientService,
            DoctorService doctorService) {

        this.appointmentService = appointmentService;
        this.patientService = patientService;
        this.doctorService = doctorService;
    }

    // DISPLAY PATIENT APPOINTMENTS
    @GetMapping
    public String getMyAppointments(
            Authentication authentication,
            Model model) {

        Patient patient = getAuthenticatedPatient(authentication);

        List<Appointment> appointments =
                appointmentService.getAppointmentsByPatient(patient.getId());

        prepareAppointmentModel(model, patient, appointments);

        return "patient/appointments/list";
    }

    // DISPLAY BOOKING FORM
    @GetMapping("/new")
    public String showBookingForm(
            Authentication authentication,
            Model model) {

        getAuthenticatedPatient(authentication);

        model.addAttribute(
                "doctors",
                doctorService.getActiveDoctors()
        );

        model.addAttribute("minDate", LocalDate.now());

        return "appointments/patient-form";
    }

    // BOOK APPOINTMENT
    @PostMapping("/book")
    public String bookAppointment(
            Authentication authentication,
            @RequestParam Long doctorId,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate appointmentDate,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime appointmentTime,
            @RequestParam(required = false) String notes,
            Model model,
            RedirectAttributes redirectAttributes) {

        Patient patient = getAuthenticatedPatient(authentication);

        try {
            appointmentService.bookAppointment(
                    authentication.getName(),
                    doctorId,
                    appointmentDate,
                    appointmentTime,
                    notes
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Your appointment was booked successfully."
            );

            return "redirect:/patient/appointments";

        } catch (IllegalArgumentException exception) {

            List<Appointment> appointments =
                    appointmentService.getAppointmentsByPatient(patient.getId());

            prepareAppointmentModel(model, patient, appointments);

            model.addAttribute("errorMessage", exception.getMessage());
            model.addAttribute("selectedDoctorId", doctorId);
            model.addAttribute("appointmentDate", appointmentDate);
            model.addAttribute("appointmentTime", appointmentTime);
            model.addAttribute("notes", notes);
            model.addAttribute("openBookingModal", true);

            return "patient/appointments/list";
        }
    }

    // CANCEL APPOINTMENT
    @PostMapping("/cancel/{id}")
    public String cancelAppointment(
            @PathVariable Long id,
            Authentication authentication,
            Model model,
            RedirectAttributes redirectAttributes) {

        Patient patient = getAuthenticatedPatient(authentication);

        try {
            appointmentService.cancelAppointment(
                    id,
                    authentication.getName()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Your appointment was cancelled successfully."
            );

            return "redirect:/patient/appointments";

        } catch (IllegalArgumentException exception) {

            List<Appointment> appointments =
                    appointmentService.getAppointmentsByPatient(patient.getId());

            prepareAppointmentModel(model, patient, appointments);

            model.addAttribute("errorMessage", exception.getMessage());

            return "patient/appointments/list";
        }
    }

    // PATIENT CALENDAR EVENTS
    @GetMapping("/calendar/events")
    @ResponseBody
    @Transactional(readOnly = true)
    public List<AppointmentCalendarEvent> getCalendarEvents(
            @RequestParam String start,
            @RequestParam String end,
            Authentication authentication) {

        Patient patient = getAuthenticatedPatient(authentication);

        LocalDate startDate = parseCalendarDate(start);
        LocalDate endDate = parseCalendarDate(end);

        if (!endDate.isAfter(startDate)) {
            throw new IllegalArgumentException(
                    "Invalid calendar date range."
            );
        }

        return appointmentService
                .getAppointmentsByPatient(patient.getId())
                .stream()
                .filter(appointment ->
                        !appointment.getAppointmentDate().isBefore(startDate)
                                && appointment.getAppointmentDate().isBefore(endDate)
                )
                .map(appointment -> {

                    String doctorName =
                            appointment.getDoctor().getFirstName() + " " +
                                    appointment.getDoctor().getLastName();

                    String patientName =
                            appointment.getPatient().getFirstName() + " " +
                                    appointment.getPatient().getLastName();

                    String color = switch (appointment.getStatus()) {
                        case SCHEDULED -> "#2563eb";
                        case COMPLETED -> "#16a34a";
                        case CANCELLED -> "#dc2626";
                    };

                    return new AppointmentCalendarEvent(
                            appointment.getId(),
                            doctorName,
                            LocalDateTime.of(
                                    appointment.getAppointmentDate(),
                                    appointment.getAppointmentTime()
                            ),
                            color,
                            patientName,
                            doctorName,
                            appointment.getStatus().name(),
                            appointment.getNotes()
                    );
                })
                .toList();
    }

    // PREPARE APPOINTMENT PAGE DATA
    private void prepareAppointmentModel(
            Model model,
            Patient patient,
            List<Appointment> appointments) {

        model.addAttribute("appointments", appointments);
        model.addAttribute("patient", patient);

        model.addAttribute(
                "doctors",
                doctorService.getActiveDoctors()
        );

        model.addAttribute("minDate", LocalDate.now());

        model.addAttribute(
                "scheduledCount",
                appointments.stream()
                        .filter(a -> a.getStatus() == AppointmentStatus.SCHEDULED)
                        .count()
        );

        model.addAttribute(
                "completedCount",
                appointments.stream()
                        .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED)
                        .count()
        );

        model.addAttribute(
                "cancelledCount",
                appointments.stream()
                        .filter(a -> a.getStatus() == AppointmentStatus.CANCELLED)
                        .count()
        );

        model.addAttribute(
                "appointmentStatuses",
                AppointmentStatus.values()
        );
    }

    // GET AUTHENTICATED PATIENT
    private Patient getAuthenticatedPatient(
            Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            throw new AccessDeniedException(
                    "Authentication is required."
            );
        }

        return patientService.getPatientByUserEmail(authentication.getName())
                .filter(Patient::isActive)
                .orElseThrow(() ->
                        new AccessDeniedException(
                                "Active patient profile not found."
                        ));
    }

    // PARSE CALENDAR DATE
    private LocalDate parseCalendarDate(String dateTime) {

        if (dateTime == null || dateTime.length() < 10) {
            throw new IllegalArgumentException(
                    "Invalid calendar date."
            );
        }

        try {
            return LocalDate.parse(dateTime.substring(0, 10));

        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(
                    "Invalid calendar date."
            );
        }
    }
}
