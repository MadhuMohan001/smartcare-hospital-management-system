package com.smartcare.dto.response;

public record DepartmentResponse(
        Long id,
        String name,
        String description,
        boolean active
) {
}
