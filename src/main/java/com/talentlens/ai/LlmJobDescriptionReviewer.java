package com.talentlens.ai;

import com.talentlens.common.AiUnavailableException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class LlmJobDescriptionReviewer implements JobDescriptionReviewer {

    private final ChatClient chatClient;
    private final ModelCallMetrics metrics;

    public LlmJobDescriptionReviewer(ChatClient.Builder builder, ModelCallMetrics metrics,
            PromptTemplateProperties prompts) {
        this.chatClient = builder.defaultSystem(prompts.jobReview()).build();
        this.metrics = metrics;
    }

    @Override
    public JobDescriptionReview review(String jobText) {
        try {
            return metrics.record(ModelCallMetrics.JOB_REVIEW, () -> chatClient.prompt()
                    .user(user -> user.text("Job:\n---\n{job}\n---").param("job", jobText))
                    .call()
                    .entity(JobDescriptionReview.class));
        } catch (RuntimeException ex) {
            throw new AiUnavailableException("Job description reviews are unavailable right now", ex);
        }
    }
}
