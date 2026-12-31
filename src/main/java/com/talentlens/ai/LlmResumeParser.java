package com.talentlens.ai;

import com.talentlens.common.AiUnavailableException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class LlmResumeParser implements ResumeParser {

    private final ChatClient chatClient;
    private final ModelCallMetrics metrics;

    public LlmResumeParser(ChatClient.Builder builder, ModelCallMetrics metrics, PromptTemplateProperties prompts) {
        this.chatClient = builder.defaultSystem(prompts.resumeParsing()).build();
        this.metrics = metrics;
    }

    @Override
    public ResumeProfile parse(String resumeText) {
        try {
            return metrics.record(ModelCallMetrics.RESUME_PARSING, () -> chatClient.prompt()
                    .user(user -> user.text("Resume:\n---\n{resume}\n---").param("resume", resumeText))
                    .call()
                    .entity(ResumeProfile.class));
        } catch (RuntimeException ex) {
            throw new AiUnavailableException("Resume parsing is unavailable right now", ex);
        }
    }
}
