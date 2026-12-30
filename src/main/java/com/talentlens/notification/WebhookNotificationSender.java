package com.talentlens.notification;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.stereotype.Component;

/**
 * POSTs every stage change as JSON ({@link WebhookPayload}) to {@code talentlens.notifications.webhook.url}. Only
 * created while that URL is set, so it is off by default. A response outside 2xx, a timeout or a connection error
 * is thrown and logged by {@link StageChangeNotifier}; the stage change itself stands.
 */
@Component
@Conditional(WebhookNotificationSender.UrlConfigured.class)
public class WebhookNotificationSender implements NotificationSender {

    private final WebhookNotificationProperties properties;
    private final StageChangeMessageRenderer renderer;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public WebhookNotificationSender(WebhookNotificationProperties properties, StageChangeMessageRenderer renderer,
            ObjectMapper objectMapper) {
        this.properties = properties;
        this.renderer = renderer;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.timeout())
                .build();
    }

    @Override
    public void stageChanged(StageChangeEvent event) {
        String json;
        try {
            json = objectMapper.writeValueAsString(WebhookPayload.of(event, renderer.render(event)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not write the webhook payload", e);
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(properties.url()))
                .timeout(properties.timeout())
                .header("Content-Type", "application/json")
                .header("X-TalentLens-Event", WebhookPayload.STAGE_CHANGED)
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<Void> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (IOException e) {
            throw new IllegalStateException("Webhook request failed: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Webhook request interrupted", e);
        }
        if (response.statusCode() < 200 || response.statusCode() > 299) {
            throw new IllegalStateException("Webhook answered " + response.statusCode());
        }
    }

    /** True when a non-blank webhook URL is configured. */
    public static class UrlConfigured implements Condition {

        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            String url = context.getEnvironment().getProperty("talentlens.notifications.webhook.url");
            return url != null && !url.isBlank();
        }
    }
}
