package com.talentlens.matching;

import java.time.Instant;
import java.util.List;

/**
 * Result of embedding every open job that had no embedding yet.
 */
public record BatchJobEmbeddingResponse(int embedded, List<Long> jobIds, Instant embeddedAt) {
}
