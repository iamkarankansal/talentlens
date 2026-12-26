package com.talentlens.interview;

/**
 * Where an interview stands. New interviews start as {@code SCHEDULED}; a cancelled interview stays listed as
 * {@code CANCELLED} and no longer blocks the interviewer's time.
 */
public enum InterviewStatus {
    SCHEDULED,
    CANCELLED
}
