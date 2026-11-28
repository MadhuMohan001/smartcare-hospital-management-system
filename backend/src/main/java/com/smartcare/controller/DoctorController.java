package com.smartcare.controller;

import com.smartcare.dto.request.DoctorCreateRequest;
import com.smartcare.dto.request.DoctorProfileUpdateRequest;
import com.smartcare.dto.request.DoctorRequest;
import com.smartcare.dto.response.ApiResponse;
import com.smartcare.dto.response.DoctorResponse;
import com.smartcare.service.DoctorService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/doctors")
public class DoctorController {

    private final DoctorService doctorService;

    public DoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<DoctorResponse>>> getDoctors(
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        return ResponseEntity.ok(success("Doctors retrieved.", doctorService.getDoctors(pageable)));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Page<DoctorResponse>>> searchDoctors(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Long departmentId,
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        return ResponseEntity.ok(success(
                "Doctors retrieved.",
                doctorService.searchDoctors(name, departmentId, pageable)
        ));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<ApiResponse<DoctorResponse>> getCurrentDoctor(Authentication authentication) {
        return ResponseEntity.ok(success("Doctor profile retrieved.", doctorService.getCurrentDoctor(authentication)));
    }

    @GetMapping("/{doctorId}")
    public ResponseEntity<ApiResponse<DoctorResponse>> getDoctor(@PathVariable Long doctorId) {
        return ResponseEntity.ok(success("Doctor retrieved.", doctorService.getDoctor(doctorId)));
    }

    @GetMapping("/department/{departmentId}")
    public ResponseEntity<ApiResponse<Page<DoctorResponse>>> getDoctorsByDepartment(
            @PathVariable Long departmentId,
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        return ResponseEntity.ok(success(
                "Doctors retrieved.",
                doctorService.getDoctorsByDepartment(departmentId, pageable)
        ));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<DoctorResponse>> createDoctor(
            @Valid @RequestBody DoctorCreateRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(success(
                "Doctor created.",
                doctorService.createDoctor(request, authentication)
        ));
    }

    @PutMapping("/{doctorId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<DoctorResponse>> updateDoctor(
            @PathVariable Long doctorId,
            @Valid @RequestBody DoctorRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Doctor updated.",
                doctorService.updateDoctor(doctorId, request, authentication)
        ));
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<ApiResponse<DoctorResponse>> updateCurrentDoctor(
            @Valid @RequestBody DoctorProfileUpdateRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Doctor profile updated.",
                doctorService.updateCurrentDoctor(request, authentication)
        ));
    }

    @DeleteMapping("/{doctorId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deactivateDoctor(
            @PathVariable Long doctorId,
            Authentication authentication
    ) {
        doctorService.deactivateDoctor(doctorId, authentication);
        return ResponseEntity.noContent().build();
    }

    private static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data, Instant.now());
    }
}
