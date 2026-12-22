package com.talentlens.matching;

import java.math.BigDecimal;
import java.util.List;

import com.talentlens.common.CsvText;

/**
 * Writes a candidate ranking as CSV (RFC 4180): a header row, then one row per match, best first.
 */
final class RankingCsvWriter {

    static final String HEADER = "rank,candidateId,fullName,headline,score";

    private RankingCsvWriter() {
    }

    static String write(List<CandidateMatchResponse> matches) {
        StringBuilder csv = new StringBuilder(HEADER).append("\r\n");
        for (CandidateMatchResponse match : matches) {
            csv.append(match.rank()).append(',')
                    .append(match.candidateId()).append(',')
                    .append(text(match.fullName())).append(',')
                    .append(text(match.headline())).append(',')
                    .append(BigDecimal.valueOf(match.score()).toPlainString())
                    .append("\r\n");
        }
        return csv.toString();
    }

    /**
     * Formats a free-text value; see {@link CsvText#of(String)}.
     */
    static String text(String value) {
        return CsvText.of(value);
    }
}
