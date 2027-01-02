package com.talentlens.ai;

import java.util.List;

public record JobDescriptionReviewResponse(Long jobId, String title, String summary, List<String> unclear,
                                           List<String> missing, List<String> exclusionary) {
}
