package com.smartcare.controller;

import com.smartcare.dto.request.QueueCheckInRequest;
import com.smartcare.dto.request.QueuePriorityRequest;
import com.smartcare.dto.response.ApiResponse;
import com.smartcare.dto.response.QueueEntryResponse;
import com.smartcare.service.QueueManagementService;
import jakarta.validation.Valid;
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
import java.util.List;

@RestController
@RequestMapping("/api/queue")
public class QueueController {

    private final QueueManagementService queueManagementService;

    public QueueController(QueueManagementService queueManagementService) {
        this.queueManagementService = queueManagementService;
    }

    @PostMapping("/check-in")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<ApiResponse<QueueEntryResponse>> checkIn(
            @Valid @RequestBody QueueCheckInRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(success(
                "Appointment checked in.",
                queueManagementService.checkIn(request, authentication)
        ));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<ApiResponse<List<QueueEntryResponse>>> getMyQueue(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Queue entries retrieved.",
                queueManagementService.getMyQueue(date, authentication)
        ));
    }

    @GetMapping("/{doctorId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<QueueEntryResponse>>> getDoctorQueue(
            @PathVariable Long doctorId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Queue retrieved.",
                queueManagementService.getDoctorQueue(doctorId, date, authentication)
        ));
    }

    @GetMapping("/{doctorId}/position")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<ApiResponse<List<QueueEntryResponse>>> getMyPosition(
            @PathVariable Long doctorId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Queue position retrieved.",
                queueManagementService.getMyPosition(doctorId, date, authentication)
        ));
    }

    @GetMapping("/{doctorId}/next")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<QueueEntryResponse>> getNextPatient(
            @PathVariable Long doctorId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Next waiting patient retrieved.",
                queueManagementService.getNextPatient(doctorId, date, authentication)
        ));
    }

    @PostMapping("/{doctorId}/call-next")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<ApiResponse<QueueEntryResponse>> callNext(
            @PathVariable Long doctorId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Next patient called.",
                queueManagementService.callNext(doctorId, authentication)
        ));
    }

    @PutMapping("/{queueEntryId}/call")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<ApiResponse<QueueEntryResponse>> call(
            @PathVariable Long queueEntryId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Patient called.",
                queueManagementService.call(queueEntryId, authentication)
        ));
    }

    @PutMapping("/{queueEntryId}/start")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<ApiResponse<QueueEntryResponse>> start(
            @PathVariable Long queueEntryId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Consultation started.",
                queueManagementService.start(queueEntryId, authentication)
        ));
    }

    @PutMapping("/{queueEntryId}/complete")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<ApiResponse<QueueEntryResponse>> complete(
            @PathVariable Long queueEntryId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Consultation completed.",
                queueManagementService.complete(queueEntryId, authentication)
        ));
    }

    @PutMapping("/{queueEntryId}/cancel")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public ResponseEntity<ApiResponse<QueueEntryResponse>> cancel(
            @PathVariable Long queueEntryId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Queue entry cancelled.",
                queueManagementService.cancel(queueEntryId, authentication)
        ));
    }

    @PutMapping("/{queueEntryId}/priority")
    @PreAuthorize("hasRole('DOCTOR')")
    public ResponseEntity<ApiResponse<QueueEntryResponse>> updatePriority(
            @PathVariable Long queueEntryId,
            @Valid @RequestBody QueuePriorityRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Queue priority updated.",
                queueManagementService.updatePriority(queueEntryId, request.priority(), authentication)
        ));
    }

    private static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data, Instant.now());
    }
}
