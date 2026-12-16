package com.fintrack.apiservice.notification.dto;

public record NotificationPreferenceResponse(
        boolean emailAlertsEnabled,
        boolean emailOnWarning,
        boolean emailOnExceeded
) {
}
