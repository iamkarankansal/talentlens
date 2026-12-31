package com.talentlens.ai;

import com.talentlens.common.AiUnavailableException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class LlmInterviewQuestionGenerator implements InterviewQuestionGenerator {

    private final ChatClient chatClient;
    private final ModelCallMetrics metrics;

    public LlmInterviewQuestionGenerator(ChatClient.Builder builder, ModelCallMetrics metrics,
            PromptTemplateProperties prompts) {
        this.chatClient = builder.defaultSystem(prompts.interviewQuestions()).build();
        this.metrics = metrics;
    }

    @Override
    public InterviewQuestions generate(String jobText, String candidateText, int count) {
        try {
            return metrics.record(ModelCallMetrics.INTERVIEW_QUESTIONS, () -> chatClient.prompt()
                    .user(user -> user.text("Write exactly {count} questions.\n\nJob:\n---\n{job}\n---\n\n"
                                    + "Candidate:\n---\n{candidate}\n---")
                            .param("count", String.valueOf(count))
                            .param("job", jobText)
                            .param("candidate", candidateText))
                    .call()
                    .entity(InterviewQuestions.class));
        } catch (RuntimeException ex) {
            throw new AiUnavailableException("Interview questions are unavailable right now", ex);
        }
    }
}
