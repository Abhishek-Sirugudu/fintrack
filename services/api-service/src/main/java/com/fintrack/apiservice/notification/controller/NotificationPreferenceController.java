package com.fintrack.apiservice.notification.controller;

import com.fintrack.apiservice.auth.dto.AuthenticatedUserPrincipal;
import com.fintrack.apiservice.notification.dto.NotificationPreferenceResponse;
import com.fintrack.apiservice.notification.dto.NotificationPreferenceUpdateRequest;
import com.fintrack.apiservice.notification.service.NotificationPreferenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static com.fintrack.apiservice.common.config.OpenApiConfig.BEARER_AUTH;

@RestController
@RequestMapping("/api/v1/notifications/preferences")
@Tag(name = "Notification Preferences", description = "Manage budget alert email preferences")
@SecurityRequirement(name = BEARER_AUTH)
public class NotificationPreferenceController {

    private final NotificationPreferenceService preferenceService;

    public NotificationPreferenceController(NotificationPreferenceService preferenceService) {
        this.preferenceService = preferenceService;
    }

    @GetMapping
    @Operation(summary = "Get notification email preferences")
    public ResponseEntity<NotificationPreferenceResponse> getPreferences(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        return ResponseEntity.ok(preferenceService.getPreferences(principal.getUserId()));
    }

    @PutMapping
    @Operation(summary = "Update notification email preferences")
    public ResponseEntity<NotificationPreferenceResponse> updatePreferences(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @Valid @RequestBody NotificationPreferenceUpdateRequest request
    ) {
        return ResponseEntity.ok(preferenceService.updatePreferences(principal.getUserId(), request));
    }
}
