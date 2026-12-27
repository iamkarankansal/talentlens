package com.talentlens.interview;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import com.talentlens.application.Application;
import com.talentlens.application.ApplicationRepository;
import com.talentlens.audit.AuditAction;
import com.talentlens.audit.AuditService;
import com.talentlens.common.BadRequestException;
import com.talentlens.common.ConflictException;
import com.talentlens.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class InterviewService {

    /** How far ahead the upcoming list looks when no end is given. */
    static final int DEFAULT_UPCOMING_DAYS = 30;

    /** The widest date range the upcoming list accepts. */
    static final int MAX_UPCOMING_DAYS = 90;

    /** The longest interview allowed, which bounds how far back an overlapping interview can start. */
    static final int MAX_DURATION_MINUTES = 480;

    private final InterviewRepository repository;
    private final ApplicationRepository applications;
    private final AuditService auditService;

    public InterviewService(InterviewRepository repository, ApplicationRepository applications,
                            AuditService auditService) {
        this.repository = repository;
        this.applications = applications;
        this.auditService = auditService;
    }

    /**
     * Schedules an interview for an application that is still open, that is, not hired, rejected or withdrawn.
     * The interviewer must be free: an overlap with another of their scheduled interviews is refused.
     */
    public InterviewResponse schedule(Long applicationId, InterviewRequest request) {
        Application application = getApplicationOrThrow(applicationId);
        if (application.getStatus().isFinal()) {
            throw new ConflictException("Application " + applicationId + " is " + application.getStatus()
                    + " and cannot get new interviews");
        }
        String interviewer = request.interviewer().strip();
        Instant startsAt = request.startsAt();
        Instant endsAt = startsAt.plusSeconds(request.durationMinutes() * 60L);
        ensureInterviewerIsFree(interviewer, startsAt, endsAt, null);
        Interview saved = repository.save(new Interview(applicationId, startsAt, request.durationMinutes(),
                interviewer, request.mode()));
        auditService.record(AuditAction.INTERVIEW_SCHEDULED, AuditService.APPLICATION, applicationId,
                "Interview " + saved.getId() + " with " + saved.getInterviewer() + " at " + saved.getStartsAt());
        return InterviewResponse.from(saved);
    }

    /**
     * Moves a scheduled interview to a new time, keeping its duration unless a new one is given. The application
     * must still be open and the interviewer free at the new time, not counting this interview itself.
     */
    public InterviewResponse reschedule(Long id, InterviewRescheduleRequest request) {
        Interview interview = getScheduledOrThrow(id, "rescheduled");
        Application application = getApplicationOrThrow(interview.getApplicationId());
        if (application.getStatus().isFinal()) {
            throw new ConflictException("Application " + application.getId() + " is " + application.getStatus()
                    + " and its interviews cannot be rescheduled");
        }
        int durationMinutes = request.durationMinutes() != null
                ? request.durationMinutes() : interview.getDurationMinutes();
        Instant startsAt = request.startsAt();
        Instant endsAt = startsAt.plusSeconds(durationMinutes * 60L);
        ensureInterviewerIsFree(interview.getInterviewer(), startsAt, endsAt, interview.getId());
        Instant previousStart = interview.getStartsAt();
        interview.reschedule(startsAt, durationMinutes);
        Interview saved = repository.save(interview);
        auditService.record(AuditAction.INTERVIEW_RESCHEDULED, AuditService.APPLICATION, saved.getApplicationId(),
                "Interview " + saved.getId() + " moved from " + previousStart + " to " + saved.getStartsAt());
        return InterviewResponse.from(saved);
    }

    /** Cancels a scheduled interview. It stays listed with status {@code CANCELLED} and frees the interviewer. */
    public InterviewResponse cancel(Long id) {
        Interview interview = getScheduledOrThrow(id, "cancelled");
        interview.cancel();
        Interview saved = repository.save(interview);
        auditService.record(AuditAction.INTERVIEW_CANCELLED, AuditService.APPLICATION, saved.getApplicationId(),
                "Interview " + saved.getId() + " with " + saved.getInterviewer() + " at " + saved.getStartsAt()
                        + " cancelled");
        return InterviewResponse.from(saved);
    }

    /**
     * Records feedback on an interview that has started and was not cancelled, replacing any earlier feedback.
     * Blank comments are stored as {@code null}.
     */
    public InterviewResponse recordFeedback(Long id, InterviewFeedbackRequest request) {
        Interview interview = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview", id));
        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            throw new ConflictException("Interview " + id + " is CANCELLED and cannot get feedback");
        }
        if (interview.getStartsAt().isAfter(Instant.now())) {
            throw new ConflictException("Interview " + id + " has not started yet and cannot get feedback");
        }
        String comments = request.comments() == null || request.comments().isBlank()
                ? null : request.comments().strip();
        interview.recordFeedback(request.rating(), request.recommendation(), comments);
        Interview saved = repository.save(interview);
        auditService.record(AuditAction.INTERVIEW_FEEDBACK_RECORDED, AuditService.APPLICATION,
                saved.getApplicationId(), "Interview " + saved.getId() + " rated " + saved.getFeedbackRating()
                        + " by " + saved.getInterviewer() + ": " + saved.getFeedbackRecommendation());
        return InterviewResponse.from(saved);
    }

    /** Lists the application's interviews, earliest first. */
    @Transactional(readOnly = true)
    public List<InterviewResponse> listForApplication(Long applicationId) {
        getApplicationOrThrow(applicationId);
        return repository.findByApplicationIdOrderByStartsAtAscIdAsc(applicationId).stream()
                .map(InterviewResponse::from)
                .toList();
    }

    /**
     * Lists scheduled interviews across all applications that start at or after {@code from} (default now) and
     * before {@code to} (default {@value #DEFAULT_UPCOMING_DAYS} days after {@code from}), earliest first,
     * optionally for one interviewer, compared ignoring case and surrounding spaces.
     */
    @Transactional(readOnly = true)
    public List<InterviewResponse> upcoming(String interviewer, Instant from, Instant to) {
        Instant start = from != null ? from : Instant.now();
        Instant end = to != null ? to : start.plusSeconds(DEFAULT_UPCOMING_DAYS * 86_400L);
        if (!end.isAfter(start)) {
            throw new BadRequestException("to must be after from");
        }
        if (end.isAfter(start.plusSeconds(MAX_UPCOMING_DAYS * 86_400L))) {
            throw new BadRequestException("The date range can be at most " + MAX_UPCOMING_DAYS + " days");
        }
        List<Interview> interviews = interviewer == null || interviewer.isBlank()
                ? repository.findByStatusAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAscIdAsc(
                        InterviewStatus.SCHEDULED, start, end)
                : repository.findByInterviewerIgnoreCaseAndStatusAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAscIdAsc(
                        interviewer.strip(), InterviewStatus.SCHEDULED, start, end);
        return interviews.stream().map(InterviewResponse::from).toList();
    }

    /** Interviews overlap when each starts before the other ends; back-to-back interviews are allowed. */
    private void ensureInterviewerIsFree(String interviewer, Instant startsAt, Instant endsAt, Long ignoredId) {
        Instant earliestOverlappingStart = startsAt.minusSeconds(MAX_DURATION_MINUTES * 60L);
        repository.findByInterviewerIgnoreCaseAndStatusAndStartsAtBetween(interviewer, InterviewStatus.SCHEDULED,
                        earliestOverlappingStart, endsAt).stream()
                .filter(other -> !Objects.equals(other.getId(), ignoredId))
                .filter(other -> other.getStartsAt().isBefore(endsAt) && other.getEndsAt().isAfter(startsAt))
                .findFirst()
                .ifPresent(other -> {
                    throw new ConflictException(interviewer + " already has interview " + other.getId() + " from "
                            + other.getStartsAt() + " to " + other.getEndsAt());
                });
    }

    private Interview getScheduledOrThrow(Long id, String action) {
        Interview interview = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview", id));
        if (interview.getStatus() != InterviewStatus.SCHEDULED) {
            throw new ConflictException("Interview " + id + " is " + interview.getStatus() + " and cannot be " + action);
        }
        return interview;
    }

    private Application getApplicationOrThrow(Long id) {
        return applications.findById(id).orElseThrow(() -> new ResourceNotFoundException("Application", id));
    }
}
