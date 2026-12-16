package com.fintrack.workerservice.notification.entity;

import com.fintrack.workerservice.notification.model.NotificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "notification_preference")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationPreference {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "email_alerts_enabled", nullable = false, updatable = false)
    private boolean emailAlertsEnabled;

    @Column(name = "email_on_warning", nullable = false, updatable = false)
    private boolean emailOnWarning;

    @Column(name = "email_on_exceeded", nullable = false, updatable = false)
    private boolean emailOnExceeded;

    public boolean shouldEmail(NotificationType type) {
        if (!emailAlertsEnabled) {
            return false;
        }
        return switch (type) {
            case WARNING -> emailOnWarning;
            case EXCEEDED -> emailOnExceeded;
        };
    }
}
