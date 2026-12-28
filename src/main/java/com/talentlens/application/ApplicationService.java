package com.talentlens.application;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.talentlens.audit.AuditAction;
import com.talentlens.audit.AuditService;
import com.talentlens.candidate.Candidate;
import com.talentlens.candidate.CandidateService;
import com.talentlens.common.BadRequestException;
import com.talentlens.common.ConflictException;
import com.talentlens.common.PageResponse;
import com.talentlens.common.ResourceNotFoundException;
import com.talentlens.job.Job;
import com.talentlens.job.JobService;
import com.talentlens.job.JobStatus;
import com.talentlens.notification.StageChangeEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ApplicationService {

    static final int MAX_TREND_DAYS = 365;
    static final int MAX_STALE_DAYS = 365;

    private static final List<ApplicationStatus> OPEN_STATUSES = Arrays.stream(ApplicationStatus.values())
            .filter(status -> !status.isFinal())
            .toList();

    private static final List<ApplicationStatus> FORWARD_STAGES = List.of(ApplicationStatus.APPLIED,
            ApplicationStatus.SCREENING, ApplicationStatus.INTERVIEW, ApplicationStatus.OFFER, ApplicationStatus.HIRED);

    private final ApplicationRepository repository;
    private final ApplicationStatusChangeRepository statusChanges;
    private final ApplicationNoteRepository notes;
    private final CandidateService candidateService;
    private final JobService jobService;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;

    public ApplicationService(ApplicationRepository repository, ApplicationStatusChangeRepository statusChanges,
                              ApplicationNoteRepository notes, CandidateService candidateService,
                              JobService jobService, AuditService auditService, ApplicationEventPublisher events) {
        this.repository = repository;
        this.statusChanges = statusChanges;
        this.notes = notes;
        this.candidateService = candidateService;
        this.jobService = jobService;
        this.auditService = auditService;
        this.events = events;
    }

    public ApplicationResponse create(ApplicationRequest request) {
        Candidate candidate = candidateService.getOrThrow(request.candidateId());
        Job job = jobService.getOrThrow(request.jobId());
        if (job.getStatus() != JobStatus.OPEN) {
            throw new ConflictException("Job " + job.getId() + " is not open for applications");
        }
        if (job.isPastDeadline(Instant.now())) {
            throw new ConflictException("Job " + job.getId() + " stopped taking applications at " + job.getClosesAt());
        }
        if (repository.existsByCandidateIdAndJobId(candidate.getId(), job.getId())) {
            throw new ConflictException("Candidate " + candidate.getId() + " has already applied to job " + job.getId());
        }
        Application saved = repository.save(new Application(candidate, job));
        statusChanges.save(new ApplicationStatusChange(saved.getId(), null, saved.getStatus()));
        return ApplicationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse findById(Long id) {
        return ApplicationResponse.from(getOrThrow(id));
    }

    public ApplicationResponse changeStatus(Long id, ApplicationStatus next) {
        Application application = getOrThrow(id);
        ApplicationStatus current = application.getStatus();
        if (!current.canMoveTo(next)) {
            throw new ConflictException("Cannot move application " + id + " from " + current + " to " + next);
        }
        application.setStatus(next);
        ApplicationStatusChange change = statusChanges.save(new ApplicationStatusChange(id, current, next));
        auditService.record(AuditAction.APPLICATION_STATUS_CHANGED, AuditService.APPLICATION, id,
                current + " -> " + next);
        repository.flush();
        Candidate candidate = application.getCandidate();
        Job job = application.getJob();
        events.publishEvent(new StageChangeEvent(id, candidate.getId(), candidate.getFullName(), candidate.getEmail(),
                job.getId(), job.getTitle(), current, next, change.getChangedAt()));
        return ApplicationResponse.from(application);
    }

    @Transactional(readOnly = true)
    public List<ApplicationStatusChangeResponse> history(Long id) {
        getOrThrow(id);
        return statusChanges.findByApplicationIdOrderByIdAsc(id).stream()
                .map(ApplicationStatusChangeResponse::from)
                .toList();
    }

    public ApplicationNoteResponse addNote(Long id, ApplicationNoteRequest request) {
        getOrThrow(id);
        String author = request.author() == null || request.author().isBlank() ? null : request.author().strip();
        ApplicationNote saved = notes.save(new ApplicationNote(id, author, request.body().strip()));
        auditService.record(AuditAction.APPLICATION_NOTE_ADDED, AuditService.APPLICATION, id,
                author == null ? "Note " + saved.getId() : "Note " + saved.getId() + " by " + author);
        return ApplicationNoteResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ApplicationNoteResponse> listNotes(Long id) {
        getOrThrow(id);
        return notes.findByApplicationIdOrderByIdAsc(id).stream()
                .map(ApplicationNoteResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ApplicationResponse> findByJob(Long jobId, ApplicationStatus status, Pageable pageable) {
        jobService.getOrThrow(jobId);
        Page<Application> page = status == null
                ? repository.findByJobId(jobId, pageable)
                : repository.findByJobIdAndStatus(jobId, status, pageable);
        return PageResponse.from(page, ApplicationResponse::from);
    }

    @Transactional(readOnly = true)
    public ApplicationPipelineResponse pipeline(Long jobId) {
        Job job = jobService.getOrThrow(jobId);
        Map<ApplicationStatus, Long> stages = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            stages.put(status, 0L);
        }
        long total = 0;
        for (Object[] row : repository.countByStatusForJob(jobId)) {
            long count = ((Number) row[1]).longValue();
            stages.put((ApplicationStatus) row[0], count);
            total += count;
        }
        return new ApplicationPipelineResponse(job.getId(), job.getTitle(), total, stages);
    }

    /**
     * Averages the time spent in each open stage over the stays that have ended, that is, where the application
     * moved on to another stage. The stage an application is in now does not count until it leaves it.
     */
    @Transactional(readOnly = true)
    public StageDurationResponse stageDurations(Long jobId) {
        Job job = jobService.getOrThrow(jobId);
        Map<ApplicationStatus, long[]> totals = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            if (!status.isFinal()) {
                totals.put(status, new long[2]);
            }
        }
        ApplicationStatusChange previous = null;
        for (ApplicationStatusChange change : statusChanges.findByJobIdOrdered(jobId)) {
            if (previous != null && previous.getApplicationId().equals(change.getApplicationId())) {
                long[] total = totals.get(previous.getToStatus());
                if (total != null) {
                    total[0]++;
                    total[1] += Duration.between(previous.getChangedAt(), change.getChangedAt()).toSeconds();
                }
            }
            previous = change;
        }
        Map<ApplicationStatus, StageDurationResponse.StageDuration> stages = new EnumMap<>(ApplicationStatus.class);
        totals.forEach((status, total) -> stages.put(status, new StageDurationResponse.StageDuration(total[0],
                total[0] == 0 ? null : Math.round(total[1] / (double) total[0] / 36.0) / 100.0)));
        return new StageDurationResponse(job.getId(), job.getTitle(), stages);
    }

    /**
     * Counts, for each forward stage of the pipeline, the job's applications whose status history reaches that stage
     * or a later one. Every application has reached {@code APPLIED}; rejections and withdrawals keep the furthest
     * stage reached before them.
     */
    @Transactional(readOnly = true)
    public ConversionRateResponse conversionRates(Long jobId) {
        Job job = jobService.getOrThrow(jobId);
        long total = 0;
        for (Object[] row : repository.countByStatusForJob(jobId)) {
            total += ((Number) row[1]).longValue();
        }
        Map<Long, Integer> furthest = new HashMap<>();
        for (ApplicationStatusChange change : statusChanges.findByJobIdOrdered(jobId)) {
            int index = FORWARD_STAGES.indexOf(change.getToStatus());
            if (index >= 0) {
                furthest.merge(change.getApplicationId(), index, Math::max);
            }
        }
        long[] reached = new long[FORWARD_STAGES.size()];
        for (int index : furthest.values()) {
            for (int i = 1; i <= index; i++) {
                reached[i]++;
            }
        }
        reached[0] = total;
        Map<ApplicationStatus, ConversionRateResponse.StageConversion> stages = new LinkedHashMap<>();
        for (int i = 0; i < FORWARD_STAGES.size(); i++) {
            double rate = total == 0 ? 0.0 : Math.round(reached[i] * 1000.0 / total) / 10.0;
            stages.put(FORWARD_STAGES.get(i), new ConversionRateResponse.StageConversion(reached[i], rate));
        }
        return new ConversionRateResponse(job.getId(), job.getTitle(), total, stages);
    }

    /**
     * Counts the job's applications per UTC day over the last {@code days} days, today included. Every day in the
     * window is listed, oldest first, with {@code 0} where nothing came in.
     */
    @Transactional(readOnly = true)
    public ApplicationTrendResponse applicationTrend(Long jobId, int days) {
        if (days < 1 || days > MAX_TREND_DAYS) {
            throw new BadRequestException("days must be between 1 and " + MAX_TREND_DAYS);
        }
        Job job = jobService.getOrThrow(jobId);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate first = today.minusDays(days - 1L);
        Map<LocalDate, Long> counts = new LinkedHashMap<>();
        for (LocalDate date = first; !date.isAfter(today); date = date.plusDays(1)) {
            counts.put(date, 0L);
        }
        Instant since = first.atStartOfDay(ZoneOffset.UTC).toInstant();
        for (Instant createdAt : repository.findCreatedAtByJobIdSince(jobId, since)) {
            counts.computeIfPresent(LocalDate.ofInstant(createdAt, ZoneOffset.UTC), (date, count) -> count + 1);
        }
        List<ApplicationTrendResponse.DailyCount> daily = new ArrayList<>(counts.size());
        long total = 0;
        for (Map.Entry<LocalDate, Long> entry : counts.entrySet()) {
            daily.add(new ApplicationTrendResponse.DailyCount(entry.getKey(), entry.getValue()));
            total += entry.getValue();
        }
        return new ApplicationTrendResponse(job.getId(), job.getTitle(), days, total, daily);
    }

    /**
     * Lists open applications whose latest stage change is more than {@code days} days old, oldest change first.
     * Applications on soft-deleted jobs are left out.
     */
    @Transactional(readOnly = true)
    public List<StaleApplicationResponse> staleApplications(int days) {
        if (days < 1 || days > MAX_STALE_DAYS) {
            throw new BadRequestException("days must be between 1 and " + MAX_STALE_DAYS);
        }
        Instant now = Instant.now();
        List<Object[]> rows = statusChanges.findLatestChangeBefore(OPEN_STATUSES, now.minus(Duration.ofDays(days)));
        if (rows.isEmpty()) {
            return List.of();
        }
        List<Long> ids = rows.stream().map(row -> (Long) row[0]).toList();
        Map<Long, Application> applications = repository.findByIdIn(ids).stream()
                .collect(Collectors.toMap(Application::getId, Function.identity()));
        List<StaleApplicationResponse> stale = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            Application application = applications.get((Long) row[0]);
            if (application == null) {
                continue;
            }
            Instant lastChange = (Instant) row[1];
            stale.add(new StaleApplicationResponse(application.getId(),
                    application.getCandidate().getId(), application.getCandidate().getFullName(),
                    application.getJob().getId(), application.getJob().getTitle(),
                    application.getStatus(), lastChange, Duration.between(lastChange, now).toDays()));
        }
        return stale;
    }

    @Transactional(readOnly = true)
    public PageResponse<ApplicationResponse> findByCandidate(Long candidateId, Pageable pageable) {
        candidateService.getOrThrow(candidateId);
        return PageResponse.from(repository.findByCandidateId(candidateId, pageable), ApplicationResponse::from);
    }

    public void delete(Long id) {
        Application application = getOrThrow(id);
        String details = application.getCandidate().getFullName() + " for " + application.getJob().getTitle()
                + " (" + application.getStatus() + ")";
        repository.delete(application);
        auditService.record(AuditAction.APPLICATION_DELETED, AuditService.APPLICATION, id, details);
    }

    private Application getOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Application", id));
    }
}
