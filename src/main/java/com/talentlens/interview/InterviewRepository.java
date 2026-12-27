package com.talentlens.interview;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InterviewRepository extends JpaRepository<Interview, Long> {

    List<Interview> findByApplicationIdOrderByStartsAtAscIdAsc(Long applicationId);

    List<Interview> findByInterviewerIgnoreCaseAndStatusAndStartsAtBetween(String interviewer, InterviewStatus status,
                                                                           Instant from, Instant to);

    List<Interview> findByStatusAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAscIdAsc(
            InterviewStatus status, Instant from, Instant to);

    List<Interview> findByInterviewerIgnoreCaseAndStatusAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAscIdAsc(
            String interviewer, InterviewStatus status, Instant from, Instant to);
}
