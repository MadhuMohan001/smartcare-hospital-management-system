package com.smartcare.service;

import com.smartcare.dto.request.DoctorScheduleRequest;
import com.smartcare.dto.response.AvailableSlotResponse;
import com.smartcare.dto.response.DoctorScheduleResponse;
import com.smartcare.entity.Department;
import com.smartcare.entity.Doctor;
import com.smartcare.entity.DoctorSchedule;
import com.smartcare.entity.User;
import com.smartcare.entity.enums.AppointmentStatus;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.exception.BadRequestException;
import com.smartcare.exception.DuplicateResourceException;
import com.smartcare.repository.AppointmentRepository;
import com.smartcare.repository.DoctorRepository;
import com.smartcare.repository.DoctorScheduleRepository;
import com.smartcare.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DoctorScheduleServiceTest {

    @Mock
    private DoctorScheduleRepository scheduleRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private DoctorScheduleService scheduleService;

    @Test
    void createsScheduleAfterLockingDoctorAndCheckingOverlap() {
        Doctor doctor = doctor();
        when(doctorRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(doctor));
        when(scheduleRepository.findActiveOverlappingSchedulesForUpdate(
                5L, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0)
        )).thenReturn(List.of());
        when(scheduleRepository.save(org.mockito.ArgumentMatchers.any(DoctorSchedule.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DoctorScheduleResponse response = scheduleService.createSchedule(
                5L,
                new DoctorScheduleRequest(
                        DayOfWeek.MONDAY,
                        LocalTime.of(9, 0),
                        LocalTime.of(12, 0),
                        30
                ),
                administrator()
        );

        assertEquals(30, response.slotDurationMinutes());
        verify(doctorRepository).findByIdForUpdate(5L);
    }

    @Test
    void rejectsInvalidScheduleRange() {
        when(doctorRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(doctor()));

        assertThrows(
                BadRequestException.class,
                () -> scheduleService.createSchedule(
                        5L,
                        new DoctorScheduleRequest(
                                DayOfWeek.MONDAY,
                                LocalTime.of(12, 0),
                                LocalTime.of(9, 0),
                                30
                        ),
                        administrator()
                )
        );
    }

    @Test
    void rejectsOverlappingSchedules() {
        when(doctorRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(doctor()));
        when(scheduleRepository.findActiveOverlappingSchedulesForUpdate(
                5L, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0)
        )).thenReturn(List.of(mock(DoctorSchedule.class)));

        assertThrows(
                DuplicateResourceException.class,
                () -> scheduleService.createSchedule(
                        5L,
                        new DoctorScheduleRequest(
                                DayOfWeek.MONDAY,
                                LocalTime.of(9, 0),
                                LocalTime.of(12, 0),
                                30
                        ),
                        administrator()
                )
        );
    }

    @Test
    void cancelledAppointmentsDoNotBlockAvailableSlots() {
        Doctor doctor = doctor();
        LocalDate date = LocalDate.now(ZoneOffset.UTC).plusWeeks(2);
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        DoctorSchedule schedule = new DoctorSchedule(
                doctor,
                dayOfWeek,
                LocalTime.of(9, 0),
                LocalTime.of(11, 0),
                30
        );
        when(doctorRepository.findActiveDoctorById(5L)).thenReturn(Optional.of(doctor));
        when(scheduleRepository.findByDoctor_IdAndDayOfWeekAndActiveTrue(5L, dayOfWeek))
                .thenReturn(List.of(schedule));
        when(appointmentRepository.findByDoctor_IdAndAppointmentDateAndStatusNot(
                5L, date, AppointmentStatus.CANCELLED
        )).thenReturn(List.of());

        List<AvailableSlotResponse> slots = scheduleService.getAvailableSlots(5L, date);

        assertEquals(4, slots.size());
        verify(appointmentRepository).findByDoctor_IdAndAppointmentDateAndStatusNot(
                5L, date, AppointmentStatus.CANCELLED
        );
    }

    @Test
    void doctorsCannotManageAnotherDoctorsSchedule() {
        Doctor doctor = doctor();
        User otherDoctor = new User("Other Doctor", "other@example.com", "hash", null);
        otherDoctor.setRole(UserRole.ROLE_DOCTOR);
        ReflectionTestUtils.setField(otherDoctor, "id", 99L);
        when(doctorRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(doctor));
        when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(otherDoctor));

        assertThrows(
                AccessDeniedException.class,
                () -> scheduleService.createSchedule(
                        5L,
                        new DoctorScheduleRequest(
                                DayOfWeek.MONDAY,
                                LocalTime.of(9, 0),
                                LocalTime.of(12, 0),
                                30
                        ),
                        doctorAuthentication("other@example.com")
                )
        );
    }

    @Test
    void rejectsPastSlotDates() {
        assertThrows(
                BadRequestException.class,
                () -> scheduleService.getAvailableSlots(5L, LocalDate.now(ZoneOffset.UTC).minusDays(1))
        );
    }

    private static Doctor doctor() {
        User user = new User("Dr. Example", "doctor@example.com", "encoded", null);
        user.setRole(UserRole.ROLE_DOCTOR);
        ReflectionTestUtils.setField(user, "id", 20L);
        Department department = new Department("Cardiology", null);
        ReflectionTestUtils.setField(department, "id", 3L);
        Doctor doctor = new Doctor(user, department);
        ReflectionTestUtils.setField(doctor, "id", 5L);
        return doctor;
    }

    private static Authentication administrator() {
        return authentication(null, "ROLE_ADMIN");
    }

    private static Authentication doctorAuthentication(String email) {
        Authentication authentication = authentication(null, "ROLE_DOCTOR");
        when(authentication.getName()).thenReturn(email);
        return authentication;
    }

    private static Authentication authentication(String email, String role) {
        Authentication authentication = mock(Authentication.class);
        if (email != null) {
            when(authentication.getName()).thenReturn(email);
        }
        doReturn(Collections.singletonList(new SimpleGrantedAuthority(role)))
                .when(authentication).getAuthorities();
        return authentication;
    }
}
