package com.talentlens.ai;

import com.talentlens.common.AiUnavailableException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class LlmCandidatePoolAssistant implements CandidatePoolAssistant {

    private final ChatClient chatClient;
    private final ModelCallMetrics metrics;

    public LlmCandidatePoolAssistant(ChatClient.Builder builder, ModelCallMetrics metrics,
            PromptTemplateProperties prompts) {
        this.chatClient = builder.defaultSystem(prompts.candidateChat()).build();
        this.metrics = metrics;
    }

    @Override
    public String answer(String question, String candidateContext) {
        try {
            return metrics.record(ModelCallMetrics.CANDIDATE_CHAT, () -> chatClient.prompt()
                    .user(user -> user.text("Candidates:\n---\n{candidates}\n---\n\nQuestion:\n---\n{question}\n---")
                            .param("candidates", candidateContext)
                            .param("question", question))
                    .call()
                    .content());
        } catch (RuntimeException ex) {
            throw new AiUnavailableException("The recruiter assistant is unavailable right now", ex);
        }
    }
}
