package com.smartcare.service;

import com.smartcare.dto.request.LoginRequest;
import com.smartcare.dto.request.UserRegistrationRequest;
import com.smartcare.dto.response.AuthenticationResponse;
import com.smartcare.dto.response.UserResponse;
import com.smartcare.entity.User;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.exception.DuplicateResourceException;
import com.smartcare.entity.Patient;
import com.smartcare.repository.PatientRepository;
import com.smartcare.repository.UserRepository;
import com.smartcare.security.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtTokenService jwtTokenService;

    @InjectMocks
    private AuthenticationService authenticationService;

    @Test
    void registersPatientWithEncodedPasswordAndSafeResponse() {
        String rawPassword = "safe-password-123";
        PasswordEncoder bcryptPasswordEncoder = new BCryptPasswordEncoder();
        when(userRepository.existsByEmail("patient@example.com")).thenReturn(false);
        when(passwordEncoder.encode(rawPassword)).thenAnswer(invocation ->
                bcryptPasswordEncoder.encode(invocation.getArgument(0))
        );
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(patientRepository.save(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = authenticationService.register(
                new UserRegistrationRequest("Patient One", " Patient@Example.com ", rawPassword, "555-0101")
        );

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        verify(patientRepository).save(any(Patient.class));
        User savedUser = userCaptor.getValue();
        assertEquals("patient@example.com", savedUser.getEmail());
        assertNotEquals(rawPassword, savedUser.getPassword());
        assertTrue(bcryptPasswordEncoder.matches(rawPassword, savedUser.getPassword()));
        assertEquals(UserRole.ROLE_PATIENT, savedUser.getRole());
        assertEquals("patient@example.com", response.email());
        assertEquals(UserRole.ROLE_PATIENT, response.role());
        assertFalse(response.toString().contains(savedUser.getPassword()));
    }

    @Test
    void rejectsDuplicateRegistration() {
        when(userRepository.existsByEmail("patient@example.com")).thenReturn(true);

        assertThrows(
                DuplicateResourceException.class,
                () -> authenticationService.register(
                        new UserRegistrationRequest("Patient One", "patient@example.com", "password", null)
                )
        );

        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void logsInAndReturnsAccessTokenAndSafeUser() {
        User user = user("patient@example.com", "hash", UserRole.ROLE_PATIENT);
        when(jwtTokenService.getExpirationMs()).thenReturn(86_400_000L);
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                "patient@example.com",
                null,
                java.util.List.of()
        );
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(user));
        when(jwtTokenService.generateAccessToken("patient@example.com")).thenReturn("signed-access-token");

        AuthenticationResponse response = authenticationService.login(
                new LoginRequest(" Patient@Example.com ", "correct-password")
        );

        assertEquals("signed-access-token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(86_400_000L, response.expiresInMs());
        assertEquals("patient@example.com", response.user().email());
        assertEquals(UserRole.ROLE_PATIENT, response.user().role());
        assertFalse(response.toString().contains("hash"));

        ArgumentCaptor<Authentication> authenticationCaptor = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(authenticationCaptor.capture());
        assertEquals("patient@example.com", authenticationCaptor.getValue().getPrincipal());
        assertEquals("correct-password", authenticationCaptor.getValue().getCredentials());
    }

    @Test
    void returnsGenericAuthenticationErrorForInvalidCredentials() {
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("User not found."));

        BadCredentialsException exception = assertThrows(
                BadCredentialsException.class,
                () -> authenticationService.login(new LoginRequest("missing@example.com", "wrong-password"))
        );

        assertEquals("Invalid email or password.", exception.getMessage());
        verifyNoInteractions(jwtTokenService);
    }

    private static User user(String email, String passwordHash, UserRole role) {
        User user = new User("Patient One", email, passwordHash, "555-0101");
        user.setRole(role);
        return user;
    }
}
