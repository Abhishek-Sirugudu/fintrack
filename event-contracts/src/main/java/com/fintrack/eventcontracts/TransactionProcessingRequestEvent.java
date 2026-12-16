package com.fintrack.eventcontracts;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public final class TransactionProcessingRequestEvent {

    public static final int CURRENT_VERSION = 1;

    private final UUID eventId;
    private final int eventVersion;
    private final Long transactionId;
    private final Long userId;
    private final TransactionProcessingReason reason;
    private final String correlationId;
    private final Instant occurredAt;
    private final Long categoryId;
    private final LocalDate transactionDate;
    private final Long previousCategoryId;
    private final LocalDate previousTransactionDate;

    public TransactionProcessingRequestEvent(UUID eventId,
                                             int eventVersion,
                                             Long transactionId,
                                             Long userId,
                                             TransactionProcessingReason reason,
                                             String correlationId,
                                             Instant occurredAt) {
        this(eventId, eventVersion, transactionId, userId, reason, correlationId, occurredAt, null, null, null, null);
    }

    @JsonCreator
    public TransactionProcessingRequestEvent(@JsonProperty("eventId") UUID eventId,
                                             @JsonProperty("eventVersion") int eventVersion,
                                             @JsonProperty("transactionId") Long transactionId,
                                             @JsonProperty("userId") Long userId,
                                             @JsonProperty("reason") TransactionProcessingReason reason,
                                             @JsonProperty("correlationId") String correlationId,
                                             @JsonProperty("occurredAt") Instant occurredAt,
                                             @JsonProperty("categoryId") Long categoryId,
                                             @JsonProperty("transactionDate") LocalDate transactionDate,
                                             @JsonProperty("previousCategoryId") Long previousCategoryId,
                                             @JsonProperty("previousTransactionDate") LocalDate previousTransactionDate) {
        if (eventVersion < 1) {
            throw new IllegalArgumentException("Event version must be positive");
        }

        this.eventId = Objects.requireNonNull(eventId, "Event ID is required");
        this.eventVersion = eventVersion;
        this.reason = Objects.requireNonNull(reason, "Processing reason is required");
        this.transactionId = reason == TransactionProcessingReason.BUDGET_CHANGED
                ? transactionId
                : Objects.requireNonNull(transactionId, "Transaction ID is required");
        this.userId = Objects.requireNonNull(userId, "User ID is required");
        this.correlationId = correlationId == null || correlationId.isBlank() ? eventId.toString() : correlationId;
        this.occurredAt = Objects.requireNonNull(occurredAt, "Occurred at is required");
        this.categoryId = categoryId;
        this.transactionDate = transactionDate;
        this.previousCategoryId = previousCategoryId;
        this.previousTransactionDate = previousTransactionDate;
    }

    public static TransactionProcessingRequestEvent create(UUID eventId,
                                                           Long transactionId,
                                                           Long userId,
                                                           TransactionProcessingReason reason,
                                                           String correlationId,
                                                           Instant occurredAt) {
        return new TransactionProcessingRequestEvent(
                eventId,
                CURRENT_VERSION,
                transactionId,
                userId,
                reason,
                correlationId,
                occurredAt
        );
    }

    public static TransactionProcessingRequestEvent createWithBudgetContext(UUID eventId,
                                                                            Long transactionId,
                                                                            Long userId,
                                                                            TransactionProcessingReason reason,
                                                                            String correlationId,
                                                                            Instant occurredAt,
                                                                            Long categoryId,
                                                                            LocalDate transactionDate,
                                                                            Long previousCategoryId,
                                                                            LocalDate previousTransactionDate) {
        return new TransactionProcessingRequestEvent(
                eventId,
                CURRENT_VERSION,
                transactionId,
                userId,
                reason,
                correlationId,
                occurredAt,
                categoryId,
                transactionDate,
                previousCategoryId,
                previousTransactionDate
        );
    }

    public UUID getEventId() {
        return eventId;
    }

    public int getEventVersion() {
        return eventVersion;
    }

    public Long getTransactionId() {
        return transactionId;
    }

    public Long getUserId() {
        return userId;
    }

    public TransactionProcessingReason getReason() {
        return reason;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public LocalDate getTransactionDate() {
        return transactionDate;
    }

    public Long getPreviousCategoryId() {
        return previousCategoryId;
    }

    public LocalDate getPreviousTransactionDate() {
        return previousTransactionDate;
    }
}