package com.talentlens.matching;

import java.nio.charset.StandardCharsets;

import com.talentlens.common.BadRequestException;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Matching",
        description = "Semantic ranking of candidates for a job, match explanations and skill-gap reports")
public class MatchingController {

    private final MatchingService service;
    private final SkillGapService skillGapService;

    public MatchingController(MatchingService service, SkillGapService skillGapService) {
        this.service = service;
        this.skillGapService = skillGapService;
    }

    /**
     * Ranks candidates by the cosine similarity of their embedding to the job's embedding, best first,
     * optionally keeping only those scoring at least {@code minScore}.
     */
    @GetMapping("/api/v1/jobs/{jobId}/matches")
    public CandidateRankingResponse rankCandidates(@PathVariable Long jobId,
            @RequestParam(defaultValue = "10") int limit, @RequestParam(required = false) Double minScore) {
        checkMinScore(minScore);
        return service.rankCandidates(jobId, limit).withMinScore(minScore);
    }

    /**
     * Downloads the same ranking as a CSV file, up to the maximum limit by default.
     */
    @GetMapping("/api/v1/jobs/{jobId}/matches/export")
    public ResponseEntity<String> exportRanking(@PathVariable Long jobId,
            @RequestParam(defaultValue = "" + MatchingService.MAX_LIMIT) int limit,
            @RequestParam(required = false) Double minScore) {
        checkMinScore(minScore);
        CandidateRankingResponse ranking = service.rankCandidates(jobId, limit).withMinScore(minScore);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("job-" + jobId + "-ranked-candidates.csv")
                .build();
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(RankingCsvWriter.write(ranking.matches()));
    }

    /**
     * Explains why the candidate fits the job and what they are missing, using the language model.
     */
    @GetMapping("/api/v1/jobs/{jobId}/matches/{candidateId}/explanation")
    public MatchExplanationResponse explainMatch(@PathVariable Long jobId, @PathVariable Long candidateId) {
        return service.explainMatch(jobId, candidateId);
    }

    /**
     * Compares the skills the job requires with the candidate's parsed skills: matched, missing and extra.
     */
    @GetMapping("/api/v1/jobs/{jobId}/matches/{candidateId}/skill-gap")
    public SkillGapResponse skillGap(@PathVariable Long jobId, @PathVariable Long candidateId) {
        return skillGapService.report(jobId, candidateId);
    }

    private static void checkMinScore(Double minScore) {
        if (minScore != null && (minScore.isNaN() || minScore < -1 || minScore > 1)) {
            throw new BadRequestException("minScore must be between -1 and 1");
        }
    }
}
