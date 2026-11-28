package com.smartcare.controller;

import com.smartcare.exception.GlobalExceptionHandler;
import com.smartcare.security.JwtAuthenticationFilter;
import com.smartcare.security.JwtTokenService;
import com.smartcare.security.SecurityConfig;
import com.smartcare.service.DepartmentService;
import com.smartcare.service.DoctorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({DepartmentController.class, DoctorController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
class AdminControllerAuthorizationTest {

    @MockitoBean
    private DepartmentService departmentService;

    @MockitoBean
    private DoctorService doctorService;

    @MockitoBean
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void departmentAndDoctorListsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/departments"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/doctors"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(departmentService, doctorService);
    }

    @Test
    void patientCannotCreateDepartmentOrDoctorAccounts() throws Exception {
        when(jwtTokenService.extractSubject("patient-token"))
                .thenReturn(Optional.of("patient@example.com"));
        when(userDetailsService.loadUserByUsername("patient@example.com")).thenReturn(
                User.withUsername("patient@example.com")
                        .password("not-used-by-token-filter")
                        .authorities("ROLE_PATIENT")
                        .build()
        );

        mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer patient-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Cardiology",
                                  "description": "Heart care"
                                }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/doctors")
                        .header("Authorization", "Bearer patient-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "profile": {
                                    "fullName": "Dr. Example",
                                    "email": "doctor@example.com",
                                    "departmentId": 2,
                                    "specialization": "Cardiology",
                                    "experienceYears": 5,
                                    "consultationFee": 125.00,
                                    "averageConsultationMinutes": 30
                                  },
                                  "initialPassword": "temporary-password"
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(departmentService, doctorService);
    }
}
