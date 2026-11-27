package com.smartcare.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record DoctorRequest(
        @NotBlank(message = "Full name is required.")
        @Size(max = 120, message = "Full name must not exceed 120 characters.")
        String fullName,

        @NotBlank(message = "Email is required.")
        @Email(message = "Email must be valid.")
        @Size(max = 254, message = "Email must not exceed 254 characters.")
        String email,

        @Size(max = 20, message = "Phone number must not exceed 20 characters.")
        @Pattern(regexp = "^[+0-9().\\s-]*$", message = "Phone number contains unsupported characters.")
        String phoneNumber,

        @NotNull(message = "Department ID is required.")
        @Positive(message = "Department ID must be positive.")
        Long departmentId,

        @NotBlank(message = "Specialization is required.")
        @Size(max = 120, message = "Specialization must not exceed 120 characters.")
        String specialization,

        @Size(max = 200, message = "Qualification must not exceed 200 characters.")
        String qualification,

        @NotNull(message = "Experience years is required.")
        @PositiveOrZero(message = "Experience years must not be negative.")
        Integer experienceYears,

        @NotNull(message = "Consultation fee is required.")
        @DecimalMin(value = "0.00", message = "Consultation fee must not be negative.")
        @Digits(integer = 8, fraction = 2, message = "Consultation fee must fit DECIMAL(10,2).")
        BigDecimal consultationFee,

        @NotNull(message = "Average consultation duration is required.")
        @Positive(message = "Average consultation duration must be positive.")
        Integer averageConsultationMinutes
) {
}
