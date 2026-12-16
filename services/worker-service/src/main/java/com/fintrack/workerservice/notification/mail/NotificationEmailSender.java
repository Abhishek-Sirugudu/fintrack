package com.fintrack.workerservice.notification.mail;

public interface NotificationEmailSender {

    void send(String to, String subject, String body);
}
