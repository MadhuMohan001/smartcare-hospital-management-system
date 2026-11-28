package com.smartcare.service;

import com.smartcare.dto.request.DepartmentRequest;
import com.smartcare.dto.response.DepartmentResponse;
import com.smartcare.entity.Department;
import com.smartcare.exception.DuplicateResourceException;
import com.smartcare.exception.ResourceNotFoundException;
import com.smartcare.repository.DepartmentRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    public DepartmentService(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> getActiveDepartments() {
        return departmentRepository.findByActiveTrue().stream()
                .map(DepartmentService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DepartmentResponse getActiveDepartment(Long id) {
        Department department = departmentRepository.findById(id)
                .filter(Department::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found."));
        return toResponse(department);
    }

    @Transactional
    public DepartmentResponse createDepartment(
            DepartmentRequest request,
            Authentication authentication
    ) {
        requireAdmin(authentication);
        String normalizedName = normalizeName(request.name());
        if (departmentRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new DuplicateResourceException("A department with this name already exists.");
        }

        return toResponse(departmentRepository.save(
                new Department(normalizedName, normalizeDescription(request.description()))
        ));
    }

    @Transactional
    public DepartmentResponse updateDepartment(
            Long id,
            DepartmentRequest request,
            Authentication authentication
    ) {
        requireAdmin(authentication);
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found."));
        String normalizedName = normalizeName(request.name());
        if (departmentRepository.existsByNameIgnoreCaseAndIdNot(normalizedName, id)) {
            throw new DuplicateResourceException("A department with this name already exists.");
        }

        department.setName(normalizedName);
        department.setDescription(normalizeDescription(request.description()));
        return toResponse(departmentRepository.save(department));
    }

    @Transactional
    public void deactivateDepartment(Long id, Authentication authentication) {
        requireAdmin(authentication);
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found."));
        department.setActive(false);
    }

    private static void requireAdmin(Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        if (!isAdmin) {
            throw new AccessDeniedException("Administrator access is required.");
        }
    }

    private static String normalizeName(String name) {
        return name.trim();
    }

    private static String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }

    private static DepartmentResponse toResponse(Department department) {
        return new DepartmentResponse(
                department.getId(),
                department.getName(),
                department.getDescription(),
                department.isActive()
        );
    }
}
