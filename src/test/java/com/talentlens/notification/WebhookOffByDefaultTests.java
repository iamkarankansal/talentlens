package com.talentlens.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

@SpringBootTest
class WebhookOffByDefaultTests {

    @Autowired
    private ApplicationContext context;

    @Test
    void noWebhookSenderWithoutAUrl() {
        assertThat(context.getBeansOfType(WebhookNotificationSender.class)).isEmpty();
        assertThat(context.getBeansOfType(NotificationSender.class)).containsOnlyKeys("loggingNotificationSender");
    }
}
