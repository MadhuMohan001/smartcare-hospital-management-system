package com.smartcare.dto.response;

import com.smartcare.entity.enums.QueueEntryStatus;

import java.time.LocalDateTime;

public record QueueEntryResponse(
        Long id,
        Long appointmentId,
        Long patientId,
        Long doctorId,
        Integer queueNumber,
        QueueEntryStatus status,
        Integer priority,
        LocalDateTime checkedInAt,
        LocalDateTime calledAt,
        LocalDateTime completedAt
) {
}
