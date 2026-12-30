package com.talentlens.notification;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where stage-change webhooks go. The webhook sender only exists while {@code url} is set; {@code timeout} bounds
 * both connecting and waiting for the response.
 */
@ConfigurationProperties(prefix = "talentlens.notifications.webhook")
public record WebhookNotificationProperties(String url, Duration timeout) {

    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);

    public WebhookNotificationProperties {
        url = url == null ? "" : url.trim();
        timeout = timeout == null || timeout.isZero() || timeout.isNegative() ? DEFAULT_TIMEOUT : timeout;
    }
}
