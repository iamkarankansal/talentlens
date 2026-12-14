package com.talentlens.application;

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
}
