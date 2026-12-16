package com.fintrack.apiservice.budget.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;
import java.time.YearMonth;

@Data
public class RecurringBudgetTemplateCreateRequest {

    @NotNull(message = "Category ID is required")
    @Positive(message = "Category ID must be positive")
    private Long categoryId;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Digits(integer = 17, fraction = 2, message = "Amount must have at most 2 decimal places")
    private BigDecimal amount;

    @NotNull(message = "Warning threshold percentage is required")
    @Min(value = 1, message = "Warning threshold percentage must be between 1 and 100")
    @Max(value = 100, message = "Warning threshold percentage must be between 1 and 100")
    private Integer warningThresholdPercentage = 80;

    @NotNull(message = "Start month is required")
    private YearMonth startMonth;

    private YearMonth endMonth;
}
