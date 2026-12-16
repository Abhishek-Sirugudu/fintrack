package com.fintrack.apiservice.outbox.exception;

public class OutboxEventNotFoundException extends RuntimeException {

    public OutboxEventNotFoundException(Long outboxEventId) {
        super("Outbox event not found: " + outboxEventId);
    }
}
