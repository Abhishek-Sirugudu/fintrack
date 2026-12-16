package com.fintrack.apiservice.outbox.dto;

import com.fintrack.apiservice.outbox.entity.OutboxEvent;
import com.fintrack.apiservice.outbox.entity.OutboxEventStatus;

import java.time.Instant;
import java.util.UUID;

public record OutboxEventAdminResponse(
        Long id,
        UUID eventId,
        String aggregateType,
        Long aggregateId,
        String eventType,
        Integer eventVersion,
        OutboxEventStatus status,
        Integer attemptCount,
        Instant availableAt,
        String lastError,
        Instant createdAt,
        Instant updatedAt
) {
    public static OutboxEventAdminResponse from(OutboxEvent event) {
        return new OutboxEventAdminResponse(
                event.getId(),
                event.getEventId(),
                event.getAggregateType(),
                event.getAggregateId(),
                event.getEventType(),
                event.getEventVersion(),
                event.getStatus(),
                event.getAttemptCount(),
                event.getAvailableAt(),
                event.getLastError(),
                event.getCreatedAt(),
                event.getUpdatedAt()
        );
    }
}
