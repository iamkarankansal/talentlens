package com.talentlens.ai;

import java.util.List;
import java.util.Objects;

import com.talentlens.job.Job;
import com.talentlens.job.JobService;
import com.talentlens.matching.EmbeddingService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Job description review", description = "Model-backed review of job descriptions")
public class JobDescriptionReviewController {

    private final JobService jobService;
    private final JobDescriptionReviewer reviewer;

    public JobDescriptionReviewController(JobService jobService, JobDescriptionReviewer reviewer) {
        this.jobService = jobService;
        this.reviewer = reviewer;
    }

    /**
     * Asks the model which parts of the job description are unclear, which information is missing and which
     * wording may exclude applicants. Nothing is stored; edit the job to act on the review.
     */
    @GetMapping("/api/v1/jobs/{jobId}/description-review")
    public JobDescriptionReviewResponse review(@PathVariable Long jobId) {
        Job job = jobService.getOrThrow(jobId);
        JobDescriptionReview review = reviewer.review(EmbeddingService.jobText(job));
        if (review == null) {
            review = new JobDescriptionReview(null, null, null, null);
        }
        return new JobDescriptionReviewResponse(jobId, job.getTitle(), review.summary(), orEmpty(review.unclear()),
                orEmpty(review.missing()), orEmpty(review.exclusionary()));
    }

    private static List<String> orEmpty(List<String> items) {
        return items == null ? List.of() : items.stream().filter(Objects::nonNull).toList();
    }
}
