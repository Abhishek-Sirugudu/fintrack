package com.fintrack.apiservice.auth.mail;

public interface EmailSender {

    void send(String to, String subject, String body);
}
