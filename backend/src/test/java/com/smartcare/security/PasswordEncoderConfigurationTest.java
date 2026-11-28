package com.smartcare.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordEncoderConfigurationTest {

    @Test
    void bcryptEncoderHashesAndMatchesPasswords() {
        PasswordEncoder passwordEncoder = new PasswordEncoderConfiguration().passwordEncoder();
        String password = "test-password";
        String passwordHash = passwordEncoder.encode(password);

        assertNotEquals(password, passwordHash);
        assertTrue(passwordEncoder.matches(password, passwordHash));
        assertFalse(passwordEncoder.matches("different-password", passwordHash));
    }
}
