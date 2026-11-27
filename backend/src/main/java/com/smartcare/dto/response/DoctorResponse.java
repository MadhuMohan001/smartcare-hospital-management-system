package com.smartcare.dto.response;

import java.math.BigDecimal;

public record DoctorResponse(
        Long id,
        Long userId,
        String fullName,
        Long departmentId,
        String specialization,
        String qualification,
        Integer experienceYears,
        BigDecimal consultationFee,
        Integer averageConsultationMinutes,
        boolean available
) {
}
