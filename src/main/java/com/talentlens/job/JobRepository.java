package com.talentlens.job;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface JobRepository extends JpaRepository<Job, Long>, JpaSpecificationExecutor<Job> {

    /** Finds a job that has not been soft-deleted. */
    Optional<Job> findByIdAndDeletedAtIsNull(Long id);

    /** Each row is a status and the number of jobs in it, leaving out soft-deleted jobs. */
    @Query("select j.status, count(j) from Job j where j.deletedAt is null group by j.status")
    List<Object[]> countActiveByStatus();
}
