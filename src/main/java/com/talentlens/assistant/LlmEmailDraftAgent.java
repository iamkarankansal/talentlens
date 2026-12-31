package com.talentlens.assistant;

import com.talentlens.ai.ModelCallMetrics;
import com.talentlens.ai.PromptTemplateProperties;
import com.talentlens.common.AiUnavailableException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class LlmEmailDraftAgent implements EmailDraftAgent {

    private final ChatClient chatClient;
    private final ModelCallMetrics metrics;

    public LlmEmailDraftAgent(ChatClient.Builder builder, ModelCallMetrics metrics, PromptTemplateProperties prompts) {
        this.chatClient = builder.defaultSystem(prompts.emailDraft()).build();
        this.metrics = metrics;
    }

    @Override
    public EmailDraft draft(EmailType type, String note, EmailDraftTools tools) {
        try {
            return metrics.record(ModelCallMetrics.EMAIL_DRAFT, () -> chatClient.prompt()
                    .user(user -> user.text("Draft a {type} email.\n\nRecruiter note:\n---\n{note}\n---")
                            .param("type", type.name())
                            .param("note", note == null || note.isBlank() ? "(none)" : note))
                    .tools(tools)
                    .call()
                    .entity(EmailDraft.class));
        } catch (RuntimeException ex) {
            throw new AiUnavailableException("The email drafting agent is unavailable right now", ex);
        }
    }
}
