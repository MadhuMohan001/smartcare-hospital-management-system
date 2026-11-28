package com.smartcare.database;

import com.smartcare.dto.request.QueueCheckInRequest;
import com.smartcare.dto.response.QueueEntryResponse;
import com.smartcare.entity.Appointment;
import com.smartcare.entity.Department;
import com.smartcare.entity.Doctor;
import com.smartcare.entity.Patient;
import com.smartcare.entity.User;
import com.smartcare.entity.enums.AppointmentStatus;
import com.smartcare.entity.enums.UserRole;
import com.smartcare.repository.AppointmentRepository;
import com.smartcare.repository.DepartmentRepository;
import com.smartcare.repository.DoctorRepository;
import com.smartcare.repository.PatientRepository;
import com.smartcare.repository.QueueEntryRepository;
import com.smartcare.repository.UserRepository;
import com.smartcare.service.QueueManagementService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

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

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "DB_INTEGRATION_TEST", matches = "true")
class QueueConcurrencyIntegrationTest {

    @Autowired
    private QueueManagementService queueManagementService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private QueueEntryRepository queueEntryRepository;

    @Test
    void concurrentCheckInsForOneDoctorReceiveDifferentPermanentQueueNumbers() throws Exception {
        String suffix = UUID.randomUUID().toString();
        Department department = departmentRepository.save(new Department("Queue Test " + suffix, null));
        User doctorUser = new User("Test Doctor", "queue-doctor-" + suffix + "@example.test", "hash", null);
        doctorUser.setRole(UserRole.ROLE_DOCTOR);
        doctorUser = userRepository.save(doctorUser);
        Doctor doctor = new Doctor(doctorUser, department);
        doctor.setSpecialization("Test");
        doctor.setConsultationFee(new BigDecimal("0.00"));
        doctor.setAverageConsultationMinutes(30);
        doctor = doctorRepository.save(doctor);

        List<User> patientUsers = new ArrayList<>();
        List<Appointment> appointments = new ArrayList<>();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (int index = 0; index < 2; index++) {
            User patientUser = new User(
                    "Test Patient",
                    "queue-patient-" + index + "-" + suffix + "@example.test",
                    "hash",
                    null
            );
            patientUser.setRole(UserRole.ROLE_PATIENT);
            patientUser = userRepository.save(patientUser);
            patientUsers.add(patientUser);
            Patient patient = patientRepository.save(new Patient(patientUser));
            Appointment appointment = new Appointment(
                    patient,
                    doctor,
                    today,
                    LocalTime.of(9 + index, 0),
                    LocalTime.of(9 + index, 30),
                    AppointmentStatus.BOOKED,
                    null
            );
            appointments.add(appointmentRepository.save(appointment));
        }

        var executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<QueueEntryResponse>> results = new ArrayList<>();
            for (int index = 0; index < appointments.size(); index++) {
                final int currentIndex = index;
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    String email = patientUsers.get(currentIndex).getEmail();
                    return queueManagementService.checkIn(
                            new QueueCheckInRequest(appointments.get(currentIndex).getId()),
                            new UsernamePasswordAuthenticationToken(
                                    email,
                                    null,
                                    List.of(new SimpleGrantedAuthority("ROLE_PATIENT"))
                            )
                    );
                }));
            }
            ready.await();
            start.countDown();
            List<Integer> assignedNumbers = List.of(results.get(0).get().queueNumber(), results.get(1).get().queueNumber())
                    .stream()
                    .sorted()
                    .toList();

            assertEquals(List.of(1, 2), assignedNumbers);
        } finally {
            executor.shutdownNow();
            SecurityContextHolder.clearContext();
            for (Appointment appointment : appointments) {
                queueEntryRepository.findByAppointment_Id(appointment.getId())
                        .ifPresent(queueEntryRepository::delete);
                appointmentRepository.deleteById(appointment.getId());
            }
            for (User patientUser : patientUsers) {
                patientRepository.findByUser_Id(patientUser.getId())
                        .ifPresent(patientRepository::delete);
                userRepository.deleteById(patientUser.getId());
            }
            doctorRepository.deleteById(doctor.getId());
            userRepository.deleteById(doctorUser.getId());
            departmentRepository.deleteById(department.getId());
        }
    }
}
