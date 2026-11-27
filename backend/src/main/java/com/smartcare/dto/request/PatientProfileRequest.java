package com.smartcare.dto.request;

import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PatientProfileRequest(
        @PastOrPresent(message = "Date of birth must not be in the future.")
        LocalDate dateOfBirth,

        @Size(max = 32, message = "Gender must not exceed 32 characters.")
        String gender,

        @Size(max = 1000, message = "Address must not exceed 1000 characters.")
        String address,

        @Size(max = 100, message = "Emergency contact must not exceed 100 characters.")
        String emergencyContact
) {
}
