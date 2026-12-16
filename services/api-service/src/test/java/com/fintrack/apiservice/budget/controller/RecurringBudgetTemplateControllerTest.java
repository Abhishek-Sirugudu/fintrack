package com.fintrack.apiservice.budget.controller;

import com.fintrack.apiservice.auth.dto.AuthenticatedUserPrincipal;
import com.fintrack.apiservice.auth.security.JwtService;
import com.fintrack.apiservice.auth.security.RestAccessDeniedHandler;
import com.fintrack.apiservice.auth.security.RestAuthenticationEntryPoint;
import com.fintrack.apiservice.auth.security.SecurityConfig;
import com.fintrack.apiservice.budget.dto.RecurringBudgetTemplateResponse;
import com.fintrack.apiservice.budget.service.RecurringBudgetTemplateService;
import com.fintrack.apiservice.common.exception.GlobalExceptionHandler;
import com.fintrack.apiservice.user.entity.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RecurringBudgetTemplateController.class)
@Import({
        SecurityConfig.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class RecurringBudgetTemplateControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecurringBudgetTemplateService templateService;

    @MockitoBean
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        when(jwtService.extractPrincipal("valid-token"))
                .thenReturn(new AuthenticatedUserPrincipal(7L, "ivan", Role.USER));
    }

    @Test
    void listTemplatesReturnsTemplatesForAuthenticatedUser() throws Exception {
        when(templateService.listTemplates(7L)).thenReturn(List.of(
                new RecurringBudgetTemplateResponse(
                        11L, 2L, "Groceries", new BigDecimal("500.00"), 80,
                        YearMonth.of(2026, 12), null, true, 0L, Instant.now(), Instant.now()
                )
        ));

        mockMvc.perform(get("/api/v1/budget-templates")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].categoryName").value("Groceries"));
    }

    @Test
    void createTemplateReturnsCreated() throws Exception {
        when(templateService.createTemplate(eq(7L), any())).thenReturn(
                new RecurringBudgetTemplateResponse(
                        11L, 2L, "Groceries", new BigDecimal("500.00"), 80,
                        YearMonth.of(2026, 12), null, true, 0L, Instant.now(), Instant.now()
                )
        );

        mockMvc.perform(post("/api/v1/budget-templates")
                        .header("Authorization", "Bearer valid-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "categoryId": 2,
                              "amount": 500.00,
                              "warningThresholdPercentage": 80,
                              "startMonth": "2026-12"
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(11));
    }

    @Test
    void deleteTemplateReturnsNoContent() throws Exception {
        mockMvc.perform(delete("/api/v1/budget-templates/11?version=0")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isNoContent());

        verify(templateService).deleteTemplate(7L, 11L, 0L);
    }
}
