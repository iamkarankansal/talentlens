package com.talentlens.matching;

import java.io.Serializable;
import java.util.List;

/**
 * Candidates ranked for a job, best match first, out of all candidates that have an embedding
 * comparable with the job's.
 */
public record CandidateRankingResponse(Long jobId, int candidatesConsidered, List<CandidateMatchResponse> matches)
        implements Serializable {

    /**
     * The same ranking keeping only matches scoring at least {@code minScore}, or this ranking unchanged when
     * {@code minScore} is null. Matches are sorted best first, so the kept ones keep their ranks.
     */
    public CandidateRankingResponse withMinScore(Double minScore) {
        if (minScore == null) {
            return this;
        }
        List<CandidateMatchResponse> kept = matches.stream().filter(match -> match.score() >= minScore).toList();
        return new CandidateRankingResponse(jobId, candidatesConsidered, kept);
    }
}
