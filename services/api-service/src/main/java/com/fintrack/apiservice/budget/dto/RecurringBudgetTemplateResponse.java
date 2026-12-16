package com.fintrack.apiservice.budget.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;

public record RecurringBudgetTemplateResponse(
        Long id,
        Long categoryId,
        String categoryName,
        BigDecimal amount,
        Integer warningThresholdPercentage,
        YearMonth startMonth,
        YearMonth endMonth,
        boolean active,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
