package com.talentlens.notification;

import java.time.Instant;

import com.talentlens.application.ApplicationStatus;

/**
 * An application moved from one stage of the pipeline to another. Published inside the transaction that made the
 * change and delivered to the {@link NotificationSender}s once that transaction commits.
 */
public record StageChangeEvent(
        Long applicationId,
        Long candidateId,
        String candidateName,
        String candidateEmail,
        Long jobId,
        String jobTitle,
        ApplicationStatus fromStatus,
        ApplicationStatus toStatus,
        Instant changedAt) {
}
