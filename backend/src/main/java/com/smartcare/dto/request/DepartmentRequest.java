package com.smartcare.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DepartmentRequest(
        @NotBlank(message = "Department name is required.")
        @Size(max = 100, message = "Department name must not exceed 100 characters.")
        String name,

        @Size(max = 1000, message = "Department description must not exceed 1000 characters.")
        String description
) {
}
