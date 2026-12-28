package com.talentlens.notification;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Hands each stage change to every {@link NotificationSender} after the change has been committed, so a change
 * that rolls back notifies nobody and a failing sender never undoes a change.
 */
@Component
public class StageChangeNotifier {

    private static final Logger log = LoggerFactory.getLogger(StageChangeNotifier.class);

    private final List<NotificationSender> senders;

    public StageChangeNotifier(List<NotificationSender> senders) {
        this.senders = List.copyOf(senders);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStageChange(StageChangeEvent event) {
        for (NotificationSender sender : senders) {
            try {
                sender.stageChanged(event);
            } catch (RuntimeException e) {
                log.warn("Notification sender {} failed for application {}: {}",
                        sender.getClass().getSimpleName(), event.applicationId(), e.getMessage());
            }
        }
    }
}
