package com.smartcare.controller;

import com.smartcare.dto.request.DoctorScheduleRequest;
import com.smartcare.dto.response.ApiResponse;
import com.smartcare.dto.response.AvailableSlotResponse;
import com.smartcare.dto.response.DoctorScheduleResponse;
import com.smartcare.service.DoctorScheduleService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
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
import java.time.LocalDate;
import java.util.List;

@RestController
public class DoctorScheduleController {

    private final DoctorScheduleService scheduleService;

    public DoctorScheduleController(DoctorScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @PostMapping("/api/doctors/{doctorId}/schedules")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<DoctorScheduleResponse>> createSchedule(
            @PathVariable Long doctorId,
            @Valid @RequestBody DoctorScheduleRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(success(
                "Doctor schedule created.",
                scheduleService.createSchedule(doctorId, request, authentication)
        ));
    }

    @GetMapping("/api/doctors/{doctorId}/schedules")
    public ResponseEntity<ApiResponse<List<DoctorScheduleResponse>>> getSchedules(
            @PathVariable Long doctorId
    ) {
        return ResponseEntity.ok(success("Doctor schedules retrieved.", scheduleService.getDoctorSchedules(doctorId)));
    }

    @GetMapping("/api/doctors/{doctorId}/slots")
    public ResponseEntity<ApiResponse<List<AvailableSlotResponse>>> getAvailableSlots(
            @PathVariable Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(success(
                "Available slots retrieved.",
                scheduleService.getAvailableSlots(doctorId, date)
        ));
    }

    @PutMapping("/api/schedules/{scheduleId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<DoctorScheduleResponse>> updateSchedule(
            @PathVariable Long scheduleId,
            @Valid @RequestBody DoctorScheduleRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(success(
                "Doctor schedule updated.",
                scheduleService.updateSchedule(scheduleId, request, authentication)
        ));
    }

    @DeleteMapping("/api/schedules/{scheduleId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    public ResponseEntity<Void> deactivateSchedule(
            @PathVariable Long scheduleId,
            Authentication authentication
    ) {
        scheduleService.deactivateSchedule(scheduleId, authentication);
        return ResponseEntity.noContent().build();
    }

    private static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data, Instant.now());
    }
}
