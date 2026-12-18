package com.talentlens.candidate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CandidateTagRequest(
        @NotBlank(message = "tag is required")
        @Size(max = 50, message = "tag must be at most 50 characters") String tag) {
}
