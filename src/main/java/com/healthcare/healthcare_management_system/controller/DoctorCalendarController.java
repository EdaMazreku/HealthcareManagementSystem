package com.healthcare.healthcare_management_system.controller;

import com.healthcare.healthcare_management_system.dto.DoctorCalendarEvent;
import com.healthcare.healthcare_management_system.entity.Appointment;
import com.healthcare.healthcare_management_system.entity.DoctorAvailability;
import com.healthcare.healthcare_management_system.service.AppointmentService;
import com.healthcare.healthcare_management_system.service.DoctorAvailabilityService;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/doctor/calendar")
public class DoctorCalendarController {

    private final AppointmentService appointmentService;
    private final DoctorAvailabilityService availabilityService;

    public DoctorCalendarController(
            AppointmentService appointmentService,
            DoctorAvailabilityService availabilityService) {

        this.appointmentService = appointmentService;
        this.availabilityService = availabilityService;
    }

    // DOCTOR CALENDAR PAGE
    @GetMapping
    public String showCalendar(Model model) {

        return "doctor/calendar";
    }

    // CALENDAR EVENTS
    @GetMapping("/events")
    @ResponseBody
    @Transactional(readOnly = true)
    public List<DoctorCalendarEvent> getCalendarEvents(
            @RequestParam String start,
            @RequestParam String end,
            Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            throw new IllegalArgumentException(
                    "Authentication is required."
            );
        }

        String doctorEmail = authentication.getName();

        LocalDate startDate = parseCalendarDate(start);
        LocalDate endDate = parseCalendarDate(end);

        if (!endDate.isAfter(startDate)) {
            throw new IllegalArgumentException(
                    "Invalid calendar date range."
            );
        }

        List<DoctorCalendarEvent> events = new ArrayList<>();

        // 1. APPOINTMENTS

        List<Appointment> appointments =
                appointmentService.getAppointmentsByDoctorEmail(doctorEmail);

        for (Appointment appointment : appointments) {

            LocalDate appointmentDate =
                    appointment.getAppointmentDate();

            if (appointmentDate.isBefore(startDate) ||
                    !appointmentDate.isBefore(endDate)) {
                continue;
            }

            String patientName =
                    appointment.getPatient().getFirstName() + " " +
                            appointment.getPatient().getLastName();

            String color = switch (appointment.getStatus()) {
                case SCHEDULED -> "#2563eb";
                case COMPLETED -> "#16a34a";
                case CANCELLED -> "#dc2626";
            };

            Map<String, Object> properties = new HashMap<>();

            properties.put("type", "APPOINTMENT");
            properties.put("patientName", patientName);
            properties.put("status", appointment.getStatus().name());
            properties.put("notes", appointment.getNotes());

            events.add(new DoctorCalendarEvent(
                    "appointment-" + appointment.getId(),
                    patientName,
                    appointmentDate.atTime(
                            appointment.getAppointmentTime()
                    ),
                    null,
                    color,
                    "auto",
                    properties
            ));
        }

        // 2. DOCTOR AVAILABILITY

        List<DoctorAvailability> schedules =
                availabilityService.getByDoctorEmail(doctorEmail);

        for (DoctorAvailability schedule : schedules) {

            if (!schedule.isActive()) {
                continue;
            }

            DayOfWeek availableDay = schedule.getDayOfWeek();

            if (availableDay == null) {
                continue;
            }

            // Expand the weekly schedule into calendar dates.
            for (LocalDate date = startDate;
                 date.isBefore(endDate);
                 date = date.plusDays(1)) {

                if (date.getDayOfWeek() != availableDay) {
                    continue;
                }

                Map<String, Object> properties = new HashMap<>();

                properties.put("type", "AVAILABILITY");
                properties.put("availabilityId", schedule.getId());

                events.add(new DoctorCalendarEvent(
                        "availability-" + schedule.getId() + "-" + date,
                        "Available",
                        date.atTime(schedule.getStartTime()),
                        date.atTime(schedule.getEndTime()),
                        "#16a34a",
                        "background",
                        properties
                ));
            }
        }

        return events;
    }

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
