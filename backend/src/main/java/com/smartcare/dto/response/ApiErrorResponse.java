package com.smartcare.dto.response;

import java.time.Instant;
import java.util.Map;

public record ApiErrorResponse(
        boolean success,
        String message,
        int status,
        String error,
        Instant timestamp,
        String path,
        Map<String, String> validationErrors
) {
}
