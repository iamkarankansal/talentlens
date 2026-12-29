package com.talentlens.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The default sender: writes each stage change and its rendered message to the application log and sends
 * nothing anywhere.
 */
@Component
public class LoggingNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingNotificationSender.class);

    private final StageChangeMessageRenderer renderer;

    public LoggingNotificationSender(StageChangeMessageRenderer renderer) {
        this.renderer = renderer;
    }

    @Override
    public void stageChanged(StageChangeEvent event) {
        StageChangeMessage message = renderer.render(event);
        log.info("Application {} for {} ({}) moved from {} to {}: [{}] {}", event.applicationId(),
                event.candidateName(), event.jobTitle(), event.fromStatus(), event.toStatus(), message.subject(),
                message.body());
    }
}
