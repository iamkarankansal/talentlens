package com.talentlens.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;

import com.talentlens.application.ApplicationStatus;
import org.junit.jupiter.api.Test;

class StageChangeMessageRendererTests {

    private final StageChangeEvent event = new StageChangeEvent(7L, 3L, "Asha Verma", "asha.verma@example.com",
            2L, "Backend Engineer", ApplicationStatus.APPLIED, ApplicationStatus.SCREENING, Instant.now());

    @Test
    void usesTheDefaultWordingWhenNothingIsConfigured() {
        StageChangeMessageRenderer renderer =
                new StageChangeMessageRenderer(new StageChangeTemplateProperties(null, " ", null));

        StageChangeMessage message = renderer.render(event);

        assertThat(message.subject()).isEqualTo("Your application for Backend Engineer");
        assertThat(message.body()).isEqualTo(
                "Hi Asha Verma, your application for Backend Engineer has moved from applied to screening.");
    }

    @Test
    void fillsEveryPlaceholderAndLeavesUnknownOnesAlone() {
        StageChangeMessageRenderer renderer = new StageChangeMessageRenderer(new StageChangeTemplateProperties(
                "#{applicationId} {candidateEmail}",
                "{candidateName}/{jobTitle}/{jobId}/{fromStage}/{toStage}/{unknown}", null));

        StageChangeMessage message = renderer.render(event);

        assertThat(message.subject()).isEqualTo("#7 asha.verma@example.com");
        assertThat(message.body()).isEqualTo("Asha Verma/Backend Engineer/2/applied/screening/{unknown}");
    }

    @Test
    void aStageTemplateReplacesTheBodyForChangesIntoThatStage() {
        StageChangeMessageRenderer renderer = new StageChangeMessageRenderer(new StageChangeTemplateProperties(
                null, null, Map.of("screening", "We are reviewing your application, {candidateName}.")));

        assertThat(renderer.render(event).body()).isEqualTo("We are reviewing your application, Asha Verma.");

        StageChangeEvent rejected = new StageChangeEvent(7L, 3L, "Asha Verma", null, 2L, "Backend Engineer",
                ApplicationStatus.SCREENING, ApplicationStatus.REJECTED, Instant.now());
        assertThat(renderer.render(rejected).body()).isEqualTo(
                "Hi Asha Verma, your application for Backend Engineer has moved from screening to rejected.");
    }
}
