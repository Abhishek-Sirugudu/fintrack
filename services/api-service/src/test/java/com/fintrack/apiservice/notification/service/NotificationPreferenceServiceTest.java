package com.fintrack.apiservice.notification.service;

import com.fintrack.apiservice.notification.dto.NotificationPreferenceResponse;
import com.fintrack.apiservice.notification.dto.NotificationPreferenceUpdateRequest;
import com.fintrack.apiservice.notification.entity.NotificationPreference;
import com.fintrack.apiservice.notification.repository.NotificationPreferenceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationPreferenceServiceTest {

    @Mock
    private NotificationPreferenceRepository preferenceRepository;

    @InjectMocks
    private NotificationPreferenceService service;

    @Test
    void getPreferencesReturnsDefaultsWhenRowDoesNotExist() {
        when(preferenceRepository.findById(7L)).thenReturn(Optional.empty());

        NotificationPreferenceResponse response = service.getPreferences(7L);

        assertThat(response.emailAlertsEnabled()).isTrue();
        assertThat(response.emailOnWarning()).isTrue();
        assertThat(response.emailOnExceeded()).isTrue();
    }

    @Test
    void updatePreferencesPersistsUserChoices() {
        when(preferenceRepository.findById(7L)).thenReturn(Optional.empty());
        when(preferenceRepository.save(any(NotificationPreference.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        NotificationPreferenceUpdateRequest request = new NotificationPreferenceUpdateRequest();
        request.setEmailAlertsEnabled(true);
        request.setEmailOnWarning(false);
        request.setEmailOnExceeded(true);

        NotificationPreferenceResponse response = service.updatePreferences(7L, request);

        assertThat(response.emailAlertsEnabled()).isTrue();
        assertThat(response.emailOnWarning()).isFalse();
        assertThat(response.emailOnExceeded()).isTrue();
    }
}
