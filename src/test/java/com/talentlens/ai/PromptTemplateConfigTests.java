package com.talentlens.ai;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "talentlens.ai.prompts.shortlist=Shortlist only candidates with five years of experience.",
        "talentlens.ai.prompts.email-draft=Write short, friendly emails signed by Talent Acquisition."
})
class PromptTemplateConfigTests {

    @Autowired
    private PromptTemplateProperties prompts;

    @Test
    void readsPromptsFromConfiguration() {
        assertThat(prompts.shortlist()).isEqualTo("Shortlist only candidates with five years of experience.");
        assertThat(prompts.emailDraft()).isEqualTo("Write short, friendly emails signed by Talent Acquisition.");
    }

    @Test
    void unsetPromptsKeepTheBuiltInWording() {
        assertThat(prompts.matchExplanation()).isEqualTo(PromptTemplateProperties.DEFAULT_MATCH_EXPLANATION);
        assertThat(prompts.candidateChat()).isEqualTo(PromptTemplateProperties.DEFAULT_CANDIDATE_CHAT);
    }
}
