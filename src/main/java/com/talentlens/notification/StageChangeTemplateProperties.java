package com.talentlens.notification;

import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Wording of stage-change notifications. {@code subject} and {@code body} apply to every stage change;
 * {@code stages} replaces the body for a change into one stage, keyed by the stage name (for example
 * {@code stages[OFFER]}). Blank values fall back to the defaults. See {@link StageChangeMessageRenderer} for the
 * placeholders.
 */
@ConfigurationProperties(prefix = "talentlens.notifications.templates")
public record StageChangeTemplateProperties(String subject, String body, Map<String, String> stages) {

    public static final String DEFAULT_SUBJECT = "Your application for {jobTitle}";

    public static final String DEFAULT_BODY =
            "Hi {candidateName}, your application for {jobTitle} has moved from {fromStage} to {toStage}.";

    public StageChangeTemplateProperties {
        subject = subject == null || subject.isBlank() ? DEFAULT_SUBJECT : subject;
        body = body == null || body.isBlank() ? DEFAULT_BODY : body;
        stages = stages == null ? Map.of() : Map.copyOf(stages);
    }
}
