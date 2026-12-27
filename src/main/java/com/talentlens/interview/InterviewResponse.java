package com.talentlens.interview;

import java.time.Instant;

public record InterviewResponse(Long id, Long applicationId, Instant startsAt, Instant endsAt, int durationMinutes,
                                String interviewer, InterviewMode mode, InterviewStatus status, Instant createdAt,
                                InterviewFeedbackResponse feedback) {

    static InterviewResponse from(Interview interview) {
        return new InterviewResponse(interview.getId(), interview.getApplicationId(), interview.getStartsAt(),
                interview.getEndsAt(), interview.getDurationMinutes(), interview.getInterviewer(),
                interview.getMode(), interview.getStatus(), interview.getCreatedAt(),
                InterviewFeedbackResponse.from(interview));
    }
}
