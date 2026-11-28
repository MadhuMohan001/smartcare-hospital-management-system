package com.smartcare.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Optional;

@Component
public class JwtTokenService {

    private static final int MINIMUM_SECRET_BYTES = 32;

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtTokenService(
            @Value("${JWT_SECRET:}") String encodedSecret,
            @Value("${JWT_EXPIRATION_MS:86400000}") String expirationMs
    ) {
        this.signingKey = createSigningKey(encodedSecret);
        this.expirationMs = parseExpiration(expirationMs);
    }

    public String generateAccessToken(String subject) {
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Token subject is required.");
        }

        Instant issuedAt = Instant.now();
        return Jwts.builder()
                .subject(subject)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plusMillis(expirationMs)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public Optional<String> extractSubject(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }

        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String subject = claims.getSubject();
            return subject == null || subject.isBlank()
                    ? Optional.empty()
                    : Optional.of(subject);
        } catch (JwtException | IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    public boolean isTokenValid(String token) {
        return extractSubject(token).isPresent();
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    private static SecretKey createSigningKey(String encodedSecret) {
        if (encodedSecret == null || encodedSecret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET is required and must be a Base64-encoded 256-bit secret.");
        }

        byte[] secretBytes;
        try {
            secretBytes = Base64.getDecoder().decode(encodedSecret.trim());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("JWT_SECRET must be valid Base64 encoding of a 256-bit or stronger secret.");
        }

        if (secretBytes.length < MINIMUM_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must decode to at least 32 bytes for HS256.");
        }

        return Keys.hmacShaKeyFor(secretBytes);
    }

    private static long parseExpiration(String configuredExpiration) {
        if (configuredExpiration == null || configuredExpiration.isBlank()) {
            throw new IllegalStateException("JWT_EXPIRATION_MS must be a positive number of milliseconds.");
        }

        long expiration;
        try {
            expiration = Long.parseLong(configuredExpiration);
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("JWT_EXPIRATION_MS must be a positive number of milliseconds.");
        }

        if (expiration <= 0) {
            throw new IllegalStateException("JWT_EXPIRATION_MS must be a positive number of milliseconds.");
        }
        return expiration;
    }
}
