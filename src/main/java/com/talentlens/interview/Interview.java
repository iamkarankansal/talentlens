package com.talentlens.interview;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * An interview scheduled for an application: when it starts, how long it runs, who conducts it and how.
 */
@Entity
@Table(name = "interviews")
public class Interview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false, updatable = false)
    private Long applicationId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(nullable = false, length = 100)
    private String interviewer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InterviewMode mode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InterviewStatus status = InterviewStatus.SCHEDULED;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "feedback_rating")
    private Integer feedbackRating;

    @Enumerated(EnumType.STRING)
    @Column(name = "feedback_recommendation", length = 20)
    private HireRecommendation feedbackRecommendation;

    @Column(name = "feedback_comments", length = 2000)
    private String feedbackComments;

    @Column(name = "feedback_at")
    private Instant feedbackAt;

    protected Interview() {
    }

    public Interview(Long applicationId, Instant startsAt, int durationMinutes, String interviewer,
                     InterviewMode mode) {
        this.applicationId = applicationId;
        this.startsAt = startsAt;
        this.durationMinutes = durationMinutes;
        this.interviewer = interviewer;
        this.mode = mode;
        this.createdAt = Instant.now();
    }

    /** Moves the interview to a new start time and duration; the interviewer and mode stay the same. */
    public void reschedule(Instant startsAt, int durationMinutes) {
        this.startsAt = startsAt;
        this.durationMinutes = durationMinutes;
    }

    public void cancel() {
        this.status = InterviewStatus.CANCELLED;
    }

    /** Records the interviewer's feedback, replacing any recorded before. */
    public void recordFeedback(int rating, HireRecommendation recommendation, String comments) {
        this.feedbackRating = rating;
        this.feedbackRecommendation = recommendation;
        this.feedbackComments = comments;
        this.feedbackAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getApplicationId() { return applicationId; }
    public Instant getStartsAt() { return startsAt; }
    public int getDurationMinutes() { return durationMinutes; }
    public Instant getEndsAt() { return startsAt.plusSeconds(durationMinutes * 60L); }
    public String getInterviewer() { return interviewer; }
    public InterviewMode getMode() { return mode; }
    public InterviewStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Integer getFeedbackRating() { return feedbackRating; }
    public HireRecommendation getFeedbackRecommendation() { return feedbackRecommendation; }
    public String getFeedbackComments() { return feedbackComments; }
    public Instant getFeedbackAt() { return feedbackAt; }
}
