package com.smartcare.repository;

import com.smartcare.entity.QueueEntry;
import com.smartcare.entity.enums.QueueEntryStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface QueueEntryRepository extends JpaRepository<QueueEntry, Long> {

    Page<QueueEntry> findByDoctor_IdAndStatus(
            Long doctorId,
            QueueEntryStatus status,
            Pageable pageable
    );

    Page<QueueEntry> findByPatient_Id(Long patientId, Pageable pageable);

    Optional<QueueEntry> findByAppointment_Id(Long appointmentId);

    Page<QueueEntry> findByDoctor_IdOrderByQueueNumberAsc(Long doctorId, Pageable pageable);

    List<QueueEntry> findByPatient_IdAndQueueDateOrderByQueueNumberAsc(Long patientId, LocalDate queueDate);

    List<QueueEntry> findByDoctor_IdAndQueueDateAndStatusInOrderByPriorityDescCheckedInAtAscQueueNumberAsc(
            Long doctorId,
            LocalDate queueDate,
            List<QueueEntryStatus> statuses
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from QueueEntry q where q.id = :id")
    Optional<QueueEntry> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from QueueEntry q where q.appointment.id = :appointmentId")
    Optional<QueueEntry> findByAppointmentIdForUpdate(@Param("appointmentId") Long appointmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select q from QueueEntry q
            where q.doctor.id = :doctorId
              and q.queueDate = :queueDate
              and q.status in :statuses
            order by q.priority desc, q.checkedInAt asc, q.queueNumber asc
            """)
    List<QueueEntry> findActiveQueueForUpdate(
            @Param("doctorId") Long doctorId,
            @Param("queueDate") LocalDate queueDate,
            @Param("statuses") List<QueueEntryStatus> statuses
    );

    @Query("""
            select coalesce(max(q.queueNumber), 0)
            from QueueEntry q
            where q.doctor.id = :doctorId
              and q.queueDate = :queueDate
            """)
    Integer findMaximumQueueNumber(
            @Param("doctorId") Long doctorId,
            @Param("queueDate") LocalDate queueDate
    );
}
