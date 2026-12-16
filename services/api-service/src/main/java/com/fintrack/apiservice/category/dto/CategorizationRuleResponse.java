package com.fintrack.apiservice.category.dto;

public record CategorizationRuleResponse(
        Long id,
        String merchantPattern,
        Long categoryId,
        String categoryName,
        int priority,
        boolean active,
        boolean systemRule
) {
}
