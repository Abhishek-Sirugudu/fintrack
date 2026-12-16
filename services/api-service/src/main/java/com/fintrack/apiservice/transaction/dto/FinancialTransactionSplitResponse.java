package com.fintrack.apiservice.transaction.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
public class FinancialTransactionSplitResponse {

    private final Long id;
    private final Long categoryId;
    private final String categoryName;
    private final BigDecimal amount;
    private final String description;

    @JsonCreator
    public FinancialTransactionSplitResponse(
            @JsonProperty("id") Long id,
            @JsonProperty("categoryId") Long categoryId,
            @JsonProperty("categoryName") String categoryName,
            @JsonProperty("amount") BigDecimal amount,
            @JsonProperty("description") String description
    ) {
        this.id = id;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.amount = amount;
        this.description = description;
    }
}
