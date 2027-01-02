package com.talentlens.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

class PromptTemplatePropertiesTests {

    @Test
    void fallsBackToTheBuiltInPromptsWhenNothingIsConfigured() {
        PromptTemplateProperties prompts = new PromptTemplateProperties(null, "  ", null, null, null, null, "", null);

        assertThat(prompts.resumeParsing()).isEqualTo(PromptTemplateProperties.DEFAULT_RESUME_PARSING);
        assertThat(prompts.skillExtraction()).isEqualTo(PromptTemplateProperties.DEFAULT_SKILL_EXTRACTION);
        assertThat(prompts.matchExplanation()).isEqualTo(PromptTemplateProperties.DEFAULT_MATCH_EXPLANATION);
        assertThat(prompts.interviewQuestions()).isEqualTo(PromptTemplateProperties.DEFAULT_INTERVIEW_QUESTIONS);
        assertThat(prompts.candidateChat()).isEqualTo(PromptTemplateProperties.DEFAULT_CANDIDATE_CHAT);
        assertThat(prompts.shortlist()).isEqualTo(PromptTemplateProperties.DEFAULT_SHORTLIST);
        assertThat(prompts.emailDraft()).isEqualTo(PromptTemplateProperties.DEFAULT_EMAIL_DRAFT);
        assertThat(prompts.jobReview()).isEqualTo(PromptTemplateProperties.DEFAULT_JOB_REVIEW);
    }

    @Test
    void keepsConfiguredPrompts() {
        PromptTemplateProperties prompts =
                new PromptTemplateProperties(null, null, "Explain the fit in one sentence.", null, null, null, null, null);

        assertThat(prompts.matchExplanation()).isEqualTo("Explain the fit in one sentence.");
        assertThat(prompts.resumeParsing()).isEqualTo(PromptTemplateProperties.DEFAULT_RESUME_PARSING);
    }

    @Test
    void rejectsPromptsWithCurlyBraces() {
        assertThatThrownBy(() ->
                new PromptTemplateProperties(null, null, null, null, "Answer {question}", null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("talentlens.ai.prompts.candidate-chat");
    }

    @Test
    void theModelClientIsBuiltWithTheConfiguredPrompt() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.defaultSystem(anyString())).thenReturn(builder);
        when(builder.build()).thenReturn(mock(ChatClient.class));
        PromptTemplateProperties prompts =
                new PromptTemplateProperties("Extract the resume fields only.", null, null, null, null, null, null, null);

        new LlmResumeParser(builder, new ModelCallMetrics(new SimpleMeterRegistry()), prompts);

        verify(builder).defaultSystem("Extract the resume fields only.");
    }
}
