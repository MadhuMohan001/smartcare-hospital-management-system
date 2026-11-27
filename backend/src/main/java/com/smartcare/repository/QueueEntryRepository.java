package com.smartcare.repository;

import com.smartcare.entity.QueueEntry;
import com.smartcare.entity.enums.QueueEntryStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
