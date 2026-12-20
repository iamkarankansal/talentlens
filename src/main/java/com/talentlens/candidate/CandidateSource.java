package com.talentlens.candidate;

/**
 * Where a candidate came from. Recorded when the candidate is created or updated, and optional:
 * candidates added before sources existed have none.
 */
public enum CandidateSource {
    REFERRAL, JOB_BOARD, CAREERS_SITE, AGENCY, OTHER
}
