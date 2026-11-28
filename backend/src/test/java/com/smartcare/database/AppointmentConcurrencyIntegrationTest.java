package com.smartcare.database;

import com.smartcare.dto.request.AppointmentRequest;
import com.smartcare.entity.Department;
import com.smartcare.entity.Doctor;
import com.smartcare.entity.DoctorSchedule;
import com.smartcare.entity.Patient;
import com.smartcare.entity.User;
import com.smartcare.entity.enums.AppointmentStatus;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.exception.DuplicateResourceException;
import com.smartcare.repository.AppointmentRepository;
import com.smartcare.repository.DepartmentRepository;
import com.smartcare.repository.DoctorRepository;
import com.smartcare.repository.DoctorScheduleRepository;
import com.smartcare.repository.PatientRepository;
import com.smartcare.repository.UserRepository;
import com.smartcare.service.AppointmentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "DB_INTEGRATION_TEST", matches = "true")
class AppointmentConcurrencyIntegrationTest {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private DoctorScheduleRepository scheduleRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void concurrentBookingsForOneDoctorSlotPersistOnlyOneAppointment() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Department department = departmentRepository.save(new Department("Booking Test " + suffix, null));
        User doctorUser = new User("Test Doctor", "booking-doctor-" + suffix + "@example.test", "hash", null);
        doctorUser.setRole(UserRole.ROLE_DOCTOR);
        doctorUser = userRepository.save(doctorUser);
        Doctor doctor = new Doctor(doctorUser, department);
        doctor.setSpecialization("Test");
        doctor.setConsultationFee(new BigDecimal("0.00"));
        doctor.setAverageConsultationMinutes(30);
        doctor = doctorRepository.save(doctor);
        Long doctorId = doctor.getId();

        List<User> patientUsers = new ArrayList<>();
        for (int index = 0; index < 2; index++) {
            User patientUser = new User(
                    "Test Patient",
                    "booking-patient-" + index + "-" + suffix + "@example.test",
                    "hash",
                    null
            );
            patientUser.setRole(UserRole.ROLE_PATIENT);
            patientUser = userRepository.save(patientUser);
            patientUsers.add(patientUser);
            patientRepository.save(new Patient(patientUser));
        }

        LocalDate appointmentDate = LocalDate.now(ZoneOffset.UTC).plusWeeks(2);
        scheduleRepository.save(new DoctorSchedule(
                doctor,
                appointmentDate.getDayOfWeek(),
                LocalTime.of(9, 0),
                LocalTime.of(12, 0),
                30
        ));

        var executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Boolean>> results = new ArrayList<>();
            for (User patientUser : patientUsers) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Concurrent booking test did not start.");
                    }
                    try {
                        appointmentService.bookAppointment(
                                new AppointmentRequest(
                                        doctorId,
                                        appointmentDate,
                                        LocalTime.of(10, 0),
                                        "Concurrency test"
                                ),
                                patientAuthentication(patientUser.getEmail())
                        );
                        return true;
                    } catch (DuplicateResourceException expected) {
                        return false;
                    }
                }));
            }

            assertTrue(ready.await(10, TimeUnit.SECONDS), "Both booking requests should be ready.");
            start.countDown();
            List<Boolean> booked = List.of(
                    results.get(0).get(30, TimeUnit.SECONDS),
                    results.get(1).get(30, TimeUnit.SECONDS)
            );

            assertEquals(1, booked.stream().filter(Boolean::booleanValue).count());
            assertEquals(1, appointmentRepository.findByDoctor_IdAndAppointmentDateAndStatusNot(
                    doctorId,
                    appointmentDate,
                    AppointmentStatus.CANCELLED
            ).size());
        } finally {
            start.countDown();
            executor.shutdownNow();
            appointmentRepository.findByDoctor_IdAndAppointmentDateAndStatusNot(
                    doctorId,
                    appointmentDate,
                    AppointmentStatus.CANCELLED
            ).forEach(appointmentRepository::delete);
            scheduleRepository.deleteAll(scheduleRepository.findByDoctor_Id(doctorId));
            for (User patientUser : patientUsers) {
                patientRepository.findByUser_Id(patientUser.getId()).ifPresent(patientRepository::delete);
                userRepository.deleteById(patientUser.getId());
            }
            doctorRepository.deleteById(doctorId);
            userRepository.deleteById(doctorUser.getId());
            departmentRepository.deleteById(department.getId());
        }
    }

    private static UsernamePasswordAuthenticationToken patientAuthentication(String email) {
        return new UsernamePasswordAuthenticationToken(
                email,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_PATIENT"))
        );
    }
}
