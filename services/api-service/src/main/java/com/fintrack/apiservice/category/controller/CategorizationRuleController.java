package com.fintrack.apiservice.category.controller;

import com.fintrack.apiservice.category.dto.CategorizationRuleCreateRequest;
import com.fintrack.apiservice.category.dto.CategorizationRuleResponse;
import com.fintrack.apiservice.category.service.CategorizationRuleService;
import com.fintrack.apiservice.auth.dto.AuthenticatedUserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categorization-rules")
@Tag(
        name = "Categorization Rules",
        description = "Read and manage system and per-user merchant categorization rules"
)
public class CategorizationRuleController {

    private final CategorizationRuleService ruleService;

    public CategorizationRuleController(CategorizationRuleService ruleService) {
        this.ruleService = ruleService;
    }

    @GetMapping
    @Operation(summary = "List visible categorization rules")
    @ApiResponse(responseCode = "200", description = "Categorization rules returned successfully")
    public ResponseEntity<List<CategorizationRuleResponse>> getRules(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        return ResponseEntity.ok(ruleService.getRules(principal.getUserId()));
    }

    @PostMapping
    @Operation(summary = "Create a custom user categorization rule")
    @ApiResponse(responseCode = "201", description = "Categorization rule created successfully")
    public ResponseEntity<CategorizationRuleResponse> createRule(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @Valid @RequestBody CategorizationRuleCreateRequest request
    ) {
        CategorizationRuleResponse created = ruleService.createRule(principal.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{ruleId}")
    @Operation(summary = "Delete a custom user categorization rule")
    @ApiResponse(responseCode = "204", description = "Categorization rule deleted successfully")
    public ResponseEntity<Void> deleteRule(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long ruleId
    ) {
        ruleService.deleteRule(principal.getUserId(), ruleId);
        return ResponseEntity.noContent().build();
    }
}
