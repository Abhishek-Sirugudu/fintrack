package com.fintrack.apiservice.outbox.service;

import com.fintrack.apiservice.outbox.dto.OutboxEventAdminResponse;
import com.fintrack.apiservice.outbox.entity.OutboxEvent;
import com.fintrack.apiservice.outbox.entity.OutboxEventStatus;
import com.fintrack.apiservice.outbox.exception.OutboxEventNotFoundException;
import com.fintrack.apiservice.outbox.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class OutboxEventLifecycleService {

    private static final Duration DEFAULT_MAX_RETRY_DELAY = Duration.ofHours(1);

    private final OutboxEventRepository outboxEventRepository;

    public OutboxEventLifecycleService(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markPublished(Long outboxEventId, String lockOwner) {
        OutboxEvent event = getForUpdate(outboxEventId);
        event.markPublished(lockOwner, Instant.now());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public OutboxPublicationFailureOutcome recordPublicationFailure(Long outboxEventId, String lockOwner, String error, int maxAttempts, Duration retryDelay) {
        return recordPublicationFailure(outboxEventId, lockOwner, error, maxAttempts, retryDelay, DEFAULT_MAX_RETRY_DELAY);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public OutboxPublicationFailureOutcome recordPublicationFailure(
            Long outboxEventId,
            String lockOwner,
            String error,
            int maxAttempts,
            Duration retryDelay,
            Duration maxRetryDelay
    ) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("Maximum attempts must be positive");
        }

        if (retryDelay == null || retryDelay.isNegative()) {
            throw new IllegalArgumentException("Retry delay cannot be negative");
        }

        if (maxRetryDelay == null || maxRetryDelay.isNegative()) {
            throw new IllegalArgumentException("Maximum retry delay cannot be negative");
        }

        OutboxEvent event = getForUpdate(outboxEventId);

        if (event.getAttemptCount() >= maxAttempts) {
            event.markFailed(lockOwner, error);
            return OutboxPublicationFailureOutcome.PERMANENTLY_FAILED;
        }

        Duration backoffDelay = calculateBackoffDelay(retryDelay, maxRetryDelay, event.getAttemptCount());
        event.rescheduleAfterFailure(lockOwner, Instant.now().plus(backoffDelay), error);
        return OutboxPublicationFailureOutcome.RETRY_SCHEDULED;
    }

    static Duration calculateBackoffDelay(Duration baseDelay, Duration maxDelay, int attemptCount) {
        if (baseDelay.isZero() || maxDelay.isZero()) {
            return Duration.ZERO;
        }

        Duration effectiveBase = baseDelay.compareTo(maxDelay) > 0 ? maxDelay : baseDelay;
        int exponent = Math.max(0, attemptCount - 1);
        Duration delay = effectiveBase;

        for (int i = 0; i < exponent; i++) {
            if (delay.compareTo(maxDelay) >= 0) {
                return maxDelay;
            }
            delay = delay.multipliedBy(2);
        }

        return delay.compareTo(maxDelay) > 0 ? maxDelay : delay;
    }

    @Transactional(readOnly = true)
    public List<OutboxEventAdminResponse> listFailedEvents() {
        return outboxEventRepository.findByStatusOrderByCreatedAtDescIdDesc(OutboxEventStatus.FAILED)
                .stream()
                .map(OutboxEventAdminResponse::from)
                .toList();
    }

    @Transactional
    public OutboxEventAdminResponse requeueFailedEvent(Long outboxEventId) {
        OutboxEvent event = outboxEventRepository.findByIdForUpdate(outboxEventId)
                .orElseThrow(() -> new OutboxEventNotFoundException(outboxEventId));
        event.requeue(Instant.now());
        return OutboxEventAdminResponse.from(event);
    }

    @Transactional
    public int requeueAllFailedEvents() {
        Instant now = Instant.now();
        List<OutboxEvent> failedEvents = outboxEventRepository.findAllByStatusForUpdate(OutboxEventStatus.FAILED);
        failedEvents.forEach(event -> event.requeue(now));
        return failedEvents.size();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recoverStaleClaims(Duration claimTimeout, int batchSize) {
        if (claimTimeout == null || claimTimeout.isZero() || claimTimeout.isNegative()) {
            throw new IllegalArgumentException("Claim timeout must be positive");
        }

        if (batchSize < 1) {
            throw new IllegalArgumentException("Batch size must be positive");
        }

        Instant now = Instant.now();
        Instant staleBefore = now.minus(claimTimeout);

        List<OutboxEvent> staleEvents = outboxEventRepository.findStaleProcessingForUpdate(staleBefore, batchSize);
        staleEvents.forEach(event -> event.recoverStaleClaim(now));

        return staleEvents.size();
    }

    private OutboxEvent getForUpdate(Long outboxEventId) {
        return outboxEventRepository.findByIdForUpdate(outboxEventId)
                .orElseThrow(() -> new IllegalStateException("Outbox event was not found: " + outboxEventId));
    }
}