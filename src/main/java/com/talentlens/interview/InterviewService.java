package com.talentlens.interview;

import java.util.List;

import com.talentlens.application.Application;
import com.talentlens.application.ApplicationRepository;
import com.talentlens.audit.AuditAction;
import com.talentlens.audit.AuditService;
import com.talentlens.common.ConflictException;
import com.talentlens.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class InterviewService {

    private final InterviewRepository repository;
    private final ApplicationRepository applications;
    private final AuditService auditService;

    public InterviewService(InterviewRepository repository, ApplicationRepository applications,
                            AuditService auditService) {
        this.repository = repository;
        this.applications = applications;
        this.auditService = auditService;
    }

    /** Schedules an interview for an application that is still open, that is, not hired, rejected or withdrawn. */
    public InterviewResponse schedule(Long applicationId, InterviewRequest request) {
        Application application = getApplicationOrThrow(applicationId);
        if (application.getStatus().isFinal()) {
            throw new ConflictException("Application " + applicationId + " is " + application.getStatus()
                    + " and cannot get new interviews");
        }
        Interview saved = repository.save(new Interview(applicationId, request.startsAt(), request.durationMinutes(),
                request.interviewer().strip(), request.mode()));
        auditService.record(AuditAction.INTERVIEW_SCHEDULED, AuditService.APPLICATION, applicationId,
                "Interview " + saved.getId() + " with " + saved.getInterviewer() + " at " + saved.getStartsAt());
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

    private Application getApplicationOrThrow(Long id) {
        return applications.findById(id).orElseThrow(() -> new ResourceNotFoundException("Application", id));
    }
}
