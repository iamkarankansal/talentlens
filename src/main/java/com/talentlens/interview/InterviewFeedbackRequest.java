package com.talentlens.interview;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Feedback on an interview: a 1-5 rating, a hire recommendation and optional comments. */
public record InterviewFeedbackRequest(
        @NotNull(message = "rating is required")
        @Min(value = 1, message = "rating must be between 1 and 5")
        @Max(value = 5, message = "rating must be between 1 and 5") Integer rating,
        @NotNull(message = "recommendation is required") HireRecommendation recommendation,
        @Size(max = 2000, message = "comments must be at most 2000 characters") String comments) {
}
