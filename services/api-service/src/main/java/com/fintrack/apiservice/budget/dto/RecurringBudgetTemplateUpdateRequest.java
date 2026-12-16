package com.fintrack.apiservice.budget.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.math.BigDecimal;
import java.time.YearMonth;

@Data
public class RecurringBudgetTemplateUpdateRequest {

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Digits(integer = 17, fraction = 2, message = "Amount must have at most 2 decimal places")
    private BigDecimal amount;

    @NotNull(message = "Warning threshold percentage is required")
    @Min(value = 1, message = "Warning threshold percentage must be between 1 and 100")
    @Max(value = 100, message = "Warning threshold percentage must be between 1 and 100")
    private Integer warningThresholdPercentage;

    private YearMonth endMonth;

    private boolean active = true;

    @NotNull(message = "Version is required")
    @PositiveOrZero(message = "Version cannot be negative")
    private Long version;
}
