package com.smartcare.dto.response;

import java.time.LocalDate;

public record PatientClinicalSummaryResponse(
        Long id,
        String fullName,
        LocalDate dateOfBirth,
        String gender
) {
}
