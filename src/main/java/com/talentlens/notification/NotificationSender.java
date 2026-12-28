package com.talentlens.notification;

/**
 * Delivers stage-change notifications somewhere: a log, a webhook, an email service. Every sender bean is called
 * for every committed stage change; a sender that throws is logged and does not affect the others or the change.
 */
public interface NotificationSender {

    void stageChanged(StageChangeEvent event);
}
