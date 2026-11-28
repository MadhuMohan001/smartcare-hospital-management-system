package com.smartcare.dto.response;

public record AuthenticationResponse(
        String accessToken,
        String tokenType,
        long expiresInMs,
        UserResponse user
) {
}
