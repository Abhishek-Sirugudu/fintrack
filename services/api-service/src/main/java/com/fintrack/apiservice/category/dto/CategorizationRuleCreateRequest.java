package com.fintrack.apiservice.category.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategorizationRuleCreateRequest {

    @NotBlank(message = "Merchant pattern is required")
    @Size(max = 100, message = "Merchant pattern must not exceed 100 characters")
    private String merchantPattern;

    @NotNull(message = "Category ID is required")
    @Positive(message = "Category ID must be positive")
    private Long categoryId;

    @Min(value = 1, message = "Priority must be positive")
    private int priority = 10;
}
