package com.talentlens.application;

import java.time.LocalDate;
import java.util.List;

/**
 * How many applications a job received on each of the last {@code days} days (UTC), oldest first and ending today.
 * Days without applications are listed with {@code 0}.
 */
public record ApplicationTrendResponse(Long jobId, String jobTitle, int days, long total, List<DailyCount> daily) {

    public record DailyCount(LocalDate date, long applications) {
    }
}
