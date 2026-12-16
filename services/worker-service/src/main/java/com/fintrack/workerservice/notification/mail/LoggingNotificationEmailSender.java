package com.fintrack.workerservice.notification.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(name = "fintrack.mail.provider", havingValue = "log", matchIfMissing = true)
public class LoggingNotificationEmailSender implements NotificationEmailSender {

    @Override
    public void send(String to, String subject, String body) {
        log.info("Budget alert email [log-only]: to={}, subject={}", to, subject);
    }
}
