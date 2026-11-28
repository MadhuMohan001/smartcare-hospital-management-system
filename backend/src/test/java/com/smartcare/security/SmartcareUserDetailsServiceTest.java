package com.smartcare.security;

import com.smartcare.entity.User;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SmartcareUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private SmartcareUserDetailsService userDetailsService;

    @Test
    void loadsActiveUserAndMapsRoleAuthority() {
        User user = createUser("doctor@example.com", "bcrypt-hash", UserRole.ROLE_DOCTOR, true);
        when(userRepository.findByEmail("doctor@example.com")).thenReturn(Optional.of(user));

        UserDetails userDetails = userDetailsService.loadUserByUsername("doctor@example.com");

        assertEquals("doctor@example.com", userDetails.getUsername());
        assertEquals("bcrypt-hash", userDetails.getPassword());
        assertEquals("ROLE_DOCTOR", userDetails.getAuthorities().iterator().next().getAuthority());
        assertTrue(userDetails.isEnabled());
    }

    @Test
    void mapsInactiveUserToDisabledAccount() {
        User user = createUser("patient@example.com", "bcrypt-hash", UserRole.ROLE_PATIENT, false);
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(user));

        UserDetails userDetails = userDetailsService.loadUserByUsername("patient@example.com");

        assertFalse(userDetails.isEnabled());
    }

    @Test
    void throwsSafeMessageWhenUserDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        UsernameNotFoundException exception = assertThrows(
                UsernameNotFoundException.class,
                () -> userDetailsService.loadUserByUsername("missing@example.com")
        );

        assertEquals("User not found.", exception.getMessage());
    }

    private static User createUser(String email, String password, UserRole role, boolean active) {
        User user = mock(User.class);
        when(user.getEmail()).thenReturn(email);
        when(user.getPassword()).thenReturn(password);
        when(user.getRole()).thenReturn(role);
        when(user.isActive()).thenReturn(active);
        return user;
    }
}
