package com.fintrack.workerservice.notification.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.Instant;

@Entity
@Table(name = "notification_email_delivery")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationEmailDelivery {

    private static final int MAX_ERROR_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "notification_id", nullable = false, unique = true, updatable = false)
    private Long notificationId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EmailDeliveryStatus status;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "last_error", length = MAX_ERROR_LENGTH)
    private String lastError;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static NotificationEmailDelivery createPending(Long notificationId, Long userId, Instant now) {
        NotificationEmailDelivery delivery = new NotificationEmailDelivery();
        delivery.notificationId = notificationId;
        delivery.userId = userId;
        delivery.status = EmailDeliveryStatus.PENDING;
        delivery.attemptCount = 0;
        delivery.nextAttemptAt = now;
        delivery.createdAt = now;
        delivery.updatedAt = now;
        return delivery;
    }

    public void markSent(Instant now) {
        this.status = EmailDeliveryStatus.SENT;
        this.sentAt = now;
        this.lastError = null;
        this.updatedAt = now;
    }

    public void recordFailure(String errorMessage, Instant now, int maxAttempts, Duration baseDelay, Duration maxDelay) {
        this.attemptCount++;
        this.lastError = truncate(errorMessage);
        this.updatedAt = now;
        if (this.attemptCount >= maxAttempts) {
            this.status = EmailDeliveryStatus.FAILED;
        } else {
            long multiplier = 1L << Math.min(20, this.attemptCount - 1);
            Duration backoff = baseDelay.multipliedBy(multiplier);
            if (backoff.compareTo(maxDelay) > 0) {
                backoff = maxDelay;
            }
            this.nextAttemptAt = now.plus(backoff);
        }
    }

    private String truncate(String message) {
        if (message == null) {
            return null;
        }
        return message.length() <= MAX_ERROR_LENGTH ? message : message.substring(0, MAX_ERROR_LENGTH);
    }
}
