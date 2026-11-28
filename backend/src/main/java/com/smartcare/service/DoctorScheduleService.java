package com.smartcare.service;

import com.smartcare.dto.request.DoctorScheduleRequest;
import com.smartcare.dto.response.AvailableSlotResponse;
import com.smartcare.dto.response.DoctorScheduleResponse;
import com.smartcare.entity.Appointment;
import com.smartcare.entity.Doctor;
import com.smartcare.entity.DoctorSchedule;
import com.smartcare.entity.User;
import com.smartcare.entity.enums.AppointmentStatus;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.exception.BadRequestException;
import com.smartcare.exception.DuplicateResourceException;
import com.smartcare.exception.ResourceNotFoundException;
import com.smartcare.repository.AppointmentRepository;
import com.smartcare.repository.DoctorRepository;
import com.smartcare.repository.DoctorScheduleRepository;
import com.smartcare.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

@Service
public class DoctorScheduleService {

    private final DoctorScheduleRepository scheduleRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;

    public DoctorScheduleService(
            DoctorScheduleRepository scheduleRepository,
            DoctorRepository doctorRepository,
            AppointmentRepository appointmentRepository,
            UserRepository userRepository
    ) {
        this.scheduleRepository = scheduleRepository;
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public DoctorScheduleResponse createSchedule(
            Long doctorId,
            DoctorScheduleRequest request,
            Authentication authentication
    ) {
        Doctor doctor = lockActiveDoctor(doctorId);
        requireOwnerOrAdmin(doctor, authentication);
        validateTimeRange(request.startTime(), request.endTime(), request.slotDurationMinutes());
        ensureNoScheduleOverlap(
                doctorId,
                request.dayOfWeek(),
                request.startTime(),
                request.endTime(),
                null
        );

        DoctorSchedule schedule = new DoctorSchedule(
                doctor,
                request.dayOfWeek(),
                request.startTime(),
                request.endTime(),
                request.slotDurationMinutes()
        );
        return toResponse(scheduleRepository.save(schedule));
    }

    @Transactional(readOnly = true)
    public List<DoctorScheduleResponse> getDoctorSchedules(Long doctorId) {
        requireActiveDoctor(doctorId);
        return scheduleRepository.findByDoctor_IdAndActiveTrue(doctorId).stream()
                .map(DoctorScheduleService::toResponse)
                .toList();
    }

    @Transactional
    public DoctorScheduleResponse updateSchedule(
            Long scheduleId,
            DoctorScheduleRequest request,
            Authentication authentication
    ) {
        DoctorSchedule existing = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        Long doctorId = existing.getDoctor().getId();
        lockActiveDoctor(doctorId);
        DoctorSchedule schedule = scheduleRepository.findByIdForUpdate(scheduleId)
                .filter(DoctorSchedule::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        requireOwnerOrAdmin(schedule.getDoctor(), authentication);
        validateTimeRange(request.startTime(), request.endTime(), request.slotDurationMinutes());
        ensureNoScheduleOverlap(
                doctorId,
                request.dayOfWeek(),
                request.startTime(),
                request.endTime(),
                scheduleId
        );

        schedule.setDayOfWeek(request.dayOfWeek());
        schedule.setStartTime(request.startTime());
        schedule.setEndTime(request.endTime());
        schedule.setSlotDurationMinutes(request.slotDurationMinutes());
        return toResponse(scheduleRepository.save(schedule));
    }

    @Transactional
    public void deactivateSchedule(Long scheduleId, Authentication authentication) {
        DoctorSchedule existing = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        Long doctorId = existing.getDoctor().getId();
        lockActiveDoctor(doctorId);
        DoctorSchedule schedule = scheduleRepository.findByIdForUpdate(scheduleId)
                .filter(DoctorSchedule::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        requireOwnerOrAdmin(schedule.getDoctor(), authentication);
        schedule.setActive(false);
    }

    @Transactional(readOnly = true)
    public List<AvailableSlotResponse> getAvailableSlots(Long doctorId, LocalDate date) {
        if (date.isBefore(LocalDate.now(ZoneOffset.UTC))) {
            throw new BadRequestException("Available slots cannot be requested for a past date.");
        }
        requireActiveDoctor(doctorId);
        List<DoctorSchedule> schedules =
                scheduleRepository.findByDoctor_IdAndDayOfWeekAndActiveTrue(doctorId, date.getDayOfWeek());
        List<Appointment> appointments = appointmentRepository.findByDoctor_IdAndAppointmentDateAndStatusNot(
                doctorId,
                date,
                AppointmentStatus.CANCELLED
        );

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        List<AvailableSlotResponse> slots = new ArrayList<>();
        for (DoctorSchedule schedule : schedules) {
            LocalTime startTime = schedule.getStartTime();
            int slotDurationMinutes = schedule.getSlotDurationMinutes();
            while (true) {
                LocalTime endTime = startTime.plusMinutes(slotDurationMinutes);
                if (endTime.isAfter(schedule.getEndTime())) {
                    break;
                }
                if (LocalDateTime.of(date, startTime).isAfter(now)
                        && isSlotFree(startTime, endTime, appointments)) {
                    slots.add(new AvailableSlotResponse(startTime, endTime));
                }
                startTime = endTime;
            }
        }
        return slots;
    }

    private Doctor lockActiveDoctor(Long doctorId) {
        Doctor doctor = doctorRepository.findByIdForUpdate(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
        if (!doctor.isAvailable() || !doctor.getUser().isActive() || !doctor.getDepartment().isActive()) {
            throw new ResourceNotFoundException("Doctor not found.");
        }
        return doctor;
    }

    private Doctor requireActiveDoctor(Long doctorId) {
        return doctorRepository.findActiveDoctorById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
    }

    private void requireOwnerOrAdmin(Doctor doctor, Authentication authentication) {
        if (hasRole(authentication, UserRole.ROLE_ADMIN)) {
            return;
        }
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (user.getRole() != UserRole.ROLE_DOCTOR
                || !doctor.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You are not allowed to manage this schedule.");
        }
    }

    private void ensureNoScheduleOverlap(
            Long doctorId,
            DayOfWeek dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            Long excludeId
    ) {
        List<DoctorSchedule> overlaps = excludeId == null
                ? scheduleRepository.findActiveOverlappingSchedulesForUpdate(
                        doctorId,
                        dayOfWeek,
                        startTime,
                        endTime
                )
                : scheduleRepository.findActiveOverlappingSchedulesForUpdateExcluding(
                        doctorId,
                        dayOfWeek,
                        startTime,
                        endTime,
                        excludeId
                );
        if (!overlaps.isEmpty()) {
            throw new DuplicateResourceException("Schedule overlaps an existing active schedule.");
        }
    }

    private static void validateTimeRange(LocalTime startTime, LocalTime endTime, Integer slotDurationMinutes) {
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new BadRequestException("Schedule end time must be after start time.");
        }
        if (hasSubMinutePrecision(startTime) || hasSubMinutePrecision(endTime)) {
            throw new BadRequestException("Schedule times must use whole-minute precision.");
        }
        if (slotDurationMinutes == null || slotDurationMinutes <= 0
                || Duration.between(startTime, endTime).toMinutes() < slotDurationMinutes) {
            throw new BadRequestException("Slot duration must be positive and fit within the schedule.");
        }
    }

    private static boolean hasSubMinutePrecision(LocalTime time) {
        return time.getSecond() != 0 || time.getNano() != 0;
    }

    private static boolean isSlotFree(
            LocalTime startTime,
            LocalTime endTime,
            List<Appointment> appointments
    ) {
        return appointments.stream().noneMatch(appointment ->
                appointment.getStartTime().isBefore(endTime)
                        && appointment.getEndTime().isAfter(startTime)
        );
    }

    private static boolean hasRole(Authentication authentication, UserRole role) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> role.name().equals(authority.getAuthority()));
    }

    private static DoctorScheduleResponse toResponse(DoctorSchedule schedule) {
        return new DoctorScheduleResponse(
                schedule.getId(),
                schedule.getDoctor().getId(),
                schedule.getDayOfWeek(),
                schedule.getStartTime(),
                schedule.getEndTime(),
                schedule.getSlotDurationMinutes(),
                schedule.isActive()
        );
    }
}
