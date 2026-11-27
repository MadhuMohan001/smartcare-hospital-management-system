package com.smartcare.repository;

import com.smartcare.entity.Appointment;
import com.smartcare.entity.enums.AppointmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.time.LocalTime;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    Page<Appointment> findByPatient_Id(Long patientId, Pageable pageable);

    Page<Appointment> findByDoctor_Id(Long doctorId, Pageable pageable);

    Page<Appointment> findByDoctor_IdAndAppointmentDate(
            Long doctorId,
            LocalDate appointmentDate,
            Pageable pageable
    );

    Page<Appointment> findByPatient_IdAndStatus(
            Long patientId,
            AppointmentStatus status,
            Pageable pageable
    );

    boolean existsByDoctor_IdAndAppointmentDateAndStartTime(
            Long doctorId,
            LocalDate appointmentDate,
            LocalTime startTime
    );
}
