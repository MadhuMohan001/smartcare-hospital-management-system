package com.smartcare.dto.request;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public record AppointmentRequest(
        @NotNull(message = "Doctor ID is required.")
        @Positive(message = "Doctor ID must be positive.")
        Long doctorId,

        @NotNull(message = "Appointment date is required.")
        @FutureOrPresent(message = "Appointment date must be today or in the future.")
        LocalDate appointmentDate,

        @NotNull(message = "Appointment start time is required.")
        LocalTime startTime,

        @Size(max = 1000, message = "Appointment reason must not exceed 1000 characters.")
        String reason
) {
}
