package com.smartcare.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record QueuePriorityRequest(
        @NotNull(message = "Priority is required.")
        @Min(value = 0, message = "Priority must be 0 (normal) or 1 (emergency).")
        @Max(value = 1, message = "Priority must be 0 (normal) or 1 (emergency).")
        Integer priority
) {
}
