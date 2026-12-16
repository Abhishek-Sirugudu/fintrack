package com.fintrack.apiservice.notification.controller;

import com.fintrack.apiservice.auth.dto.AuthenticatedUserPrincipal;
import com.fintrack.apiservice.auth.security.JwtService;
import com.fintrack.apiservice.auth.security.RestAccessDeniedHandler;
import com.fintrack.apiservice.auth.security.RestAuthenticationEntryPoint;
import com.fintrack.apiservice.auth.security.SecurityConfig;
import com.fintrack.apiservice.common.exception.GlobalExceptionHandler;
import com.fintrack.apiservice.notification.dto.NotificationPreferenceResponse;
import com.fintrack.apiservice.notification.service.NotificationPreferenceService;
import com.fintrack.apiservice.user.entity.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationPreferenceController.class)
@Import({
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class NotificationPreferenceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationPreferenceService preferenceService;

    @MockitoBean
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        when(jwtService.extractPrincipal("valid-token"))
                .thenReturn(new AuthenticatedUserPrincipal(7L, "ivan", Role.USER));
    }

    @Test
    void getPreferencesReturnsCurrentPreferences() throws Exception {
        when(preferenceService.getPreferences(7L))
                .thenReturn(new NotificationPreferenceResponse(true, false, true));

        mockMvc.perform(get("/api/v1/notifications/preferences")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailAlertsEnabled").value(true))
                .andExpect(jsonPath("$.emailOnWarning").value(false))
                .andExpect(jsonPath("$.emailOnExceeded").value(true));
    }

    @Test
    void updatePreferencesReturnsUpdatedPreferences() throws Exception {
        when(preferenceService.updatePreferences(eq(7L), any()))
                .thenReturn(new NotificationPreferenceResponse(false, false, false));

        mockMvc.perform(put("/api/v1/notifications/preferences")
                        .header("Authorization", "Bearer valid-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "emailAlertsEnabled": false,
                              "emailOnWarning": false,
                              "emailOnExceeded": false
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailAlertsEnabled").value(false));
    }
}
