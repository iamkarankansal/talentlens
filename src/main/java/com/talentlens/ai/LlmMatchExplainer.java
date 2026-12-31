package com.talentlens.ai;

import com.talentlens.common.AiUnavailableException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class LlmMatchExplainer implements MatchExplainer {

    private final ChatClient chatClient;
    private final ModelCallMetrics metrics;

    public LlmMatchExplainer(ChatClient.Builder builder, ModelCallMetrics metrics, PromptTemplateProperties prompts) {
        this.chatClient = builder.defaultSystem(prompts.matchExplanation()).build();
        this.metrics = metrics;
    }

    @Override
    public MatchExplanation explain(String jobText, String candidateText) {
        try {
            return metrics.record(ModelCallMetrics.MATCH_EXPLANATION, () -> chatClient.prompt()
                    .user(user -> user.text("Job:\n---\n{job}\n---\n\nCandidate:\n---\n{candidate}\n---")
                            .param("job", jobText)
                            .param("candidate", candidateText))
                    .call()
                    .entity(MatchExplanation.class));
        } catch (RuntimeException ex) {
            throw new AiUnavailableException("Match explanations are unavailable right now", ex);
        }
    }
}
