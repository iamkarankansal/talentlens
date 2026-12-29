package com.talentlens.notification;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import com.talentlens.application.ApplicationStatus;
import org.springframework.stereotype.Component;

/**
 * Fills the configured stage-change templates in. Placeholders: {@code {candidateName}}, {@code {candidateEmail}},
 * {@code {jobTitle}}, {@code {jobId}}, {@code {applicationId}}, {@code {fromStage}} and {@code {toStage}}. Stages
 * are written in lower case with spaces ("screening"); anything else in braces is left as it is.
 */
@Component
public class StageChangeMessageRenderer {

    private final StageChangeTemplateProperties templates;

    public StageChangeMessageRenderer(StageChangeTemplateProperties templates) {
        this.templates = templates;
    }

    public StageChangeMessage render(StageChangeEvent event) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("candidateName", text(event.candidateName()));
        values.put("candidateEmail", text(event.candidateEmail()));
        values.put("jobTitle", text(event.jobTitle()));
        values.put("jobId", event.jobId() == null ? "" : event.jobId().toString());
        values.put("applicationId", event.applicationId() == null ? "" : event.applicationId().toString());
        values.put("fromStage", stage(event.fromStatus()));
        values.put("toStage", stage(event.toStatus()));
        return new StageChangeMessage(fill(templates.subject(), values), fill(bodyFor(event.toStatus()), values));
    }

    private String bodyFor(ApplicationStatus toStatus) {
        if (toStatus != null) {
            for (Map.Entry<String, String> entry : templates.stages().entrySet()) {
                if (entry.getKey().equalsIgnoreCase(toStatus.name())
                        && entry.getValue() != null && !entry.getValue().isBlank()) {
                    return entry.getValue();
                }
            }
        }
        return templates.body();
    }

    private static String fill(String template, Map<String, String> values) {
        String result = template;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }

    private static String stage(ApplicationStatus status) {
        return status == null ? "" : status.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
