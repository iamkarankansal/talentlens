package com.talentlens.notification;

import java.time.Instant;

/**
 * The JSON body of a stage-change webhook: the event's fields plus the rendered subject and body.
 */
public record WebhookPayload(
        String event,
        Long applicationId,
        Long candidateId,
        String candidateName,
        String candidateEmail,
        Long jobId,
        String jobTitle,
        String fromStage,
        String toStage,
        Instant changedAt,
        String subject,
        String body) {

    public static final String STAGE_CHANGED = "application.stage_changed";

    static WebhookPayload of(StageChangeEvent event, StageChangeMessage message) {
        return new WebhookPayload(STAGE_CHANGED, event.applicationId(), event.candidateId(), event.candidateName(),
                event.candidateEmail(), event.jobId(), event.jobTitle(),
                event.fromStatus() == null ? null : event.fromStatus().name(),
                event.toStatus() == null ? null : event.toStatus().name(),
                event.changedAt(), message.subject(), message.body());
    }
}
