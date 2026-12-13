package com.talentlens.dashboard;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.talentlens.application.ApplicationRepository;
import com.talentlens.application.ApplicationStatus;
import com.talentlens.candidate.CandidateRepository;
import com.talentlens.job.JobRepository;
import com.talentlens.job.JobStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final JobRepository jobs;
    private final CandidateRepository candidates;
    private final ApplicationRepository applications;

    public DashboardService(JobRepository jobs, CandidateRepository candidates, ApplicationRepository applications) {
        this.jobs = jobs;
        this.candidates = candidates;
        this.applications = applications;
    }

    public DashboardResponse summary() {
        Map<JobStatus, Long> jobCounts = counts(JobStatus.class, jobs.countActiveByStatus());
        Map<ApplicationStatus, Long> stageCounts =
                counts(ApplicationStatus.class, applications.countByStatusForActiveJobs());
        return new DashboardResponse(sum(jobCounts), jobCounts, candidates.count(), sum(stageCounts), stageCounts);
    }

    /** Turns {@code [status, count]} rows into a map holding every constant of the enum, zero when absent. */
    private static <E extends Enum<E>> Map<E, Long> counts(Class<E> type, List<Object[]> rows) {
        Map<E, Long> counts = new EnumMap<>(type);
        for (E constant : type.getEnumConstants()) {
            counts.put(constant, 0L);
        }
        for (Object[] row : rows) {
            counts.put(type.cast(row[0]), ((Number) row[1]).longValue());
        }
        return counts;
    }

    private static long sum(Map<?, Long> counts) {
        return counts.values().stream().mapToLong(Long::longValue).sum();
    }
}
