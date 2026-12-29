package com.talentlens.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import com.talentlens.application.ApplicationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "talentlens.notifications.templates.subject=Update on {jobTitle}",
        "talentlens.notifications.templates.body={candidateName} is now in {toStage}",
        "talentlens.notifications.templates.stages[OFFER]=Congratulations {candidateName}, an offer for {jobTitle}!"
})
class StageChangeTemplateConfigTests {

    @Autowired
    private StageChangeMessageRenderer renderer;

    @Test
    void readsTheTemplatesFromConfiguration() {
        StageChangeMessage message = renderer.render(event(ApplicationStatus.SCREENING, ApplicationStatus.INTERVIEW));

        assertThat(message.subject()).isEqualTo("Update on Backend Engineer");
        assertThat(message.body()).isEqualTo("Ravi Kumar is now in interview");
    }

    @Test
    void readsPerStageTemplatesFromConfiguration() {
        StageChangeMessage message = renderer.render(event(ApplicationStatus.INTERVIEW, ApplicationStatus.OFFER));

        assertThat(message.subject()).isEqualTo("Update on Backend Engineer");
        assertThat(message.body()).isEqualTo("Congratulations Ravi Kumar, an offer for Backend Engineer!");
    }

    private static StageChangeEvent event(ApplicationStatus from, ApplicationStatus to) {
        return new StageChangeEvent(1L, 2L, "Ravi Kumar", "ravi@example.com", 3L, "Backend Engineer", from, to,
                Instant.now());
    }
}
