package com.smartcare.dto.response;

import java.time.LocalDate;

public record PatientResponse(
        Long id,
        Long userId,
        LocalDate dateOfBirth,
        String gender
) {
}
