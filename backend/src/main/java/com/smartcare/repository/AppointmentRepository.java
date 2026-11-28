package com.smartcare.repository;

import com.smartcare.entity.Appointment;
import com.smartcare.entity.enums.AppointmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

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

    boolean existsByPatient_IdAndDoctor_User_Email(Long patientId, String doctorEmail);

    List<Appointment> findByDoctor_IdAndAppointmentDateAndStatusNot(
            Long doctorId,
            LocalDate appointmentDate,
            AppointmentStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select a from Appointment a
            where a.doctor.id = :doctorId
              and a.appointmentDate = :appointmentDate
              and a.status <> :cancelledStatus
              and a.startTime < :endTime
              and a.endTime > :startTime
            """)
    List<Appointment> findConflictingAppointmentsForUpdate(
            @Param("doctorId") Long doctorId,
            @Param("appointmentDate") LocalDate appointmentDate,
            @Param("cancelledStatus") AppointmentStatus cancelledStatus,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select a from Appointment a
            where a.patient.id = :patientId
              and a.appointmentDate = :appointmentDate
              and a.status <> :cancelledStatus
              and a.startTime < :endTime
              and a.endTime > :startTime
            """)
    List<Appointment> findPatientConflictsForUpdate(
            @Param("patientId") Long patientId,
            @Param("appointmentDate") LocalDate appointmentDate,
            @Param("cancelledStatus") AppointmentStatus cancelledStatus,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select a from Appointment a
            where (:patientId is null or a.patient.id = :patientId)
              and (:doctorId is null or a.doctor.id = :doctorId)
              and (:appointmentDate is null or a.appointmentDate = :appointmentDate)
              and (:status is null or a.status = :status)
            """)
    Page<Appointment> searchAppointments(
            @Param("patientId") Long patientId,
            @Param("doctorId") Long doctorId,
            @Param("appointmentDate") LocalDate appointmentDate,
            @Param("status") AppointmentStatus status,
            Pageable pageable
    );
}
