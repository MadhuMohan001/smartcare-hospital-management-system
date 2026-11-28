package com.smartcare.controller;

import com.smartcare.dto.response.AppointmentResponse;
import com.smartcare.entity.enums.AppointmentStatus;
import com.smartcare.exception.GlobalExceptionHandler;
import com.smartcare.security.JwtAuthenticationFilter;
import com.smartcare.security.JwtTokenService;
import com.smartcare.security.SecurityConfig;
import com.smartcare.service.AppointmentService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AppointmentController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
class AppointmentControllerTest {

    @MockitoBean
    private AppointmentService appointmentService;

    @MockitoBean
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void patientCanBookWithTheAppointmentRequestContract() throws Exception {
        when(jwtTokenService.extractSubject("test-token")).thenReturn(Optional.of("patient@example.com"));
        when(userDetailsService.loadUserByUsername("patient@example.com")).thenReturn(
                User.withUsername("patient@example.com")
                        .password("not-used-by-token-filter")
                        .authorities("ROLE_PATIENT")
                        .build()
        );
        when(appointmentService.bookAppointment(any(), any())).thenReturn(
                new AppointmentResponse(
                        42L,
                        7L,
                        12L,
                        LocalDate.of(2099, 1, 15),
                        LocalTime.of(10, 30),
                        LocalTime.of(11, 0),
                        AppointmentStatus.BOOKED,
                        LocalDateTime.of(2026, 11, 28, 12, 0),
                        LocalDateTime.of(2026, 11, 28, 12, 0)
                )
        );

        mockMvc.perform(post("/api/appointments")
                        .header("Authorization", "Bearer test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "doctorId": 12,
                                  "appointmentDate": "2099-01-15",
                                  "startTime": "10:30:00",
                                  "reason": "Consultation"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(42))
                .andExpect(jsonPath("$.data.doctorId").value(12))
                .andExpect(jsonPath("$.data.status").value("BOOKED"))
                .andExpect(jsonPath("$.data.patientId").value(7));
    }

    @Test
    void appointmentBookingRequiresPatientAuthentication() throws Exception {
        mockMvc.perform(post("/api/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "doctorId": 12,
                                  "appointmentDate": "2099-01-15",
                                  "startTime": "10:30:00"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonPatientCannotBookAnAppointment() throws Exception {
        when(jwtTokenService.extractSubject("test-token")).thenReturn(Optional.of("doctor@example.com"));
        when(userDetailsService.loadUserByUsername("doctor@example.com")).thenReturn(
                User.withUsername("doctor@example.com")
                        .password("not-used-by-token-filter")
                        .authorities("ROLE_DOCTOR")
                        .build()
        );

        mockMvc.perform(post("/api/appointments")
                        .header("Authorization", "Bearer test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "doctorId": 12,
                                  "appointmentDate": "2027-01-15",
                                  "startTime": "10:30:00"
                                }
                                """))
                .andExpect(status().isForbidden());
    }
}
