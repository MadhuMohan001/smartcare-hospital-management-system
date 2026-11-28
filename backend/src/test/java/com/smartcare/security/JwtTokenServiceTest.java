package com.smartcare.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtTokenServiceTest {

    private String encodedSecret;
    private JwtTokenService jwtTokenService;

    @BeforeEach
    void setUp() {
        encodedSecret = createEncodedSecret(32);
        jwtTokenService = new JwtTokenService(encodedSecret, "86400000");
    }

    @Test
    void generatesAndValidatesAccessTokenForEmailSubject() {
        String token = jwtTokenService.generateAccessToken("patient@example.com");

        assertTrue(jwtTokenService.isTokenValid(token));
        assertEquals("patient@example.com", jwtTokenService.extractSubject(token).orElseThrow());
    }

    @Test
    void rejectsMalformedAndIncorrectlySignedTokens() {
        String validToken = jwtTokenService.generateAccessToken("patient@example.com");
        JwtTokenService otherService = new JwtTokenService(createEncodedSecret(32), "86400000");

        assertFalse(jwtTokenService.isTokenValid("not-a-jwt"));
        assertFalse(otherService.isTokenValid(validToken));
        assertTrue(jwtTokenService.extractSubject("not-a-jwt").isEmpty());
    }

    @Test
    void rejectsExpiredTokens() throws InterruptedException {
        JwtTokenService shortLivedService = new JwtTokenService(encodedSecret, "1");
        String token = shortLivedService.generateAccessToken("patient@example.com");
        Thread.sleep(25);

        assertFalse(shortLivedService.isTokenValid(token));
        assertTrue(shortLivedService.extractSubject(token).isEmpty());
    }

    @Test
    void rejectsMissingMalformedAndWeakSecrets() {
        IllegalStateException missingSecret = assertThrows(
                IllegalStateException.class,
                () -> new JwtTokenService("", "86400000")
        );
        assertFalse(missingSecret.getMessage().contains(encodedSecret));

        assertThrows(IllegalStateException.class, () -> new JwtTokenService("not-base64", "86400000"));
        assertThrows(IllegalStateException.class, () -> new JwtTokenService(createEncodedSecret(16), "86400000"));
    }

    @Test
    void rejectsInvalidTokenExpirationConfiguration() {
        assertThrows(IllegalStateException.class, () -> new JwtTokenService(encodedSecret, "0"));
        assertThrows(IllegalStateException.class, () -> new JwtTokenService(encodedSecret, "not-a-number"));
    }

    @Test
    void rejectsBlankSubject() {
        assertThrows(IllegalArgumentException.class, () -> jwtTokenService.generateAccessToken(" "));
    }

    private static String createEncodedSecret(int byteCount) {
        byte[] secret = new byte[byteCount];
        new SecureRandom().nextBytes(secret);
        return Base64.getEncoder().encodeToString(secret);
    }
}
