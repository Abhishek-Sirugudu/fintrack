package com.fintrack.apiservice.transaction.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fintrack.apiservice.transaction.entity.ProcessingStatus;
import com.fintrack.apiservice.transaction.entity.TransactionSource;
import com.fintrack.apiservice.transaction.entity.TransactionType;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Getter
public class FinancialTransactionResponse {

    private final Long id;

    private final Long accountId;

    private final String accountName;

    private final Long categoryId;

    private final String categoryName;

    private final TransactionType transactionType;

    private final BigDecimal amount;

    private final String merchant;

    private final String description;

    private final LocalDate transactionDate;

    private final ProcessingStatus processingStatus;

    private final TransactionSource source;

    private final boolean manualCategoryOverride;

    private final boolean needsReview;

    private final String failureReason;

    private final Long version;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final UUID transferGroupId;

    private final Long parentTransactionId;

    private final List<FinancialTransactionSplitResponse> splits;

    public FinancialTransactionResponse(
            Long id,
            Long accountId,
            String accountName,
            Long categoryId,
            String categoryName,
            TransactionType transactionType,
            BigDecimal amount,
            String merchant,
            String description,
            LocalDate transactionDate,
            ProcessingStatus processingStatus,
            TransactionSource source,
            boolean manualCategoryOverride,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(id, accountId, accountName, categoryId, categoryName, transactionType, amount,
                merchant, description, transactionDate, processingStatus, source,
                manualCategoryOverride, false, null, version, createdAt, updatedAt);
    }

    public FinancialTransactionResponse(
            Long id,
            Long accountId,
            String accountName,
            Long categoryId,
            String categoryName,
            TransactionType transactionType,
            BigDecimal amount,
            String merchant,
            String description,
            LocalDate transactionDate,
            ProcessingStatus processingStatus,
            TransactionSource source,
            boolean manualCategoryOverride,
            boolean needsReview,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(id, accountId, accountName, categoryId, categoryName, transactionType, amount,
                merchant, description, transactionDate, processingStatus, source,
                manualCategoryOverride, needsReview, null, version, createdAt, updatedAt);
    }

    public FinancialTransactionResponse(
            Long id,
            Long accountId,
            String accountName,
            Long categoryId,
            String categoryName,
            TransactionType transactionType,
            BigDecimal amount,
            String merchant,
            String description,
            LocalDate transactionDate,
            ProcessingStatus processingStatus,
            TransactionSource source,
            boolean manualCategoryOverride,
            boolean needsReview,
            String failureReason,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(id, accountId, accountName, categoryId, categoryName, transactionType, amount,
                merchant, description, transactionDate, processingStatus, source,
                manualCategoryOverride, needsReview, failureReason, version, createdAt, updatedAt,
                null, null, List.of());
    }

    @JsonCreator
    public FinancialTransactionResponse(
            @JsonProperty("id") Long id,
            @JsonProperty("accountId") Long accountId,
            @JsonProperty("accountName") String accountName,
            @JsonProperty("categoryId") Long categoryId,
            @JsonProperty("categoryName") String categoryName,
            @JsonProperty("transactionType") TransactionType transactionType,
            @JsonProperty("amount") BigDecimal amount,
            @JsonProperty("merchant") String merchant,
            @JsonProperty("description") String description,
            @JsonProperty("transactionDate") LocalDate transactionDate,
            @JsonProperty("processingStatus") ProcessingStatus processingStatus,
            @JsonProperty("source") TransactionSource source,
            @JsonProperty("manualCategoryOverride") boolean manualCategoryOverride,
            @JsonProperty("needsReview") boolean needsReview,
            @JsonProperty("failureReason") String failureReason,
            @JsonProperty("version") Long version,
            @JsonProperty("createdAt") Instant createdAt,
            @JsonProperty("updatedAt") Instant updatedAt,
            @JsonProperty("transferGroupId") UUID transferGroupId,
            @JsonProperty("parentTransactionId") Long parentTransactionId,
            @JsonProperty("splits") List<FinancialTransactionSplitResponse> splits
    ) {
        this.id = id;
        this.accountId = accountId;
        this.accountName = accountName;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.transactionType = transactionType;
        this.amount = amount;
        this.merchant = merchant;
        this.description = description;
        this.transactionDate = transactionDate;
        this.processingStatus = processingStatus;
        this.source = source;
        this.manualCategoryOverride = manualCategoryOverride;
        this.needsReview = needsReview;
        this.failureReason = failureReason;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.transferGroupId = transferGroupId;
        this.parentTransactionId = parentTransactionId;
        this.splits = splits != null ? splits : List.of();
    }
}