package com.talentlens.dashboard;

import java.util.Map;

import com.talentlens.application.ApplicationStatus;
import com.talentlens.job.JobStatus;

/**
 * A recruiter's overview of the whole system. {@code jobs} and {@code stages} list every status in order, including
 * those with nothing in them. Deleted jobs and their applications are left out.
 */
public record DashboardResponse(long totalJobs, Map<JobStatus, Long> jobs, long totalCandidates,
                                long totalApplications, Map<ApplicationStatus, Long> stages) {
}
