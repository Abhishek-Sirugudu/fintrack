package com.fintrack.apiservice.transaction.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class TransactionSplitItemRequest {

    @NotNull(message = "Category ID is required")
    @Positive(message = "Category ID must be positive")
    private Long categoryId;

    @NotNull(message = "Split amount is required")
    @DecimalMin(value = "0.01", message = "Split amount must be at least 0.01")
    @Digits(integer = 17, fraction = 2, message = "Split amount must have at most 17 integer digits and 2 decimal places")
    private BigDecimal amount;

    @Size(max = 500, message = "Split description must not exceed 500 characters")
    private String description;
}
