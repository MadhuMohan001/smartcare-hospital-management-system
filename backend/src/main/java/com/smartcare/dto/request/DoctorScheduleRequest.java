package com.smartcare.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Max;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record DoctorScheduleRequest(
        @NotNull(message = "Day of week is required.")
        DayOfWeek dayOfWeek,

        @NotNull(message = "Schedule start time is required.")
        LocalTime startTime,

        @NotNull(message = "Schedule end time is required.")
        LocalTime endTime,

        @NotNull(message = "Slot duration is required.")
        @Positive(message = "Slot duration must be positive.")
        @Max(value = 1440, message = "Slot duration must not exceed one day.")
        Integer slotDurationMinutes
) {
}
