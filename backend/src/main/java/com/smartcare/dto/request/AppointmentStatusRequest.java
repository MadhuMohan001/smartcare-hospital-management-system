package com.smartcare.dto.request;

import com.smartcare.entity.enums.AppointmentStatus;
import jakarta.validation.constraints.NotNull;

public record AppointmentStatusRequest(
        @NotNull(message = "Appointment status is required.")
        AppointmentStatus status
) {
}
