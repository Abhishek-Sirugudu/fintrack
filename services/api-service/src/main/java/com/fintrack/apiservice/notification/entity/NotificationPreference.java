package com.fintrack.apiservice.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "notification_preference")
@Getter
@NoArgsConstructor
public class NotificationPreference {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "email_alerts_enabled", nullable = false)
    private boolean emailAlertsEnabled = true;

    @Column(name = "email_on_warning", nullable = false)
    private boolean emailOnWarning = true;

    @Column(name = "email_on_exceeded", nullable = false)
    private boolean emailOnExceeded = true;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public static NotificationPreference defaultFor(Long userId) {
        NotificationPreference preference = new NotificationPreference();
        preference.userId = userId;
        preference.emailAlertsEnabled = true;
        preference.emailOnWarning = true;
        preference.emailOnExceeded = true;
        preference.updatedAt = Instant.now();
        return preference;
    }

    public void update(boolean emailAlertsEnabled, boolean emailOnWarning, boolean emailOnExceeded) {
        this.emailAlertsEnabled = emailAlertsEnabled;
        this.emailOnWarning = emailOnWarning;
        this.emailOnExceeded = emailOnExceeded;
        this.updatedAt = Instant.now();
    }
}
