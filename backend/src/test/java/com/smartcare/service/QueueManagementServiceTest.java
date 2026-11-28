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
import com.smartcare.repository.AppointmentRepository;
import com.smartcare.repository.DoctorRepository;
import com.smartcare.repository.PatientRepository;
import com.smartcare.repository.QueueEntryRepository;
import com.smartcare.repository.QueuePriorityAuditRepository;
import com.smartcare.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QueueManagementServiceTest {

    private static final List<QueueEntryStatus> ACTIVE_STATUSES = List.of(
            QueueEntryStatus.WAITING,
            QueueEntryStatus.CALLED,
            QueueEntryStatus.IN_PROGRESS
    );

    @Mock
    private QueueEntryRepository queueEntryRepository;

    @Mock
    private QueuePriorityAuditRepository priorityAuditRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private QueueManagementService queueService;

    @Test
    void checksInOwnedSameDayAppointmentAndAssignsFirstPermanentNumber() {
        Fixture fixture = fixture();
        QueueEntry entry = queueEntry(91L, fixture, 1, QueueEntryStatus.WAITING, 0, 1);
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(fixture.patientUser()));
        when(patientRepository.findByUser_Id(fixture.patientUser().getId()))
                .thenReturn(Optional.of(fixture.patient()));
        when(appointmentRepository.findById(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(doctorRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(fixture.doctor()));
        when(appointmentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(queueEntryRepository.findByAppointmentIdForUpdate(30L)).thenReturn(Optional.empty());
        when(queueEntryRepository.findMaximumQueueNumber(20L, fixture.today())).thenReturn(0);
        when(queueEntryRepository.save(any(QueueEntry.class))).thenReturn(entry);
        when(appointmentRepository.save(fixture.appointment())).thenReturn(fixture.appointment());
        when(queueEntryRepository.findActiveQueueForUpdate(20L, fixture.today(), ACTIVE_STATUSES))
                .thenReturn(List.of(entry));

        QueueEntryResponse response = queueService.checkIn(
                new QueueCheckInRequest(30L),
                authentication("patient@example.com")
        );

        assertEquals(1, response.queueNumber());
        assertEquals(1, response.position());
        assertEquals(AppointmentStatus.CHECKED_IN, fixture.appointment().getStatus());
        verify(queueEntryRepository).save(any(QueueEntry.class));
        verify(eventPublisher).publishEvent(any(QueueUpdateEvent.class));
    }

    @Test
    void preventsAnotherPatientFromCheckingInTheAppointment() {
        Fixture fixture = fixture();
        User otherUser = user(2L, "other@example.com", UserRole.ROLE_PATIENT);
        Patient otherPatient = new Patient(otherUser);
        when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(otherUser));
        when(patientRepository.findByUser_Id(2L)).thenReturn(Optional.of(otherPatient));
        when(appointmentRepository.findById(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(doctorRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(fixture.doctor()));
        when(appointmentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(fixture.appointment()));

        assertThrows(
                AccessDeniedException.class,
                () -> queueService.checkIn(
                        new QueueCheckInRequest(30L),
                        authentication("other@example.com")
                )
        );
        verify(queueEntryRepository, never()).save(any(QueueEntry.class));
    }

    @Test
    void rejectsCancelledAppointmentCheckIn() {
        Fixture fixture = fixture();
        fixture.appointment().setStatus(AppointmentStatus.CANCELLED);
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(fixture.patientUser()));
        when(patientRepository.findByUser_Id(fixture.patientUser().getId()))
                .thenReturn(Optional.of(fixture.patient()));
        when(appointmentRepository.findById(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(doctorRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(fixture.doctor()));
        when(appointmentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(queueEntryRepository.findByAppointmentIdForUpdate(30L)).thenReturn(Optional.empty());

        assertThrows(
                BadRequestException.class,
                () -> queueService.checkIn(
                        new QueueCheckInRequest(30L),
                        authentication("patient@example.com")
                )
        );
        verify(queueEntryRepository, never()).save(any(QueueEntry.class));
    }

    @Test
    void rejectsDuplicateCheckIn() {
        Fixture fixture = fixture();
        QueueEntry existing = queueEntry(91L, fixture, 1, QueueEntryStatus.WAITING, 0, 1);
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(fixture.patientUser()));
        when(patientRepository.findByUser_Id(fixture.patientUser().getId()))
                .thenReturn(Optional.of(fixture.patient()));
        when(appointmentRepository.findById(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(doctorRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(fixture.doctor()));
        when(appointmentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(queueEntryRepository.findByAppointmentIdForUpdate(30L)).thenReturn(Optional.of(existing));

        assertThrows(
                DuplicateResourceException.class,
                () -> queueService.checkIn(
                        new QueueCheckInRequest(30L),
                        authentication("patient@example.com")
                )
        );
    }

    @Test
    void rejectsCheckInBeforeAppointmentDate() {
        Fixture fixture = fixture();
        fixture.appointment().setAppointmentDate(fixture.today().plusDays(1));
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(fixture.patientUser()));
        when(patientRepository.findByUser_Id(fixture.patientUser().getId())).thenReturn(Optional.of(fixture.patient()));
        when(appointmentRepository.findById(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(doctorRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(fixture.doctor()));
        when(appointmentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(queueEntryRepository.findByAppointmentIdForUpdate(30L)).thenReturn(Optional.empty());

        assertThrows(
                BadRequestException.class,
                () -> queueService.checkIn(
                        new QueueCheckInRequest(30L),
                        authentication("patient@example.com")
                )
        );
        verify(queueEntryRepository, never()).save(any(QueueEntry.class));
    }

    @Test
    void ordersActiveQueueByPriorityThenCheckInAndHidesPatientIdentifiers() {
        Fixture fixture = fixture();
        User secondPatientUser = user(3L, "second@example.com", UserRole.ROLE_PATIENT);
        User thirdPatientUser = user(4L, "third@example.com", UserRole.ROLE_PATIENT);
        QueueEntry normal = queueEntry(101L, fixture, 1, QueueEntryStatus.WAITING, 0, 1);
        QueueEntry emergencyFirst = queueEntry(102L, fixture, 2, QueueEntryStatus.WAITING, 1, 2);
        emergencyFirst.setPatient(new Patient(secondPatientUser));
        QueueEntry emergencySecond = queueEntry(103L, fixture, 3, QueueEntryStatus.WAITING, 1, 3);
        emergencySecond.setPatient(new Patient(thirdPatientUser));

        when(userRepository.findByEmail("doctor@example.com")).thenReturn(Optional.of(fixture.doctorUser()));
        when(doctorRepository.findByUser_Id(fixture.doctorUser().getId())).thenReturn(Optional.of(fixture.doctor()));
        when(queueEntryRepository
                .findByDoctor_IdAndQueueDateAndStatusInOrderByPriorityDescCheckedInAtAscQueueNumberAsc(
                        20L,
                        fixture.today(),
                        ACTIVE_STATUSES
                )).thenReturn(List.of(emergencyFirst, emergencySecond, normal));

        List<QueueEntryResponse> queue = queueService.getDoctorQueue(
                20L,
                fixture.today(),
                authentication("doctor@example.com")
        );

        assertEquals(List.of(102L, 103L, 101L), queue.stream().map(QueueEntryResponse::id).toList());
        assertEquals(List.of(1, 2, 3), queue.stream().map(QueueEntryResponse::position).toList());
        verify(queueEntryRepository)
                .findByDoctor_IdAndQueueDateAndStatusInOrderByPriorityDescCheckedInAtAscQueueNumberAsc(
                        20L,
                        fixture.today(),
                        ACTIVE_STATUSES
                );
    }

    @Test
    void patientQueueViewReturnsOnlyItsOwnEntriesAndTerminalEntriesHaveNoPosition() {
        Fixture fixture = fixture();
        QueueEntry ownWaiting = queueEntry(101L, fixture, 1, QueueEntryStatus.WAITING, 0, 1);
        QueueEntry ownCompleted = queueEntry(102L, fixture, 2, QueueEntryStatus.COMPLETED, 0, 2);
        ownCompleted.setPatient(fixture.patient());
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(fixture.patientUser()));
        when(patientRepository.findByUser_Id(fixture.patientUser().getId()))
                .thenReturn(Optional.of(fixture.patient()));
        when(queueEntryRepository.findByPatient_IdAndQueueDateOrderByQueueNumberAsc(
                fixture.patient().getId(),
                fixture.today()
        )).thenReturn(List.of(ownWaiting, ownCompleted));
        when(queueEntryRepository
                .findByDoctor_IdAndQueueDateAndStatusInOrderByPriorityDescCheckedInAtAscQueueNumberAsc(
                        20L,
                        fixture.today(),
                        ACTIVE_STATUSES
                )).thenReturn(List.of(ownWaiting));

        List<QueueEntryResponse> result = queueService.getMyQueue(
                fixture.today(),
                authentication("patient@example.com")
        );

        assertEquals(2, result.size());
        assertEquals(1, result.getFirst().position());
        assertNull(result.getLast().position());
    }

    @Test
    void owningDoctorCallsHighestPriorityWaitingPatient() {
        Fixture fixture = fixture();
        fixture.appointment().setStatus(AppointmentStatus.CHECKED_IN);
        QueueEntry entry = queueEntry(101L, fixture, 1, QueueEntryStatus.WAITING, 1, 1);
        when(userRepository.findByEmail("doctor@example.com")).thenReturn(Optional.of(fixture.doctorUser()));
        when(doctorRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(fixture.doctor()));
        when(queueEntryRepository
                .findByDoctor_IdAndQueueDateAndStatusInOrderByPriorityDescCheckedInAtAscQueueNumberAsc(
                        20L,
                        fixture.today(),
                        ACTIVE_STATUSES
                )).thenReturn(List.of(entry));
        when(appointmentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(queueEntryRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(entry));
        when(queueEntryRepository.save(entry)).thenReturn(entry);
        when(queueEntryRepository.findActiveQueueForUpdate(20L, fixture.today(), ACTIVE_STATUSES))
                .thenReturn(List.of(entry));

        QueueEntryResponse response = queueService.callNext(
                20L,
                authentication("doctor@example.com")
        );

        assertEquals(QueueEntryStatus.CALLED, response.status());
        assertEquals(AppointmentStatus.CHECKED_IN, fixture.appointment().getStatus());
        verify(queueEntryRepository).save(entry);
    }

    @Test
    void preventsCallingAnAlreadyCalledQueueEntryAgain() {
        Fixture fixture = fixture();
        fixture.appointment().setStatus(AppointmentStatus.CHECKED_IN);
        QueueEntry entry = queueEntry(101L, fixture, 1, QueueEntryStatus.CALLED, 0, 1);
        when(userRepository.findByEmail("doctor@example.com")).thenReturn(Optional.of(fixture.doctorUser()));
        when(queueEntryRepository.findById(101L)).thenReturn(Optional.of(entry));
        when(doctorRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(fixture.doctor()));
        when(appointmentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(queueEntryRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(entry));

        assertThrows(
                BadRequestException.class,
                () -> queueService.call(101L, authentication("doctor@example.com"))
        );

        verify(queueEntryRepository, never()).save(any(QueueEntry.class));
        verify(eventPublisher, never()).publishEvent(any(QueueUpdateEvent.class));
    }

    @Test
    void consultationTransitionsSynchronizeQueueAndAppointment() {
        Fixture fixture = fixture();
        fixture.appointment().setStatus(AppointmentStatus.CHECKED_IN);
        QueueEntry entry = queueEntry(101L, fixture, 1, QueueEntryStatus.CALLED, 0, 1);
        when(userRepository.findByEmail("doctor@example.com")).thenReturn(Optional.of(fixture.doctorUser()));
        when(queueEntryRepository.findById(101L)).thenReturn(Optional.of(entry));
        when(doctorRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(fixture.doctor()));
        when(appointmentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(queueEntryRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(entry));
        when(queueEntryRepository.save(entry)).thenReturn(entry);
        when(appointmentRepository.save(fixture.appointment())).thenReturn(fixture.appointment());
        when(queueEntryRepository.findActiveQueueForUpdate(20L, fixture.today(), ACTIVE_STATUSES))
                .thenReturn(List.of(entry), List.of());

        QueueEntryResponse started = queueService.start(101L, authentication("doctor@example.com"));
        assertEquals(QueueEntryStatus.IN_PROGRESS, started.status());
        assertEquals(AppointmentStatus.IN_PROGRESS, fixture.appointment().getStatus());

        QueueEntryResponse completed = queueService.complete(101L, authentication("doctor@example.com"));
        assertEquals(QueueEntryStatus.COMPLETED, completed.status());
        assertEquals(AppointmentStatus.COMPLETED, fixture.appointment().getStatus());
        assertNull(completed.position());
    }

    @Test
    void priorityChangesAreAuditedAndAnotherDoctorIsDenied() {
        Fixture fixture = fixture();
        fixture.appointment().setStatus(AppointmentStatus.CHECKED_IN);
        QueueEntry entry = queueEntry(101L, fixture, 1, QueueEntryStatus.WAITING, 0, 1);
        when(userRepository.findByEmail("doctor@example.com")).thenReturn(Optional.of(fixture.doctorUser()));
        when(queueEntryRepository.findById(101L)).thenReturn(Optional.of(entry));
        when(doctorRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(fixture.doctor()));
        when(appointmentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(fixture.appointment()));
        when(queueEntryRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(entry));
        when(priorityAuditRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(queueEntryRepository.save(entry)).thenReturn(entry);
        when(queueEntryRepository.findActiveQueueForUpdate(20L, fixture.today(), ACTIVE_STATUSES))
                .thenReturn(List.of(entry));
        LocalDateTime auditStartedAt = LocalDateTime.now(ZoneOffset.UTC);

        QueueEntryResponse response = queueService.updatePriority(
                101L,
                1,
                authentication("doctor@example.com")
        );

        assertEquals(1, response.priority());
        ArgumentCaptor<QueuePriorityAudit> auditCaptor = ArgumentCaptor.forClass(QueuePriorityAudit.class);
        verify(priorityAuditRepository).save(auditCaptor.capture());
        QueuePriorityAudit audit = auditCaptor.getValue();
        assertSame(entry, audit.getQueueEntry());
        assertEquals(0, audit.getPreviousPriority());
        assertEquals(1, audit.getNewPriority());
        assertSame(fixture.doctorUser(), audit.getChangedBy());
        assertNotNull(audit.getChangedAt());
        assertFalse(audit.getChangedAt().isBefore(auditStartedAt));
        assertFalse(audit.getChangedAt().isAfter(LocalDateTime.now(ZoneOffset.UTC)));

        User otherDoctorUser = user(99L, "other-doctor@example.com", UserRole.ROLE_DOCTOR);
        when(userRepository.findByEmail("other-doctor@example.com")).thenReturn(Optional.of(otherDoctorUser));
        assertThrows(
                AccessDeniedException.class,
                () -> queueService.updatePriority(
                        101L,
                        0,
                        authentication("other-doctor@example.com")
                )
        );
    }

    private static Fixture fixture() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        User patientUser = user(1L, "patient@example.com", UserRole.ROLE_PATIENT);
        Patient patient = new Patient(patientUser);
        ReflectionTestUtils.setField(patient, "id", 10L);
        User doctorUser = user(5L, "doctor@example.com", UserRole.ROLE_DOCTOR);
        Department department = new Department("Cardiology", null);
        ReflectionTestUtils.setField(department, "id", 6L);
        Doctor doctor = new Doctor(doctorUser, department);
        ReflectionTestUtils.setField(doctor, "id", 20L);
        Appointment appointment = new Appointment(
                patient,
                doctor,
                today,
                LocalTime.NOON,
                LocalTime.NOON.plusMinutes(30),
                AppointmentStatus.BOOKED,
                null
        );
        ReflectionTestUtils.setField(appointment, "id", 30L);
        return new Fixture(today, patientUser, patient, doctorUser, doctor, appointment);
    }

    private static QueueEntry queueEntry(
            Long id,
            Fixture fixture,
            int number,
            QueueEntryStatus status,
            int priority,
            int minutesAfterNoon
    ) {
        QueueEntry entry = new QueueEntry(
                fixture.appointment(),
                fixture.patient(),
                fixture.doctor(),
                fixture.today(),
                number,
                LocalDateTime.of(fixture.today(), LocalTime.NOON).plusMinutes(minutesAfterNoon)
        );
        ReflectionTestUtils.setField(entry, "id", id);
        entry.setStatus(status);
        entry.setPriority(priority);
        return entry;
    }

    private static User user(Long id, String email, UserRole role) {
        User user = new User(email, email, "encoded-password", null);
        user.setRole(role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private static Authentication authentication(String email) {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn(email);
        return authentication;
    }

    private record Fixture(
            LocalDate today,
            User patientUser,
            Patient patient,
            User doctorUser,
            Doctor doctor,
            Appointment appointment
    ) {
    }
}
