package com.fintrack.workerservice.notification.service;

import com.fintrack.workerservice.notification.entity.Notification;
import com.fintrack.workerservice.notification.entity.NotificationEmailDelivery;
import com.fintrack.workerservice.notification.mail.NotificationEmailSender;
import com.fintrack.workerservice.notification.model.NotificationType;
import com.fintrack.workerservice.notification.repository.NotificationEmailDeliveryRepository;
import com.fintrack.workerservice.notification.repository.NotificationRepository;
import com.fintrack.workerservice.user.entity.FintrackUser;
import com.fintrack.workerservice.user.repository.FintrackUserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Slf4j
@Service
public class NotificationEmailRelayService {

    private final NotificationEmailDeliveryRepository deliveryRepository;
    private final NotificationRepository notificationRepository;
    private final FintrackUserRepository userRepository;
    private final NotificationEmailSender emailSender;
    private final int batchSize;
    private final int maxAttempts;
    private final Duration baseRetryDelay;
    private final Duration maxRetryDelay;

    public NotificationEmailRelayService(
            NotificationEmailDeliveryRepository deliveryRepository,
            NotificationRepository notificationRepository,
            FintrackUserRepository userRepository,
            NotificationEmailSender emailSender,
            @Value("${fintrack.notification.email.batch-size:20}") int batchSize,
            @Value("${fintrack.notification.email.max-attempts:8}") int maxAttempts,
            @Value("${fintrack.notification.email.retry-delay:30s}") Duration baseRetryDelay,
            @Value("${fintrack.notification.email.max-retry-delay:1h}") Duration maxRetryDelay
    ) {
        this.deliveryRepository = deliveryRepository;
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.emailSender = emailSender;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
        this.baseRetryDelay = baseRetryDelay;
        this.maxRetryDelay = maxRetryDelay;
    }

    @Scheduled(fixedDelayString = "${fintrack.notification.email.poll-delay:15s}")
    @Transactional
    public int processDueDeliveries() {
        Instant now = Instant.now();
        List<NotificationEmailDelivery> dueDeliveries = deliveryRepository.findDuePendingForUpdate(now, batchSize);
        int sentCount = 0;

        for (NotificationEmailDelivery delivery : dueDeliveries) {
            try {
                Notification notification = notificationRepository.findById(delivery.getNotificationId())
                        .orElseThrow(() -> new IllegalStateException("Notification missing: " + delivery.getNotificationId()));
                FintrackUser user = userRepository.findById(delivery.getUserId())
                        .orElseThrow(() -> new IllegalStateException("User missing: " + delivery.getUserId()));

                if (!user.isActive() || !user.isEmailVerified()) {
                    delivery.markSent(now);
                    continue;
                }

                String subject = notification.getNotificationType() == NotificationType.EXCEEDED
                        ? "FinTrack Budget Exceeded Alert"
                        : "FinTrack Budget Warning Alert";
                emailSender.send(user.getEmail(), subject, notification.getMessage());
                delivery.markSent(now);
                sentCount++;
            } catch (RuntimeException exception) {
                log.warn("Failed to deliver budget alert email for deliveryId={}", delivery.getId(), exception);
                delivery.recordFailure(exception.getMessage(), now, maxAttempts, baseRetryDelay, maxRetryDelay);
            }
        }

        return sentCount;
    }
}
