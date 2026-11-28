package com.smartcare.controller;

import com.smartcare.dto.response.QueueEntryResponse;
import com.smartcare.entity.enums.QueueEntryStatus;
import com.smartcare.security.JwtAuthenticationFilter;
import com.smartcare.security.JwtTokenService;
import com.smartcare.security.QueueWebSocketAuthorizationInterceptor;
import com.smartcare.security.QueueWebSocketConfiguration;
import com.smartcare.security.SecurityConfig;
import com.smartcare.exception.GlobalExceptionHandler;
import com.smartcare.service.QueueManagementService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(QueueController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        GlobalExceptionHandler.class,
        QueueWebSocketConfiguration.class
})
class QueueControllerTest {

    @MockitoBean
    private QueueManagementService queueManagementService;

    @MockitoBean
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private QueueWebSocketAuthorizationInterceptor queueWebSocketAuthorizationInterceptor;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void checkInReturns201AndOnlySafeQueueFields() throws Exception {
        authenticateAs("patient@example.com", "ROLE_PATIENT");
        when(queueManagementService.checkIn(any(), any())).thenReturn(
                new QueueEntryResponse(
                        40L,
                        20L,
                        LocalDate.now(),
                        1,
                        QueueEntryStatus.WAITING,
                        0,
                        1,
                        LocalDateTime.now(),
                        null,
                        null,
                        null
                )
        );

        mockMvc.perform(post("/api/queue/check-in")
                        .header("Authorization", "Bearer test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "appointmentId": 30
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.queueNumber").value(1))
                .andExpect(jsonPath("$.data.position").value(1))
                .andExpect(jsonPath("$.data.patientId").doesNotExist())
                .andExpect(jsonPath("$.data.appointmentId").doesNotExist());
    }

    @Test
    void checkInRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/queue/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"appointmentId\":30}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void checkInRequiresPatientRole() throws Exception {
        authenticateAs("doctor@example.com", "ROLE_DOCTOR");

        mockMvc.perform(post("/api/queue/check-in")
                        .header("Authorization", "Bearer test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"appointmentId\":30}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidCheckInRequestReturns400() throws Exception {
        authenticateAs("patient@example.com", "ROLE_PATIENT");

        mockMvc.perform(post("/api/queue/check-in")
                        .header("Authorization", "Bearer test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.appointmentId").exists())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("patientId")
                )));
    }

    private void authenticateAs(String email, String authority) {
        when(jwtTokenService.extractSubject("test-token")).thenReturn(Optional.of(email));
        when(userDetailsService.loadUserByUsername(email)).thenReturn(
                User.withUsername(email)
                        .password("not-used-by-token-filter")
                        .authorities(authority)
                        .build()
        );
    }
}
