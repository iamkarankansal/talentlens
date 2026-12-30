package com.talentlens.config;

import com.talentlens.notification.StageChangeTemplateProperties;
import com.talentlens.notification.WebhookNotificationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({StageChangeTemplateProperties.class, WebhookNotificationProperties.class})
public class NotificationConfig {
}
