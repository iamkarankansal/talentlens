package com.talentlens.config;

import com.talentlens.notification.StageChangeTemplateProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(StageChangeTemplateProperties.class)
public class NotificationConfig {
}
