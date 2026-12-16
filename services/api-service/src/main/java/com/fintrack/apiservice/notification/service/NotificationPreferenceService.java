package com.fintrack.apiservice.notification.service;

import com.fintrack.apiservice.notification.dto.NotificationPreferenceResponse;
import com.fintrack.apiservice.notification.dto.NotificationPreferenceUpdateRequest;
import com.fintrack.apiservice.notification.entity.NotificationPreference;
import com.fintrack.apiservice.notification.repository.NotificationPreferenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class NotificationPreferenceService {

    private final NotificationPreferenceRepository preferenceRepository;

    public NotificationPreferenceService(NotificationPreferenceRepository preferenceRepository) {
        this.preferenceRepository = preferenceRepository;
    }

    public NotificationPreferenceResponse getPreferences(Long userId) {
        NotificationPreference preference = preferenceRepository.findById(userId)
                .orElseGet(() -> NotificationPreference.defaultFor(userId));
        return toResponse(preference);
    }

    @Transactional
    public NotificationPreferenceResponse updatePreferences(
            Long userId,
            NotificationPreferenceUpdateRequest request
    ) {
        NotificationPreference preference = preferenceRepository.findById(userId)
                .orElseGet(() -> NotificationPreference.defaultFor(userId));
        preference.update(
                request.isEmailAlertsEnabled(),
                request.isEmailOnWarning(),
                request.isEmailOnExceeded()
        );
        NotificationPreference saved = preferenceRepository.save(preference);
        return toResponse(saved);
    }

    private NotificationPreferenceResponse toResponse(NotificationPreference preference) {
        return new NotificationPreferenceResponse(
                preference.isEmailAlertsEnabled(),
                preference.isEmailOnWarning(),
                preference.isEmailOnExceeded()
        );
    }
}
