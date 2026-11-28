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
import com.smartcare.repository.DoctorRepository;
import com.smartcare.repository.DoctorScheduleRepository;
import com.smartcare.repository.PatientRepository;
import com.smartcare.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private DoctorScheduleRepository scheduleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private QueueManagementService queueManagementService;

    @InjectMocks
    private AppointmentService appointmentService;

    @Test
    void booksOnlyAnAvailableDoctorSlotAndLocksDoctorAndPatient() {
        Fixture fixture = fixture(UserRole.ROLE_PATIENT);
        stubsBooking(fixture);
        when(appointmentRepository.findConflictingAppointmentsForUpdate(
                5L, fixture.date(), AppointmentStatus.CANCELLED, LocalTime.of(10, 0), LocalTime.of(10, 30)
        )).thenReturn(List.of());
        when(appointmentRepository.findPatientConflictsForUpdate(
                10L, fixture.date(), AppointmentStatus.CANCELLED, LocalTime.of(10, 0), LocalTime.of(10, 30)
        )).thenReturn(List.of());
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AppointmentResponse response = appointmentService.bookAppointment(
                new AppointmentRequest(5L, fixture.date(), LocalTime.of(10, 0), "Check-up"),
                authentication("patient@example.com")
        );

        assertEquals(AppointmentStatus.BOOKED, response.status());
        assertEquals(LocalTime.of(10, 30), response.endTime());
        verify(doctorRepository).findByIdForUpdate(5L);
        verify(patientRepository).findByIdForUpdate(10L);
    }

    @Test
    void rejectsUnknownDoctor() {
        Fixture fixture = fixture(UserRole.ROLE_PATIENT);
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(fixture.patientUser()));
        when(patientRepository.findByUser_Id(1L)).thenReturn(Optional.of(fixture.patient()));
        when(doctorRepository.findByIdForUpdate(404L)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> appointmentService.bookAppointment(
                        new AppointmentRequest(404L, fixture.date(), LocalTime.of(10, 0), null),
                        authentication("patient@example.com")
                )
        );
    }

    @Test
    void rejectsPastAppointmentDateTime() {
        LocalDate yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1);

        assertThrows(
                BadRequestException.class,
                () -> appointmentService.bookAppointment(
                        new AppointmentRequest(5L, yesterday, LocalTime.NOON, null),
                        mock(Authentication.class)
                )
        );
    }

    @Test
    void rejectsTimeOutsideDoctorSchedule() {
        Fixture fixture = fixture(UserRole.ROLE_PATIENT);
        stubsBooking(fixture);
        when(scheduleRepository.findActiveSchedulesForUpdate(5L, fixture.date().getDayOfWeek()))
                .thenReturn(List.of());

        assertThrows(
                BadRequestException.class,
                () -> appointmentService.bookAppointment(
                        new AppointmentRequest(5L, fixture.date(), LocalTime.of(10, 0), null),
                        authentication("patient@example.com")
                )
        );
    }

    @Test
    void rejectsConcurrentDoctorTimeConflict() {
        Fixture fixture = fixture(UserRole.ROLE_PATIENT);
        stubsBooking(fixture);
        when(scheduleRepository.findActiveSchedulesForUpdate(5L, fixture.date().getDayOfWeek()))
                .thenReturn(List.of(fixture.schedule()));
        when(appointmentRepository.findConflictingAppointmentsForUpdate(
                5L, fixture.date(), AppointmentStatus.CANCELLED, LocalTime.of(10, 0), LocalTime.of(10, 30)
        )).thenReturn(List.of(mock(Appointment.class)));

        assertThrows(
                DuplicateResourceException.class,
                () -> appointmentService.bookAppointment(
                        new AppointmentRequest(5L, fixture.date(), LocalTime.of(10, 0), null),
                        authentication("patient@example.com")
                )
        );
    }

    @Test
    void rejectsBookingOverlappingThePatientsExistingAppointment() {
        Fixture fixture = fixture(UserRole.ROLE_PATIENT);
        stubsBooking(fixture);
        when(appointmentRepository.findConflictingAppointmentsForUpdate(
                5L, fixture.date(), AppointmentStatus.CANCELLED, LocalTime.of(10, 0), LocalTime.of(10, 30)
        )).thenReturn(List.of());
        when(appointmentRepository.findPatientConflictsForUpdate(
                10L, fixture.date(), AppointmentStatus.CANCELLED, LocalTime.of(10, 0), LocalTime.of(10, 30)
        )).thenReturn(List.of(mock(Appointment.class)));

        assertThrows(
                DuplicateResourceException.class,
                () -> appointmentService.bookAppointment(
                        new AppointmentRequest(5L, fixture.date(), LocalTime.of(10, 0), null),
                        authentication("patient@example.com")
                )
        );

        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    void patientCanCancelOnlyTheirOwnBookedAppointment() {
        Fixture fixture = fixture(UserRole.ROLE_PATIENT);
        Appointment appointment = new Appointment(
                fixture.patient(),
                fixture.doctor(),
                fixture.date(),
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                AppointmentStatus.BOOKED,
                "Check-up"
        );
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(fixture.patientUser()));
        when(appointmentRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(appointment));
        when(appointmentRepository.save(appointment)).thenReturn(appointment);

        AppointmentResponse response = appointmentService.cancelOwnAppointment(
                9L,
                authentication("patient@example.com")
        );

        assertEquals(AppointmentStatus.CANCELLED, response.status());
    }

    @Test
    void preventsPatientsFromCancellingAnotherPatientsAppointment() {
        Fixture fixture = fixture(UserRole.ROLE_PATIENT);
        User otherUser = new User("Other Patient", "other@example.com", "hash", null);
        otherUser.setRole(UserRole.ROLE_PATIENT);
        ReflectionTestUtils.setField(otherUser, "id", 44L);
        Patient otherPatient = new Patient(otherUser);
        Appointment appointment = new Appointment(
                otherPatient,
                fixture.doctor(),
                fixture.date(),
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                AppointmentStatus.BOOKED,
                null
        );
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(fixture.patientUser()));
        when(appointmentRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(appointment));

        assertThrows(
                AccessDeniedException.class,
                () -> appointmentService.cancelOwnAppointment(9L, authentication("patient@example.com"))
        );
    }

    @Test
    void preventsPatientsFromReadingAnotherPatientsAppointment() {
        Fixture fixture = fixture(UserRole.ROLE_PATIENT);
        User otherUser = user(44L, "other@example.com", "Other Patient", UserRole.ROLE_PATIENT);
        Patient otherPatient = new Patient(otherUser);
        Appointment appointment = new Appointment(
                otherPatient,
                fixture.doctor(),
                fixture.date(),
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                AppointmentStatus.BOOKED,
                null
        );
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(fixture.patientUser()));
        when(appointmentRepository.findById(9L)).thenReturn(Optional.of(appointment));

        assertThrows(
                AccessDeniedException.class,
                () -> appointmentService.getAppointment(9L, authentication("patient@example.com"))
        );
    }

    @Test
    void rejectsInvalidAppointmentStatusTransition() {
        Fixture fixture = fixture(UserRole.ROLE_DOCTOR);
        Appointment appointment = new Appointment(
                fixture.patient(),
                fixture.doctor(),
                fixture.date(),
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                AppointmentStatus.BOOKED,
                null
        );
        when(userRepository.findByEmail("doctor@example.com")).thenReturn(Optional.of(fixture.doctorUser()));
        when(appointmentRepository.findById(9L)).thenReturn(Optional.of(appointment));
        when(appointmentRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(appointment));

        assertThrows(
                BadRequestException.class,
                () -> appointmentService.updateStatus(
                        9L,
                        AppointmentStatus.COMPLETED,
                        authentication("doctor@example.com")
                )
        );
    }

    @Test
    void checkedInAppointmentStatusChangesAreDelegatedToQueueWorkflow() {
        Fixture fixture = fixture(UserRole.ROLE_DOCTOR);
        Appointment appointment = new Appointment(
                fixture.patient(),
                fixture.doctor(),
                fixture.date(),
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                AppointmentStatus.CHECKED_IN,
                null
        );
        when(userRepository.findByEmail("doctor@example.com")).thenReturn(Optional.of(fixture.doctorUser()));
        when(appointmentRepository.findById(9L)).thenReturn(Optional.of(appointment));
        Authentication authentication = authentication("doctor@example.com");
        doAnswer(invocation -> {
            appointment.setStatus(AppointmentStatus.IN_PROGRESS);
            return null;
        }).when(queueManagementService).transitionAppointmentStatus(
                9L,
                AppointmentStatus.IN_PROGRESS,
                authentication
        );

        AppointmentResponse response = appointmentService.updateStatus(
                9L,
                AppointmentStatus.IN_PROGRESS,
                authentication
        );

        assertEquals(AppointmentStatus.IN_PROGRESS, response.status());
        verify(queueManagementService).transitionAppointmentStatus(
                9L,
                AppointmentStatus.IN_PROGRESS,
                authentication
        );
    }

    private void stubsBooking(Fixture fixture) {
        when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.of(fixture.patientUser()));
        when(patientRepository.findByUser_Id(1L)).thenReturn(Optional.of(fixture.patient()));
        when(doctorRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(fixture.doctor()));
        when(patientRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(fixture.patient()));
        when(scheduleRepository.findActiveSchedulesForUpdate(5L, fixture.date().getDayOfWeek()))
                .thenReturn(List.of(fixture.schedule()));
    }

    private static Fixture fixture(UserRole bookingRole) {
        LocalDate date = LocalDate.now(ZoneOffset.UTC).plusDays(14);
        User patientUser = user(1L, "patient@example.com", "Patient One", UserRole.ROLE_PATIENT);
        Patient patient = new Patient(patientUser);
        ReflectionTestUtils.setField(patient, "id", 10L);
        User doctorUser = user(2L, "doctor@example.com", "Dr. Example", UserRole.ROLE_DOCTOR);
        Department department = new Department("Cardiology", null);
        ReflectionTestUtils.setField(department, "id", 3L);
        Doctor doctor = new Doctor(doctorUser, department);
        ReflectionTestUtils.setField(doctor, "id", 5L);
        DoctorSchedule schedule = new DoctorSchedule(
                doctor,
                date.getDayOfWeek(),
                LocalTime.of(9, 0),
                LocalTime.of(12, 0),
                30
        );
        User currentUser = bookingRole == UserRole.ROLE_DOCTOR ? doctorUser : patientUser;
        return new Fixture(date, patientUser, patient, doctorUser, doctor, schedule, currentUser);
    }

    private static User user(Long id, String email, String name, UserRole role) {
        User user = new User(name, email, "encoded-password", null);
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
            LocalDate date,
            User patientUser,
            Patient patient,
            User doctorUser,
            Doctor doctor,
            DoctorSchedule schedule,
            User currentUser
    ) {
    }
}
