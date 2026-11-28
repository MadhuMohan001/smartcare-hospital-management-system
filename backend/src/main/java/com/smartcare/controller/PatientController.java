package com.smartcare.controller;

import com.smartcare.dto.request.PatientProfileRequest;
import com.smartcare.dto.response.ApiResponse;
import com.smartcare.dto.response.AppointmentResponse;
import com.smartcare.dto.response.PatientResponse;
import com.smartcare.entity.enums.AppointmentStatus;
import com.smartcare.service.AppointmentService;
import com.smartcare.service.PatientService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private final PatientService patientService;
    private final AppointmentService appointmentService;

    public PatientController(PatientService patientService, AppointmentService appointmentService) {
        this.patientService = patientService;
        this.appointmentService = appointmentService;
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<ApiResponse<PatientResponse>> getCurrentProfile(Authentication authentication) {
        return ResponseEntity.ok(success("Patient profile retrieved.", patientService.getCurrentProfile(authentication)));
    }

    @GetMapping("/me/appointments")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<ApiResponse<Page<AppointmentResponse>>> getMyAppointments(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) AppointmentStatus status,
            @PageableDefault(size = 20, sort = "appointmentDate") Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Appointments retrieved.",
                appointmentService.getMyAppointments(authentication, date, status, pageable)
        ));
    }

    @GetMapping("/{patientId}")
    public ResponseEntity<ApiResponse<Object>> getProfileById(
            @PathVariable Long patientId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Patient profile retrieved.",
                patientService.getProfileById(patientId, authentication)
        ));
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<ApiResponse<PatientResponse>> updateCurrentProfile(
            @Valid @RequestBody PatientProfileRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Patient profile updated.",
                patientService.updateCurrentProfile(authentication, request)
        ));
    }

    @PutMapping("/{patientId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PatientResponse>> updateProfile(
            @PathVariable Long patientId,
            @Valid @RequestBody PatientProfileRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Patient profile updated.",
                patientService.updateProfileById(patientId, request, authentication)
        ));
    }

    @DeleteMapping("/{patientId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deactivatePatient(
            @PathVariable Long patientId,
            Authentication authentication
    ) {
        patientService.deactivatePatient(patientId, authentication);
        return ResponseEntity.noContent().build();
    }

    private static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data, Instant.now());
    }
}
