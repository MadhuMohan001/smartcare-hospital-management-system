package com.smartcare.event;

import com.smartcare.dto.response.QueueEntryResponse;

public record QueueUpdateEvent(
        Long doctorId,
        String patientEmail,
        QueueEntryResponse queueEntry
) {
}
