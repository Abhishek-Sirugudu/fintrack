package com.fintrack.apiservice.budget.controller;

import com.fintrack.apiservice.auth.dto.AuthenticatedUserPrincipal;
import com.fintrack.apiservice.budget.dto.RecurringBudgetTemplateCreateRequest;
import com.fintrack.apiservice.budget.dto.RecurringBudgetTemplateResponse;
import com.fintrack.apiservice.budget.dto.RecurringBudgetTemplateUpdateRequest;
import com.fintrack.apiservice.budget.service.RecurringBudgetTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.fintrack.apiservice.common.config.OpenApiConfig.BEARER_AUTH;

@RestController
@RequestMapping("/api/v1/budget-templates")
@Tag(name = "Recurring Budget Templates", description = "Create and manage recurring monthly budget templates")
@SecurityRequirement(name = BEARER_AUTH)
public class RecurringBudgetTemplateController {

    private final RecurringBudgetTemplateService templateService;

    public RecurringBudgetTemplateController(RecurringBudgetTemplateService templateService) {
        this.templateService = templateService;
    }

    @GetMapping
    @Operation(summary = "List recurring budget templates")
    public ResponseEntity<List<RecurringBudgetTemplateResponse>> listTemplates(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        return ResponseEntity.ok(templateService.listTemplates(principal.getUserId()));
    }

    @PostMapping
    @Operation(summary = "Create recurring budget template")
    public ResponseEntity<RecurringBudgetTemplateResponse> createTemplate(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @Valid @RequestBody RecurringBudgetTemplateCreateRequest request
    ) {
        RecurringBudgetTemplateResponse created = templateService.createTemplate(principal.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{templateId}")
    @Operation(summary = "Update recurring budget template")
    public ResponseEntity<RecurringBudgetTemplateResponse> updateTemplate(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long templateId,
            @Valid @RequestBody RecurringBudgetTemplateUpdateRequest request
    ) {
        return ResponseEntity.ok(templateService.updateTemplate(principal.getUserId(), templateId, request));
    }

    @DeleteMapping("/{templateId}")
    @Operation(summary = "Delete recurring budget template")
    public ResponseEntity<Void> deleteTemplate(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long templateId,
            @RequestParam @PositiveOrZero(message = "Version cannot be negative") Long version
    ) {
        templateService.deleteTemplate(principal.getUserId(), templateId, version);
        return ResponseEntity.noContent().build();
    }
}
