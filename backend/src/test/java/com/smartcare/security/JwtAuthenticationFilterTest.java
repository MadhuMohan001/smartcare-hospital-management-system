package com.smartcare.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.security.SecureRandom;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    private JwtTokenService jwtTokenService;
    private UserDetailsService userDetailsService;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);
        jwtTokenService = new JwtTokenService(Base64.getEncoder().encodeToString(secret), "86400000");
        userDetailsService = mock(UserDetailsService.class);
        filter = new JwtAuthenticationFilter(jwtTokenService, userDetailsService);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatesUsingCurrentDatabaseUserDetails() throws Exception {
        String email = "patient@example.com";
        String token = jwtTokenService.generateAccessToken(email);
        UserDetails userDetails = User.withUsername(email)
                .password("bcrypt-hash")
                .authorities("ROLE_PATIENT")
                .build();
        when(userDetailsService.loadUserByUsername(email)).thenReturn(userDetails);

        doFilterWithBearerToken(token);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertEquals(userDetails, authentication.getPrincipal());
        assertEquals("ROLE_PATIENT", authentication.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    void ignoresInvalidTokenWithoutLoadingUser() throws Exception {
        doFilterWithBearerToken("malformed-token");

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(userDetailsService);
    }

    @Test
    void doesNotAuthenticateDisabledUser() throws Exception {
        String email = "inactive@example.com";
        UserDetails disabledUser = User.withUsername(email)
                .password("bcrypt-hash")
                .authorities("ROLE_PATIENT")
                .disabled(true)
                .build();
        when(userDetailsService.loadUserByUsername(email)).thenReturn(disabledUser);

        doFilterWithBearerToken(jwtTokenService.generateAccessToken(email));

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    private void doFilterWithBearerToken(String token) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (filterRequest, filterResponse) -> { };

        filter.doFilter(request, response, chain);
    }
}
