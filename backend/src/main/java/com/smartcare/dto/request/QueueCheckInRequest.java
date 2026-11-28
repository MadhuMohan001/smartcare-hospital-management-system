package com.smartcare.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record QueueCheckInRequest(
        @NotNull(message = "Appointment ID is required.")
        @Positive(message = "Appointment ID must be positive.")
        Long appointmentId
) {
}
