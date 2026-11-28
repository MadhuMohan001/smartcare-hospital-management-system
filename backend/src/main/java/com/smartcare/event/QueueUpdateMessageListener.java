package com.smartcare.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class QueueUpdateMessageListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(QueueUpdateMessageListener.class);

    private final SimpMessagingTemplate messagingTemplate;

    public QueueUpdateMessageListener(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishQueueUpdate(QueueUpdateEvent event) {
        messagingTemplate.convertAndSendToUser(
                event.patientEmail(),
                "/queue/my",
                event.queueEntry()
        );
        messagingTemplate.convertAndSend(
                "/topic/queues/" + event.doctorId(),
                event.queueEntry()
        );
        LOGGER.debug(
                "Published queue update for entry {} to doctor {} and its patient",
                event.queueEntry().id(),
                event.doctorId()
        );
    }
}
