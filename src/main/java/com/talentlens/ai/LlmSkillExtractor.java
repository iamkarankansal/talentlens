package com.talentlens.ai;

import java.util.List;

import com.talentlens.common.AiUnavailableException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class LlmSkillExtractor implements SkillExtractor {

    private final ChatClient chatClient;
    private final ModelCallMetrics metrics;

    public LlmSkillExtractor(ChatClient.Builder builder, ModelCallMetrics metrics, PromptTemplateProperties prompts) {
        this.chatClient = builder.defaultSystem(prompts.skillExtraction()).build();
        this.metrics = metrics;
    }

    @Override
    public List<String> requiredSkills(String jobText) {
        RequiredSkills result;
        try {
            result = metrics.record(ModelCallMetrics.SKILL_EXTRACTION, () -> chatClient.prompt()
                    .user(user -> user.text("Job:\n---\n{job}\n---").param("job", jobText))
                    .call()
                    .entity(RequiredSkills.class));
        } catch (RuntimeException ex) {
            throw new AiUnavailableException("Skill extraction is unavailable right now", ex);
        }
        return result == null || result.skills() == null ? List.of() : result.skills();
    }
}
