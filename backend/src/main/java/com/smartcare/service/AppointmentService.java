package com.smartcare.service;

import com.smartcare.dto.request.AppointmentRequest;
import com.smartcare.dto.response.AppointmentResponse;
import com.smartcare.entity.Appointment;
import com.smartcare.entity.Department;
import com.smartcare.entity.Doctor;
import com.smartcare.entity.DoctorSchedule;
import com.smartcare.entity.Patient;
import com.smartcare.entity.User;
import com.smartcare.entity.enums.AppointmentStatus;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.exception.BadRequestException;
import com.smartcare.exception.DuplicateResourceException;
import com.smartcare.exception.ResourceNotFoundException;
import com.smartcare.repository.AppointmentRepository;
import com.smartcare.repository.DepartmentRepository;
import com.smartcare.repository.DoctorRepository;
import com.smartcare.repository.DoctorScheduleRepository;
import com.smartcare.repository.PatientRepository;
import com.smartcare.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
import java.util.List;

@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorScheduleRepository scheduleRepository;
    private final UserRepository userRepository;
    private final QueueManagementService queueManagementService;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            DoctorScheduleRepository scheduleRepository,
            UserRepository userRepository,
            QueueManagementService queueManagementService
    ) {
        this.appointmentRepository = appointmentRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.scheduleRepository = scheduleRepository;
        this.userRepository = userRepository;
        this.queueManagementService = queueManagementService;
    }

    @Transactional
    public AppointmentResponse bookAppointment(
            AppointmentRequest request,
            Authentication authentication
    ) {
        validateFutureDateTime(request.appointmentDate(), request.startTime());
        User user = currentUser(authentication);
        requireRole(user, UserRole.ROLE_PATIENT);
        Patient patient = patientRepository.findByUser_Id(user.getId())
                .orElseGet(() -> patientRepository.save(new Patient(user)));

        Doctor doctor = doctorRepository.findByIdForUpdate(request.doctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
        Department department = doctor.getDepartment();
        if (!doctor.isAvailable() || !doctor.getUser().isActive() || !department.isActive()) {
            throw new ResourceNotFoundException("Doctor not found.");
        }

        patient = patientRepository.findByIdForUpdate(patient.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found."));

        DayOfWeek dayOfWeek = request.appointmentDate().getDayOfWeek();
        List<DoctorSchedule> schedules =
                scheduleRepository.findActiveSchedulesForUpdate(doctor.getId(), dayOfWeek);
        DoctorSchedule schedule = findRequestedSlot(schedules, request.startTime());
        if (schedule == null) {
            throw new BadRequestException("The requested time is not an available doctor slot.");
        }

        LocalTime endTime = request.startTime().plusMinutes(schedule.getSlotDurationMinutes());
        if (!appointmentRepository.findConflictingAppointmentsForUpdate(
                doctor.getId(),
                request.appointmentDate(),
                AppointmentStatus.CANCELLED,
                request.startTime(),
                endTime
        ).isEmpty()) {
            throw new DuplicateResourceException("The doctor already has an appointment at that time.");
        }
        if (!appointmentRepository.findPatientConflictsForUpdate(
                patient.getId(),
                request.appointmentDate(),
                AppointmentStatus.CANCELLED,
                request.startTime(),
                endTime
        ).isEmpty()) {
            throw new DuplicateResourceException("You already have an appointment at that time.");
        }

        Appointment appointment = new Appointment(
                patient,
                doctor,
                request.appointmentDate(),
                request.startTime(),
                endTime,
                AppointmentStatus.BOOKED,
                normalizeText(request.reason())
        );
        return toResponse(appointmentRepository.save(appointment));
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> getMyAppointments(Authentication authentication, Pageable pageable) {
        return getMyAppointments(authentication, null, null, pageable);
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> getMyAppointments(
            Authentication authentication,
            LocalDate date,
            AppointmentStatus status,
            Pageable pageable
    ) {
        User user = currentUser(authentication);
        requireRole(user, UserRole.ROLE_PATIENT);
        Patient patient = patientRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found."));
        return appointmentRepository.searchAppointments(patient.getId(), null, date, status, pageable)
                .map(AppointmentService::toResponse);
    }

    @Transactional(readOnly = true)
    public AppointmentResponse getAppointment(Long appointmentId, Authentication authentication) {
        User user = currentUser(authentication);
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        if (!isAdmin(user)
                && !isPatientOwner(user, appointment)
                && !isAssignedDoctor(user, appointment)) {
            throw new AccessDeniedException("You are not allowed to view this appointment.");
        }
        return toResponse(appointment);
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> getDoctorAppointments(
            Long doctorId,
            LocalDate date,
            AppointmentStatus status,
            Pageable pageable,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        if (!isAdmin(user)) {
            Doctor doctor = doctorRepository.findByUser_Id(user.getId())
                    .orElseThrow(() -> new AccessDeniedException("Doctor access is required."));
            if (user.getRole() != UserRole.ROLE_DOCTOR || !doctor.getId().equals(doctorId)) {
                throw new AccessDeniedException("You are not allowed to view these appointments.");
            }
        }
        return appointmentRepository.searchAppointments(null, doctorId, date, status, pageable)
                .map(AppointmentService::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> getAllAppointments(
            LocalDate date,
            AppointmentStatus status,
            Pageable pageable,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        requireRole(user, UserRole.ROLE_ADMIN);
        return appointmentRepository.searchAppointments(null, null, date, status, pageable)
                .map(AppointmentService::toResponse);
    }

    @Transactional
    public AppointmentResponse cancelOwnAppointment(Long appointmentId, Authentication authentication) {
        User user = currentUser(authentication);
        requireRole(user, UserRole.ROLE_PATIENT);
        Appointment appointment = appointmentRepository.findByIdForUpdate(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        if (!isPatientOwner(user, appointment)) {
            throw new AccessDeniedException("You are not allowed to cancel this appointment.");
        }
        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new BadRequestException("Only booked appointments can be cancelled.");
        }
        validateFutureDateTime(appointment.getAppointmentDate(), appointment.getStartTime());
        appointment.setStatus(AppointmentStatus.CANCELLED);
        return toResponse(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentResponse updateStatus(
            Long appointmentId,
            AppointmentStatus requestedStatus,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        if (user.getRole() != UserRole.ROLE_ADMIN && user.getRole() != UserRole.ROLE_DOCTOR) {
            throw new AccessDeniedException("Doctor or administrator access is required.");
        }
        Appointment snapshot = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        if (user.getRole() == UserRole.ROLE_DOCTOR && !isAssignedDoctor(user, snapshot)) {
            throw new AccessDeniedException("You are not allowed to update this appointment.");
        }
        if (isQueueManagedTransition(snapshot.getStatus(), requestedStatus)) {
            queueManagementService.transitionAppointmentStatus(
                    appointmentId,
                    requestedStatus,
                    authentication
            );
            Appointment updated = appointmentRepository.findById(appointmentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
            return toResponse(updated);
        }
        if (requestedStatus == AppointmentStatus.CHECKED_IN) {
            throw new BadRequestException("Use the queue check-in endpoint to check in an appointment.");
        }

        Appointment appointment = appointmentRepository.findByIdForUpdate(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        if (user.getRole() == UserRole.ROLE_DOCTOR && !isAssignedDoctor(user, appointment)) {
            throw new AccessDeniedException("You are not allowed to update this appointment.");
        }
        if (!isValidTransition(appointment.getStatus(), requestedStatus)) {
            throw new BadRequestException("The requested appointment status transition is not allowed.");
        }
        if (requestedStatus == AppointmentStatus.NO_SHOW
                && LocalDateTime.of(appointment.getAppointmentDate(), appointment.getStartTime())
                .isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
            throw new BadRequestException("An appointment cannot be marked no-show before its start time.");
        }
        appointment.setStatus(requestedStatus);
        return toResponse(appointmentRepository.save(appointment));
    }

    private User currentUser(Authentication authentication) {
        return userRepository.findByEmail(authentication.getName())
                .filter(User::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    private static void requireRole(User user, UserRole role) {
        if (user.getRole() != role) {
            throw new AccessDeniedException("You are not allowed to perform this action.");
        }
    }

    private static boolean isAdmin(User user) {
        return user.getRole() == UserRole.ROLE_ADMIN;
    }

    private static boolean isPatientOwner(User user, Appointment appointment) {
        return user.getRole() == UserRole.ROLE_PATIENT
                && appointment.getPatient().getUser().getId().equals(user.getId());
    }

    private static boolean isAssignedDoctor(User user, Appointment appointment) {
        return user.getRole() == UserRole.ROLE_DOCTOR
                && appointment.getDoctor().getUser().getId().equals(user.getId());
    }

    private static void validateFutureDateTime(LocalDate date, LocalTime time) {
        if (date == null || time == null) {
            throw new BadRequestException("Appointment date and time are required.");
        }
        if (time.getSecond() != 0 || time.getNano() != 0) {
            throw new BadRequestException("Appointment time must use whole-minute precision.");
        }
        if (!LocalDateTime.of(date, time).isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
            throw new BadRequestException("Appointments must be scheduled for a future date and time.");
        }
    }

    private static DoctorSchedule findRequestedSlot(List<DoctorSchedule> schedules, LocalTime startTime) {
        for (DoctorSchedule schedule : schedules) {
            int durationMinutes = schedule.getSlotDurationMinutes();
            if (durationMinutes <= 0) {
                continue;
            }
            if (startTime.isBefore(schedule.getStartTime())) {
                continue;
            }
            long offsetMinutes = Duration.between(schedule.getStartTime(), startTime).toMinutes();
            LocalTime endTime = startTime.plusMinutes(durationMinutes);
            if (offsetMinutes % durationMinutes == 0 && !endTime.isAfter(schedule.getEndTime())) {
                return schedule;
            }
        }
        return null;
    }

    private static boolean isValidTransition(AppointmentStatus current, AppointmentStatus requested) {
        if (current == null || requested == null || current == requested) {
            return false;
        }
        return switch (current) {
            case BOOKED -> requested == AppointmentStatus.CANCELLED
                    || requested == AppointmentStatus.NO_SHOW;
            case CHECKED_IN, IN_PROGRESS, COMPLETED, CANCELLED, NO_SHOW -> false;
        };
    }

    private static boolean isQueueManagedTransition(
            AppointmentStatus current,
            AppointmentStatus requested
    ) {
        return (current == AppointmentStatus.CHECKED_IN
                && (requested == AppointmentStatus.IN_PROGRESS || requested == AppointmentStatus.CANCELLED))
                || (current == AppointmentStatus.IN_PROGRESS && requested == AppointmentStatus.COMPLETED);
    }

    private static String normalizeText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static AppointmentResponse toResponse(Appointment appointment) {
        return new AppointmentResponse(
                appointment.getId(),
                appointment.getPatient().getId(),
                appointment.getDoctor().getId(),
                appointment.getAppointmentDate(),
                appointment.getStartTime(),
                appointment.getEndTime(),
                appointment.getStatus(),
                appointment.getCreatedAt(),
                appointment.getUpdatedAt()
        );
    }
}
