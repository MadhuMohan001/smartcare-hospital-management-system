package com.smartcare.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DoctorProfileUpdateRequest(
        @NotBlank(message = "Full name is required.")
        @Size(max = 120, message = "Full name must not exceed 120 characters.")
        String fullName,

        @Size(max = 20, message = "Phone number must not exceed 20 characters.")
        @Pattern(regexp = "^[+0-9().\\s-]*$", message = "Phone number contains unsupported characters.")
        String phoneNumber,

        @NotBlank(message = "Specialization is required.")
        @Size(max = 120, message = "Specialization must not exceed 120 characters.")
        String specialization,

        @Size(max = 200, message = "Qualification must not exceed 200 characters.")
        String qualification
) {
}
