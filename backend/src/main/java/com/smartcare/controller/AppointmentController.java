package com.smartcare.controller;

import com.smartcare.dto.request.AppointmentRequest;
import com.smartcare.dto.request.AppointmentStatusRequest;
import com.smartcare.dto.response.ApiResponse;
import com.smartcare.dto.response.AppointmentResponse;
import com.smartcare.entity.enums.AppointmentStatus;
import com.smartcare.service.AppointmentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<ApiResponse<AppointmentResponse>> bookAppointment(
            @Valid @RequestBody AppointmentRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(success(
                "Appointment booked.",
                appointmentService.bookAppointment(request, authentication)
        ));
    }

    @GetMapping("/my")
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

    @GetMapping("/doctor/{doctorId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<Page<AppointmentResponse>>> getDoctorAppointments(
            @PathVariable Long doctorId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) AppointmentStatus status,
            @PageableDefault(size = 20, sort = "appointmentDate") Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Appointments retrieved.",
                appointmentService.getDoctorAppointments(doctorId, date, status, pageable, authentication)
        ));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<AppointmentResponse>>> getAllAppointments(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) AppointmentStatus status,
            @PageableDefault(size = 20, sort = "appointmentDate") Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Appointments retrieved.",
                appointmentService.getAllAppointments(date, status, pageable, authentication)
        ));
    }

    @GetMapping("/{appointmentId}")
    public ResponseEntity<ApiResponse<AppointmentResponse>> getAppointment(
            @PathVariable Long appointmentId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Appointment retrieved.",
                appointmentService.getAppointment(appointmentId, authentication)
        ));
    }

    @PutMapping("/{appointmentId}/cancel")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<ApiResponse<AppointmentResponse>> cancelAppointment(
            @PathVariable Long appointmentId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Appointment cancelled.",
                appointmentService.cancelOwnAppointment(appointmentId, authentication)
        ));
    }

    @PutMapping("/{appointmentId}/status")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<AppointmentResponse>> updateStatus(
            @PathVariable Long appointmentId,
            @Valid @RequestBody AppointmentStatusRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Appointment status updated.",
                appointmentService.updateStatus(appointmentId, request.status(), authentication)
        ));
    }

    private static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data, Instant.now());
    }
}
