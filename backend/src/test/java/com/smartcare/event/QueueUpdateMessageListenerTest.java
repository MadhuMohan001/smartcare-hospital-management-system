package com.smartcare.event;

import com.smartcare.dto.response.QueueEntryResponse;
import com.smartcare.entity.enums.QueueEntryStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class QueueUpdateMessageListenerTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Test
    void sendsOnlySanitizedQueueDtoToPatientAndDoctorDestinations() {
        QueueUpdateMessageListener listener = new QueueUpdateMessageListener(messagingTemplate);
        QueueEntryResponse update = new QueueEntryResponse(
                40L,
                20L,
                LocalDate.of(2026, 11, 28),
                3,
                QueueEntryStatus.WAITING,
                0,
                2,
                LocalDateTime.of(2026, 11, 28, 10, 0),
                null,
                null,
                null
        );

        listener.publishQueueUpdate(new QueueUpdateEvent(20L, "patient@example.com", update));

        verify(messagingTemplate).convertAndSendToUser("patient@example.com", "/queue/my", update);
        verify(messagingTemplate).convertAndSend("/topic/queues/20", update);
    }

    @Test
    void listenerIsBoundToSuccessfulTransactionCommit() throws Exception {
        Method method = QueueUpdateMessageListener.class.getMethod(
                "publishQueueUpdate",
                QueueUpdateEvent.class
        );

        TransactionalEventListener listener = method.getAnnotation(TransactionalEventListener.class);

        assertEquals(TransactionPhase.AFTER_COMMIT, listener.phase());
        assertEquals(false, listener.fallbackExecution());
    }
}
