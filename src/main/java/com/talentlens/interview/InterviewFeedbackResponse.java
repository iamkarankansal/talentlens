package com.talentlens.interview;

import java.time.Instant;

public record InterviewFeedbackResponse(int rating, HireRecommendation recommendation, String comments,
                                        Instant recordedAt) {

    /** The interview's feedback, or {@code null} when none has been recorded yet. */
    static InterviewFeedbackResponse from(Interview interview) {
        if (interview.getFeedbackRating() == null) {
            return null;
        }
        return new InterviewFeedbackResponse(interview.getFeedbackRating(), interview.getFeedbackRecommendation(),
                interview.getFeedbackComments(), interview.getFeedbackAt());
    }
}
