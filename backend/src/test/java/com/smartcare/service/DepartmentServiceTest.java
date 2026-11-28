package com.smartcare.service;

import com.smartcare.dto.request.DepartmentRequest;
import com.smartcare.dto.response.DepartmentResponse;
import com.smartcare.entity.Department;
import com.smartcare.exception.DuplicateResourceException;
import com.smartcare.repository.DepartmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DepartmentServiceTest {

    @Mock
    private DepartmentRepository departmentRepository;

    @InjectMocks
    private DepartmentService departmentService;

    @Test
    void createsNormalizedDepartmentForAdmin() {
        when(departmentRepository.existsByNameIgnoreCase("Cardiology")).thenReturn(false);
        when(departmentRepository.save(any(Department.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DepartmentResponse response = departmentService.createDepartment(
                new DepartmentRequest(" Cardiology ", " Heart care "),
                authentication("ROLE_ADMIN")
        );

        assertEquals("Cardiology", response.name());
        assertEquals("Heart care", response.description());
    }

    @Test
    void rejectsDuplicateDepartmentNames() {
        when(departmentRepository.existsByNameIgnoreCase("Cardiology")).thenReturn(true);

        assertThrows(
                DuplicateResourceException.class,
                () -> departmentService.createDepartment(
                        new DepartmentRequest("Cardiology", null),
                        authentication("ROLE_ADMIN")
                )
        );
    }

    @Test
    void departmentWritesRequireAdministrator() {
        assertThrows(
                AccessDeniedException.class,
                () -> departmentService.createDepartment(
                        new DepartmentRequest("Cardiology", null),
                        authentication("ROLE_PATIENT")
                )
        );
    }

    @Test
    void deactivatesInsteadOfPhysicallyDeletingDepartment() {
        Department department = new Department("Cardiology", null);
        when(departmentRepository.findById(10L)).thenReturn(Optional.of(department));

        departmentService.deactivateDepartment(10L, authentication("ROLE_ADMIN"));

        assertEquals(false, department.isActive());
        verify(departmentRepository).findById(10L);
    }

    private static Authentication authentication(String role) {
        Authentication authentication = mock(Authentication.class);
        doReturn(Collections.singletonList(new SimpleGrantedAuthority(role)))
                .when(authentication).getAuthorities();
        return authentication;
    }
}
