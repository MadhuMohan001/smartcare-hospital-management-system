package com.smartcare.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserRegistrationRequest(
        @NotBlank(message = "Full name is required.")
        @Size(max = 120, message = "Full name must not exceed 120 characters.")
        String fullName,

        @NotBlank(message = "Email is required.")
        @Email(message = "Email must be valid.")
        @Size(max = 254, message = "Email must not exceed 254 characters.")
        String email,

        @NotBlank(message = "Password is required.")
        @Size(max = 255, message = "Password must not exceed 255 characters.")
        String password,

        @Size(max = 20, message = "Phone number must not exceed 20 characters.")
        @Pattern(regexp = "^[+0-9().\\s-]*$", message = "Phone number contains unsupported characters.")
        String phoneNumber
) {
}
