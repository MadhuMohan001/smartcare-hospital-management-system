package com.smartcare.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DoctorCreateRequest(
        @NotNull(message = "Doctor profile is required.")
        @Valid
        DoctorRequest profile,

        @NotBlank(message = "An initial password is required.")
        @Size(min = 8, max = 255, message = "Initial password must be between 8 and 255 characters.")
        String initialPassword
) {
}
