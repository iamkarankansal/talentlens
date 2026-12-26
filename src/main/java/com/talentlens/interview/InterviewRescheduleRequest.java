package com.talentlens.interview;

import java.time.Instant;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** A new time for an interview. Leaving {@code durationMinutes} out keeps the current duration. */
public record InterviewRescheduleRequest(
        @NotNull(message = "startsAt is required")
        @Future(message = "startsAt must be in the future") Instant startsAt,
        @Min(value = 15, message = "durationMinutes must be between 15 and 480")
        @Max(value = 480, message = "durationMinutes must be between 15 and 480") Integer durationMinutes) {
}
