package com.fintrack.workerservice.notification.service;

import com.fintrack.workerservice.notification.entity.EmailDeliveryStatus;
import com.fintrack.workerservice.notification.entity.Notification;
import com.fintrack.workerservice.notification.entity.NotificationEmailDelivery;
import com.fintrack.workerservice.notification.mail.NotificationEmailSender;
import com.fintrack.workerservice.notification.model.NotificationType;
import com.fintrack.workerservice.notification.repository.NotificationEmailDeliveryRepository;
import com.fintrack.workerservice.notification.repository.NotificationRepository;
import com.fintrack.workerservice.user.entity.FintrackUser;
import com.fintrack.workerservice.user.repository.FintrackUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationEmailRelayServiceTest {

    @Mock
    private NotificationEmailDeliveryRepository deliveryRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private FintrackUserRepository userRepository;

    @Mock
    private NotificationEmailSender emailSender;

    @Test
    void processDueDeliveriesSendsEmailAndMarksSent() {
        NotificationEmailDelivery delivery = NotificationEmailDelivery.createPending(10L, 7L, Instant.now());
        Notification notification = mock(Notification.class);
        when(notification.getNotificationType()).thenReturn(NotificationType.EXCEEDED);
        when(notification.getMessage()).thenReturn("Groceries budget exceeded");

        FintrackUser user = mock(FintrackUser.class);
        when(user.isActive()).thenReturn(true);
        when(user.isEmailVerified()).thenReturn(true);
        when(user.getEmail()).thenReturn("ivan@example.com");

        when(deliveryRepository.findDuePendingForUpdate(any(), eq(20))).thenReturn(List.of(delivery));
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(notification));
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));

        NotificationEmailRelayService relayService = new NotificationEmailRelayService(
                deliveryRepository, notificationRepository, userRepository, emailSender,
                20, 8, Duration.ofSeconds(30), Duration.ofHours(1)
        );

        int sent = relayService.processDueDeliveries();

        assertThat(sent).isEqualTo(1);
        assertThat(delivery.getStatus()).isEqualTo(EmailDeliveryStatus.SENT);
        verify(emailSender).send("ivan@example.com", "FinTrack Budget Exceeded Alert", "Groceries budget exceeded");
    }

    @Test
    void processDueDeliveriesSchedulesRetryOnFailureAndMarksFailedAfterMaxAttempts() {
        NotificationEmailDelivery delivery = NotificationEmailDelivery.createPending(10L, 7L, Instant.now());
        Notification notification = mock(Notification.class);
        when(notification.getNotificationType()).thenReturn(NotificationType.WARNING);
        when(notification.getMessage()).thenReturn("Warning");

        FintrackUser user = mock(FintrackUser.class);
        when(user.isActive()).thenReturn(true);
        when(user.isEmailVerified()).thenReturn(true);
        when(user.getEmail()).thenReturn("ivan@example.com");

        when(deliveryRepository.findDuePendingForUpdate(any(), anyInt())).thenReturn(List.of(delivery));
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(notification));
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        doThrow(new RuntimeException("SMTP timeout")).when(emailSender).send(any(), any(), any());

        NotificationEmailRelayService relayService = new NotificationEmailRelayService(
                deliveryRepository, notificationRepository, userRepository, emailSender,
                20, 2, Duration.ofSeconds(30), Duration.ofHours(1)
        );

        relayService.processDueDeliveries();
        assertThat(delivery.getStatus()).isEqualTo(EmailDeliveryStatus.PENDING);
        assertThat(delivery.getAttemptCount()).isEqualTo(1);

        relayService.processDueDeliveries();
        assertThat(delivery.getStatus()).isEqualTo(EmailDeliveryStatus.FAILED);
        assertThat(delivery.getAttemptCount()).isEqualTo(2);
        assertThat(delivery.getLastError()).isEqualTo("SMTP timeout");
    }
}
