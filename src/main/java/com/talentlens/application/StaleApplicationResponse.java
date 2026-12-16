package com.talentlens.application;

import java.time.Instant;

/**
 * An open application that has not changed stage for a while. {@code lastStageChangeAt} is when it entered its
 * current stage and {@code daysInStage} how many whole days it has been there since.
 */
public record StaleApplicationResponse(Long id, Long candidateId, String candidateName, Long jobId, String jobTitle,
                                       ApplicationStatus status, Instant lastStageChangeAt, long daysInStage) {
}
