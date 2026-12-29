package com.talentlens.notification;

/**
 * A stage change rendered into words from the configured templates.
 */
public record StageChangeMessage(String subject, String body) {
}
