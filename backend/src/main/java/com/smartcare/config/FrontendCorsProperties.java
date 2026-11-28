package com.smartcare.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Arrays;
import java.util.List;

@ConfigurationProperties(prefix = "smartcare.cors")
public record FrontendCorsProperties(String allowedOrigins) {

    public FrontendCorsProperties {
        if (allowedOrigins == null || allowedOrigins.isBlank()) {
            throw new IllegalStateException("At least one explicit frontend origin must be configured.");
        }
    }

    public List<String> originList() {
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .distinct()
                .toList();
        if (origins.isEmpty() || origins.contains("*")) {
            throw new IllegalStateException("Frontend origins must be explicit and cannot include a wildcard.");
        }
        return origins;
    }
}
