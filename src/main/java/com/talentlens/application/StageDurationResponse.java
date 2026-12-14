package com.talentlens.application;

import java.util.Map;

/**
 * How long a job's applications stayed in each open stage of the pipeline, from their status history.
 * {@code stages} lists {@code APPLIED}, {@code SCREENING}, {@code INTERVIEW} and {@code OFFER} in pipeline order.
 */
public record StageDurationResponse(Long jobId, String jobTitle, Map<ApplicationStatus, StageDuration> stages) {

    /**
     * {@code applications} is how many applications have left the stage; {@code averageHours} is the average time
     * they spent in it, rounded to two decimals, or {@code null} when none has left it yet.
     */
    public record StageDuration(long applications, Double averageHours) {
    }
}
