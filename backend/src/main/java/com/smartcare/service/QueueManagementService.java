package com.smartcare.service;

import com.smartcare.dto.request.QueueCheckInRequest;
import com.smartcare.dto.response.QueueEntryResponse;
import com.smartcare.entity.Appointment;
import com.smartcare.entity.Department;
import com.smartcare.entity.Doctor;
import com.smartcare.entity.Patient;
import com.smartcare.entity.QueueEntry;
import com.smartcare.entity.QueuePriorityAudit;
import com.smartcare.entity.User;
import com.smartcare.entity.enums.AppointmentStatus;
import com.smartcare.entity.enums.QueueEntryStatus;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.event.QueueUpdateEvent;
import com.smartcare.exception.BadRequestException;
import com.smartcare.exception.DuplicateResourceException;
import com.smartcare.exception.ResourceNotFoundException;
import com.smartcare.repository.AppointmentRepository;
import com.smartcare.repository.DoctorRepository;
import com.smartcare.repository.PatientRepository;
import com.smartcare.repository.QueueEntryRepository;
import com.smartcare.repository.QueuePriorityAuditRepository;
import com.smartcare.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class QueueManagementService {

    private static final List<QueueEntryStatus> ACTIVE_STATUSES = List.of(
            QueueEntryStatus.WAITING,
            QueueEntryStatus.CALLED,
            QueueEntryStatus.IN_PROGRESS
    );

    private final QueueEntryRepository queueEntryRepository;
    private final QueuePriorityAuditRepository priorityAuditRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    public QueueManagementService(
            QueueEntryRepository queueEntryRepository,
            QueuePriorityAuditRepository priorityAuditRepository,
            AppointmentRepository appointmentRepository,
            DoctorRepository doctorRepository,
            PatientRepository patientRepository,
            UserRepository userRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.queueEntryRepository = queueEntryRepository;
        this.priorityAuditRepository = priorityAuditRepository;
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public QueueEntryResponse checkIn(QueueCheckInRequest request, Authentication authentication) {
        User user = currentUser(authentication);
        requireRole(user, UserRole.ROLE_PATIENT);
        Patient patient = patientRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found."));
        Appointment appointmentSnapshot = appointmentRepository.findById(request.appointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));

        Doctor doctor = lockDoctor(appointmentSnapshot.getDoctor().getId());
        Appointment appointment = appointmentRepository.findByIdForUpdate(request.appointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        if (!appointment.getPatient().getId().equals(patient.getId())) {
            throw new AccessDeniedException("You are not allowed to check in for this appointment.");
        }
        if (queueEntryRepository.findByAppointmentIdForUpdate(appointment.getId()).isPresent()) {
            throw new DuplicateResourceException("This appointment is already checked in.");
        }
        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new BadRequestException("Only booked appointments can be checked in.");
        }
        if (!LocalDate.now(ZoneOffset.UTC).equals(appointment.getAppointmentDate())) {
            throw new BadRequestException("Check-in is available only on the appointment date (UTC).");
        }

        Department department = doctor.getDepartment();
        if (!doctor.isAvailable() || !doctor.getUser().isActive() || !department.isActive()) {
            throw new ResourceNotFoundException("Doctor not found.");
        }

        int nextQueueNumber = queueEntryRepository.findMaximumQueueNumber(
                doctor.getId(),
                appointment.getAppointmentDate()
        ) + 1;
        LocalDateTime checkedInAt = LocalDateTime.now(ZoneOffset.UTC);
        QueueEntry entry = queueEntryRepository.save(new QueueEntry(
                appointment,
                patient,
                doctor,
                appointment.getAppointmentDate(),
                nextQueueNumber,
                checkedInAt
        ));
        appointment.setStatus(AppointmentStatus.CHECKED_IN);
        appointmentRepository.save(appointment);

        List<QueueEntry> activeQueue = queueEntryRepository.findActiveQueueForUpdate(
                doctor.getId(),
                entry.getQueueDate(),
                ACTIVE_STATUSES
        );
        publishQueueUpdates(doctor.getId(), entry.getQueueDate(), entry, activeQueue);
        return responseFor(entry, activeQueue);
    }

    @Transactional(readOnly = true)
    public List<QueueEntryResponse> getDoctorQueue(
            Long doctorId,
            LocalDate requestedDate,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        requireCanViewDoctorQueue(user, doctorId);
        LocalDate queueDate = requestedDate == null ? utcToday() : requestedDate;
        List<QueueEntry> activeQueue = queueEntryRepository
                .findByDoctor_IdAndQueueDateAndStatusInOrderByPriorityDescCheckedInAtAscQueueNumberAsc(
                        doctorId,
                        queueDate,
                        ACTIVE_STATUSES
                );
        return responsesFor(activeQueue);
    }

    @Transactional(readOnly = true)
    public List<QueueEntryResponse> getMyQueue(LocalDate requestedDate, Authentication authentication) {
        User user = currentUser(authentication);
        requireRole(user, UserRole.ROLE_PATIENT);
        Patient patient = patientRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found."));
        LocalDate queueDate = requestedDate == null ? utcToday() : requestedDate;
        List<QueueEntry> entries = queueEntryRepository
                .findByPatient_IdAndQueueDateOrderByQueueNumberAsc(patient.getId(), queueDate);
        Map<Long, Map<Long, Integer>> positionsByDoctor = new HashMap<>();
        for (QueueEntry entry : entries) {
            if (isActive(entry.getStatus())) {
                positionsByDoctor.computeIfAbsent(
                        entry.getDoctor().getId(),
                        doctorId -> positionsFor(queueEntryRepository
                                .findByDoctor_IdAndQueueDateAndStatusInOrderByPriorityDescCheckedInAtAscQueueNumberAsc(
                                        doctorId,
                                        queueDate,
                                        ACTIVE_STATUSES
                                ))
                );
            }
        }
        return entries.stream()
                .map(entry -> toResponse(
                        entry,
                        positionsByDoctor.getOrDefault(entry.getDoctor().getId(), Map.of())
                                .get(entry.getId())
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<QueueEntryResponse> getMyPosition(
            Long doctorId,
            LocalDate requestedDate,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        requireRole(user, UserRole.ROLE_PATIENT);
        Patient patient = patientRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found."));
        LocalDate queueDate = requestedDate == null ? utcToday() : requestedDate;
        List<QueueEntry> activeQueue = queueEntryRepository
                .findByDoctor_IdAndQueueDateAndStatusInOrderByPriorityDescCheckedInAtAscQueueNumberAsc(
                        doctorId,
                        queueDate,
                        ACTIVE_STATUSES
                );
        List<QueueEntryResponse> ownEntries = responsesFor(activeQueue).stream()
                .filter(entry -> activeQueue.stream()
                        .anyMatch(queueEntry -> queueEntry.getId().equals(entry.id())
                                && queueEntry.getPatient().getId().equals(patient.getId())))
                .toList();
        if (ownEntries.isEmpty()) {
            throw new ResourceNotFoundException("No active queue entry was found for this patient.");
        }
        return ownEntries;
    }

    @Transactional(readOnly = true)
    public QueueEntryResponse getNextPatient(
            Long doctorId,
            LocalDate requestedDate,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        requireCanViewDoctorQueue(user, doctorId);
        LocalDate queueDate = requestedDate == null ? utcToday() : requestedDate;
        List<QueueEntry> activeQueue = queueEntryRepository
                .findByDoctor_IdAndQueueDateAndStatusInOrderByPriorityDescCheckedInAtAscQueueNumberAsc(
                        doctorId,
                        queueDate,
                        ACTIVE_STATUSES
                );
        QueueEntry next = activeQueue.stream()
                .filter(entry -> entry.getStatus() == QueueEntryStatus.WAITING)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("There is no waiting patient in this queue."));
        return responseFor(next, activeQueue);
    }

    @Transactional
    public QueueEntryResponse callNext(Long doctorId, Authentication authentication) {
        User user = currentUser(authentication);
        Doctor doctor = lockDoctor(doctorId);
        requireDoctorOwner(user, doctor);
        LocalDate queueDate = utcToday();
        List<QueueEntry> activeQueue = queueEntryRepository
                .findByDoctor_IdAndQueueDateAndStatusInOrderByPriorityDescCheckedInAtAscQueueNumberAsc(
                        doctorId,
                        queueDate,
                        ACTIVE_STATUSES
                );
        QueueEntry candidate = activeQueue.stream()
                .filter(entry -> entry.getStatus() == QueueEntryStatus.WAITING)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("There is no waiting patient in this queue."));

        Appointment appointment = lockAppointment(candidate);
        requireAppointmentStatus(appointment, AppointmentStatus.CHECKED_IN);
        QueueEntry entry = queueEntryRepository.findByIdForUpdate(candidate.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Queue entry not found."));
        requireStatus(entry, QueueEntryStatus.WAITING);
        entry.setStatus(QueueEntryStatus.CALLED);
        entry.setCalledAt(nowUtc());
        queueEntryRepository.save(entry);
        List<QueueEntry> updatedQueue = activeQueueForUpdate(doctorId, queueDate);
        publishQueueUpdates(doctorId, queueDate, entry, updatedQueue);
        return responseFor(entry, updatedQueue);
    }

    @Transactional
    public QueueEntryResponse call(Long queueEntryId, Authentication authentication) {
        User user = currentUser(authentication);
        LockedQueue locked = lockQueue(queueEntryId);
        requireDoctorOwner(user, locked.doctor());
        requireAppointmentStatus(locked.appointment(), AppointmentStatus.CHECKED_IN);
        requireStatus(locked.entry(), QueueEntryStatus.WAITING);
        locked.entry().setStatus(QueueEntryStatus.CALLED);
        locked.entry().setCalledAt(nowUtc());
        queueEntryRepository.save(locked.entry());
        List<QueueEntry> activeQueue = activeQueueForUpdate(locked.doctor().getId(), locked.entry().getQueueDate());
        publishQueueUpdates(locked.doctor().getId(), locked.entry().getQueueDate(), locked.entry(), activeQueue);
        return responseFor(locked.entry(), activeQueue);
    }

    @Transactional
    public QueueEntryResponse start(Long queueEntryId, Authentication authentication) {
        User user = currentUser(authentication);
        LockedQueue locked = lockQueue(queueEntryId);
        requireDoctorOwner(user, locked.doctor());
        requireStatus(locked.entry(), QueueEntryStatus.CALLED);
        requireAppointmentStatus(locked.appointment(), AppointmentStatus.CHECKED_IN);
        locked.entry().setStatus(QueueEntryStatus.IN_PROGRESS);
        locked.entry().setStartedAt(nowUtc());
        locked.appointment().setStatus(AppointmentStatus.IN_PROGRESS);
        queueEntryRepository.save(locked.entry());
        appointmentRepository.save(locked.appointment());
        List<QueueEntry> activeQueue = activeQueueForUpdate(locked.doctor().getId(), locked.entry().getQueueDate());
        publishQueueUpdates(locked.doctor().getId(), locked.entry().getQueueDate(), locked.entry(), activeQueue);
        return responseFor(locked.entry(), activeQueue);
    }

    @Transactional
    public QueueEntryResponse complete(Long queueEntryId, Authentication authentication) {
        User user = currentUser(authentication);
        LockedQueue locked = lockQueue(queueEntryId);
        requireDoctorOwner(user, locked.doctor());
        requireStatus(locked.entry(), QueueEntryStatus.IN_PROGRESS);
        requireAppointmentStatus(locked.appointment(), AppointmentStatus.IN_PROGRESS);
        LocalDateTime completedAt = nowUtc();
        locked.entry().setStatus(QueueEntryStatus.COMPLETED);
        locked.entry().setCompletedAt(completedAt);
        locked.appointment().setStatus(AppointmentStatus.COMPLETED);
        queueEntryRepository.save(locked.entry());
        appointmentRepository.save(locked.appointment());
        List<QueueEntry> activeQueue = activeQueueForUpdate(locked.doctor().getId(), locked.entry().getQueueDate());
        publishQueueUpdates(locked.doctor().getId(), locked.entry().getQueueDate(), locked.entry(), activeQueue);
        return toResponse(locked.entry(), null);
    }

    @Transactional
    public QueueEntryResponse cancel(Long queueEntryId, Authentication authentication) {
        User user = currentUser(authentication);
        LockedQueue locked = lockQueue(queueEntryId);
        boolean patientOwnsEntry = user.getRole() == UserRole.ROLE_PATIENT
                && locked.entry().getPatient().getUser().getId().equals(user.getId());
        boolean assignedDoctor = user.getRole() == UserRole.ROLE_DOCTOR
                && ownsDoctorProfile(user, locked.doctor());
        if (!patientOwnsEntry && !assignedDoctor) {
            throw new AccessDeniedException("You are not allowed to cancel this queue entry.");
        }
        if (patientOwnsEntry) {
            requireStatus(locked.entry(), QueueEntryStatus.WAITING);
        } else if (locked.entry().getStatus() != QueueEntryStatus.WAITING
                && locked.entry().getStatus() != QueueEntryStatus.CALLED) {
            throw new BadRequestException("Only waiting or called queue entries can be cancelled.");
        }
        requireAppointmentStatus(locked.appointment(), AppointmentStatus.CHECKED_IN);
        locked.entry().setStatus(QueueEntryStatus.CANCELLED);
        locked.appointment().setStatus(AppointmentStatus.CANCELLED);
        queueEntryRepository.save(locked.entry());
        appointmentRepository.save(locked.appointment());
        List<QueueEntry> activeQueue = activeQueueForUpdate(locked.doctor().getId(), locked.entry().getQueueDate());
        publishQueueUpdates(locked.doctor().getId(), locked.entry().getQueueDate(), locked.entry(), activeQueue);
        return toResponse(locked.entry(), null);
    }

    @Transactional
    public QueueEntryResponse updatePriority(
            Long queueEntryId,
            Integer priority,
            Authentication authentication
    ) {
        if (priority == null || (priority != 0 && priority != 1)) {
            throw new BadRequestException("Priority must be 0 (normal) or 1 (emergency).");
        }
        User user = currentUser(authentication);
        LockedQueue locked = lockQueue(queueEntryId);
        requireDoctorOwner(user, locked.doctor());
        requireStatus(locked.entry(), QueueEntryStatus.WAITING);
        requireAppointmentStatus(locked.appointment(), AppointmentStatus.CHECKED_IN);
        int previousPriority = locked.entry().getPriority();
        if (previousPriority != priority) {
            priorityAuditRepository.save(new QueuePriorityAudit(
                    locked.entry(),
                    previousPriority,
                    priority,
                    user
            ));
            locked.entry().setPriority(priority);
            queueEntryRepository.save(locked.entry());
        }
        List<QueueEntry> activeQueue = activeQueueForUpdate(locked.doctor().getId(), locked.entry().getQueueDate());
        publishQueueUpdates(locked.doctor().getId(), locked.entry().getQueueDate(), locked.entry(), activeQueue);
        return responseFor(locked.entry(), activeQueue);
    }

    @Transactional
    public void transitionAppointmentStatus(
            Long appointmentId,
            AppointmentStatus requestedStatus,
            Authentication authentication
    ) {
        QueueEntry entry = queueEntryRepository.findByAppointment_Id(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Queue entry not found."));
        switch (requestedStatus) {
            case IN_PROGRESS -> start(entry.getId(), authentication);
            case COMPLETED -> complete(entry.getId(), authentication);
            case CANCELLED -> cancel(entry.getId(), authentication);
            default -> throw new BadRequestException(
                    "Use the queue endpoints to change an appointment after check-in."
            );
        }
    }

    private LockedQueue lockQueue(Long queueEntryId) {
        QueueEntry snapshot = queueEntryRepository.findById(queueEntryId)
                .orElseThrow(() -> new ResourceNotFoundException("Queue entry not found."));
        Doctor doctor = lockDoctor(snapshot.getDoctor().getId());
        Appointment appointment = appointmentRepository.findByIdForUpdate(snapshot.getAppointment().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        QueueEntry entry = queueEntryRepository.findByIdForUpdate(queueEntryId)
                .orElseThrow(() -> new ResourceNotFoundException("Queue entry not found."));
        return new LockedQueue(doctor, appointment, entry);
    }

    private Appointment lockAppointment(QueueEntry entry) {
        return appointmentRepository.findByIdForUpdate(entry.getAppointment().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
    }

    private Doctor lockDoctor(Long doctorId) {
        return doctorRepository.findByIdForUpdate(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found."));
    }

    private List<QueueEntry> activeQueueForUpdate(Long doctorId, LocalDate queueDate) {
        return queueEntryRepository.findActiveQueueForUpdate(doctorId, queueDate, ACTIVE_STATUSES);
    }

    private void publishQueueUpdates(
            Long doctorId,
            LocalDate queueDate,
            QueueEntry changedEntry,
            List<QueueEntry> activeQueue
    ) {
        boolean changedEntryIsActive = false;
        for (int index = 0; index < activeQueue.size(); index++) {
            QueueEntry entry = activeQueue.get(index);
            if (entry.getId().equals(changedEntry.getId())) {
                changedEntryIsActive = true;
            }
            eventPublisher.publishEvent(new QueueUpdateEvent(
                    doctorId,
                    entry.getPatient().getUser().getEmail(),
                    toResponse(entry, index + 1)
            ));
        }
        if (!changedEntryIsActive) {
            eventPublisher.publishEvent(new QueueUpdateEvent(
                    doctorId,
                    changedEntry.getPatient().getUser().getEmail(),
                    toResponse(changedEntry, null)
            ));
        }
    }

    private List<QueueEntryResponse> responsesFor(List<QueueEntry> entries) {
        List<QueueEntryResponse> responses = new ArrayList<>(entries.size());
        for (int index = 0; index < entries.size(); index++) {
            responses.add(toResponse(entries.get(index), index + 1));
        }
        return List.copyOf(responses);
    }

    private QueueEntryResponse responseFor(QueueEntry entry, List<QueueEntry> activeQueue) {
        Integer position = positionOf(activeQueue, entry.getId());
        return toResponse(entry, position);
    }

    private static Map<Long, Integer> positionsFor(List<QueueEntry> entries) {
        Map<Long, Integer> positions = new HashMap<>();
        for (int index = 0; index < entries.size(); index++) {
            positions.put(entries.get(index).getId(), index + 1);
        }
        return positions;
    }

    private static Integer positionOf(List<QueueEntry> activeQueue, Long entryId) {
        for (int index = 0; index < activeQueue.size(); index++) {
            if (activeQueue.get(index).getId().equals(entryId)) {
                return index + 1;
            }
        }
        return null;
    }

    private static QueueEntryResponse toResponse(QueueEntry entry, Integer position) {
        return new QueueEntryResponse(
                entry.getId(),
                entry.getDoctor().getId(),
                entry.getQueueDate(),
                entry.getQueueNumber(),
                entry.getStatus(),
                entry.getPriority(),
                position,
                entry.getCheckedInAt(),
                entry.getCalledAt(),
                entry.getStartedAt(),
                entry.getCompletedAt()
        );
    }

    private User currentUser(Authentication authentication) {
        return userRepository.findByEmail(authentication.getName())
                .filter(User::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    private void requireCanViewDoctorQueue(User user, Long doctorId) {
        if (user.getRole() == UserRole.ROLE_ADMIN) {
            return;
        }
        Doctor doctor = doctorRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new AccessDeniedException("Doctor access is required."));
        if (user.getRole() != UserRole.ROLE_DOCTOR || !doctor.getId().equals(doctorId)) {
            throw new AccessDeniedException("You are not allowed to view this queue.");
        }
    }

    private void requireDoctorOwner(User user, Doctor doctor) {
        if (user.getRole() != UserRole.ROLE_DOCTOR || !ownsDoctorProfile(user, doctor)) {
            throw new AccessDeniedException("Only the assigned doctor can manage this queue.");
        }
    }

    private boolean ownsDoctorProfile(User user, Doctor doctor) {
        return doctor.getUser().getId().equals(user.getId());
    }

    private static void requireRole(User user, UserRole role) {
        if (user.getRole() != role) {
            throw new AccessDeniedException("You are not allowed to perform this action.");
        }
    }

    private static void requireStatus(QueueEntry entry, QueueEntryStatus expectedStatus) {
        if (entry.getStatus() != expectedStatus) {
            throw new BadRequestException("Queue entry must be in " + expectedStatus + " status.");
        }
    }

    private static void requireAppointmentStatus(Appointment appointment, AppointmentStatus expectedStatus) {
        if (appointment.getStatus() != expectedStatus) {
            throw new BadRequestException("Appointment must be in " + expectedStatus + " status.");
        }
    }

    private static boolean isActive(QueueEntryStatus status) {
        return ACTIVE_STATUSES.contains(status);
    }

    private static LocalDate utcToday() {
        return LocalDate.now(ZoneOffset.UTC);
    }

    private static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private record LockedQueue(Doctor doctor, Appointment appointment, QueueEntry entry) {
    }
}
