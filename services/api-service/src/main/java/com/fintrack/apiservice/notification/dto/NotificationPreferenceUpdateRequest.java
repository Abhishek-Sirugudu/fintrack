package com.fintrack.apiservice.notification.dto;

import lombok.Data;

@Data
public class NotificationPreferenceUpdateRequest {
    private boolean emailAlertsEnabled = true;
    private boolean emailOnWarning = true;
    private boolean emailOnExceeded = true;
}
