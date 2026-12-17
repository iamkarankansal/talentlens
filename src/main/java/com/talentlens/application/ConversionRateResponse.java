package com.talentlens.application;

import java.util.Map;

/**
 * How far a job's applications got through the pipeline. {@code stages} lists {@code APPLIED}, {@code SCREENING},
 * {@code INTERVIEW}, {@code OFFER} and {@code HIRED} in pipeline order. An application counts as having reached a
 * stage when its status history shows it in that stage or a later one, even if it was rejected or withdrawn since.
 */
public record ConversionRateResponse(Long jobId, String jobTitle, long totalApplications,
                                     Map<ApplicationStatus, StageConversion> stages) {

    /**
     * {@code reached} is how many applications got to the stage; {@code rate} is that share of all the job's
     * applications as a percentage rounded to one decimal, or {@code 0.0} when the job has no applications.
     */
    public record StageConversion(long reached, double rate) {
    }
}
