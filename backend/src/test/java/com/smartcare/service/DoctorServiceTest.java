package com.smartcare.service;

import com.smartcare.dto.request.DoctorCreateRequest;
import com.smartcare.dto.request.DoctorRequest;
import com.smartcare.dto.response.DoctorResponse;
import com.smartcare.entity.Department;
import com.smartcare.entity.Doctor;
import com.smartcare.entity.User;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.exception.DuplicateResourceException;
import com.smartcare.repository.DepartmentRepository;
import com.smartcare.repository.DoctorRepository;
import com.smartcare.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DoctorServiceTest {

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private DoctorService doctorService;

    @Test
    void provisionsDoctorAccountWithHashedPasswordAndDoctorRole() {
        Department department = new Department("Cardiology", null);
        when(userRepository.existsByEmailIgnoreCase("doctor@example.com")).thenReturn(false);
        when(departmentRepository.findById(5L)).thenReturn(Optional.of(department));
        when(passwordEncoder.encode("initial-password")).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(doctorRepository.save(any(Doctor.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DoctorResponse response = doctorService.createDoctor(
                new DoctorCreateRequest(doctorRequest(), "initial-password"),
                authentication("ROLE_ADMIN")
        );

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User user = userCaptor.getValue();
        assertEquals(UserRole.ROLE_DOCTOR, user.getRole());
        assertEquals("bcrypt-hash", user.getPassword());
        assertFalse(response.toString().contains("bcrypt-hash"));
        assertEquals("Dr. Example", response.fullName());
        verify(passwordEncoder).encode("initial-password");
    }

    @Test
    void rejectsDuplicateDoctorEmail() {
        when(userRepository.existsByEmailIgnoreCase("doctor@example.com")).thenReturn(true);

        assertThrows(
                DuplicateResourceException.class,
                () -> doctorService.createDoctor(
                        new DoctorCreateRequest(doctorRequest(), "initial-password"),
                        authentication("ROLE_ADMIN")
                )
        );
    }

    @Test
    void doctorCreationIsAdminOnly() {
        assertThrows(
                AccessDeniedException.class,
                () -> doctorService.createDoctor(
                        new DoctorCreateRequest(doctorRequest(), "initial-password"),
                        authentication("ROLE_PATIENT")
                )
        );
    }

    private static DoctorRequest doctorRequest() {
        return new DoctorRequest(
                "Dr. Example",
                "doctor@example.com",
                "+1-555-0101",
                5L,
                "Cardiology",
                "MD",
                10,
                new BigDecimal("125.00"),
                30
        );
    }

    private static Authentication authentication(String role) {
        Authentication authentication = mock(Authentication.class);
        doReturn(Collections.singletonList(new SimpleGrantedAuthority(role)))
                .when(authentication).getAuthorities();
        return authentication;
    }
}
