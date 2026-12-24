package com.talentlens.interview;

import java.time.Instant;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InterviewRequest(
        @NotNull(message = "startsAt is required")
        @Future(message = "startsAt must be in the future") Instant startsAt,
        @NotNull(message = "durationMinutes is required")
        @Min(value = 15, message = "durationMinutes must be between 15 and 480")
        @Max(value = 480, message = "durationMinutes must be between 15 and 480") Integer durationMinutes,
        @NotBlank(message = "interviewer is required")
        @Size(max = 100, message = "interviewer must be at most 100 characters") String interviewer,
        @NotNull(message = "mode is required") InterviewMode mode) {
}
