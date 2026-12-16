package com.talentlens.application;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationStatusChangeRepository extends JpaRepository<ApplicationStatusChange, Long> {

    List<ApplicationStatusChange> findByApplicationIdOrderByIdAsc(Long applicationId);

    /** Every recorded stage change of the job's applications, grouped by application and oldest first. */
    @Query("select c from ApplicationStatusChange c where c.applicationId in "
            + "(select a.id from Application a where a.job.id = :jobId) "
            + "order by c.applicationId asc, c.changedAt asc, c.id asc")
    List<ApplicationStatusChange> findByJobIdOrdered(@Param("jobId") Long jobId);

    /**
     * Each row is an application id and the time of its latest stage change, for applications in one of
     * {@code statuses} on jobs that are not soft-deleted whose latest change came before {@code cutoff}.
     * Oldest change first.
     */
    @Query("select c.applicationId, max(c.changedAt) from ApplicationStatusChange c where c.applicationId in "
            + "(select a.id from Application a where a.status in :statuses and a.job.deletedAt is null) "
            + "group by c.applicationId having max(c.changedAt) < :cutoff "
            + "order by max(c.changedAt) asc, c.applicationId asc")
    List<Object[]> findLatestChangeBefore(@Param("statuses") Collection<ApplicationStatus> statuses,
                                          @Param("cutoff") Instant cutoff);
}
