package com.talentlens.candidate;

import java.math.BigDecimal;
import java.util.List;

import com.talentlens.common.CsvText;

/**
 * Writes candidates as CSV (RFC 4180): a header row, then one row per candidate in list order. Skills and tags
 * are joined with {@code "; "} into one column each.
 */
final class CandidateCsvWriter {

    static final String HEADER = "id,fullName,email,phone,source,headline,experienceYears,skills,tags,createdAt";

    private CandidateCsvWriter() {
    }

    static String write(List<CandidateResponse> candidates) {
        StringBuilder csv = new StringBuilder(HEADER).append("\r\n");
        for (CandidateResponse candidate : candidates) {
            csv.append(candidate.id()).append(',')
                    .append(CsvText.of(candidate.fullName())).append(',')
                    .append(CsvText.of(candidate.email())).append(',')
                    .append(CsvText.of(candidate.phone())).append(',')
                    .append(candidate.source() == null ? "" : candidate.source().name()).append(',')
                    .append(CsvText.of(candidate.headline())).append(',')
                    .append(candidate.experienceYears() == null
                            ? "" : BigDecimal.valueOf(candidate.experienceYears()).toPlainString()).append(',')
                    .append(CsvText.of(String.join("; ", candidate.skills()))).append(',')
                    .append(CsvText.of(String.join("; ", candidate.tags()))).append(',')
                    .append(candidate.createdAt() == null ? "" : candidate.createdAt().toString())
                    .append("\r\n");
        }
        return csv.toString();
    }
}
