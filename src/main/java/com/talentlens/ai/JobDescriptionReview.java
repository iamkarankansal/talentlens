package com.talentlens.ai;

import java.util.List;

/**
 * The language model's review of a job description: a short summary, wording that is vague or ambiguous,
 * information a candidate would expect but cannot find, and wording that may put off or exclude applicants.
 */
public record JobDescriptionReview(String summary, List<String> unclear, List<String> missing,
                                   List<String> exclusionary) {
}
