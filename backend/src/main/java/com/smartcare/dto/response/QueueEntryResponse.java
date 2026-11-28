package com.smartcare.dto.response;

import com.smartcare.entity.enums.QueueEntryStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record QueueEntryResponse(
        Long id,
        Long doctorId,
        LocalDate queueDate,
        Integer queueNumber,
        QueueEntryStatus status,
        Integer priority,
        Integer position,
        LocalDateTime checkedInAt,
        LocalDateTime calledAt,
        LocalDateTime startedAt,
        LocalDateTime completedAt
) {
}
