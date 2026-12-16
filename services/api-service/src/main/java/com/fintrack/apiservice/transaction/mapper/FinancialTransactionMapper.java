package com.fintrack.apiservice.transaction.mapper;

import com.fintrack.apiservice.category.entity.Category;
import com.fintrack.apiservice.transaction.dto.FinancialTransactionResponse;
import com.fintrack.apiservice.transaction.dto.FinancialTransactionSplitResponse;
import com.fintrack.apiservice.transaction.entity.FinancialTransaction;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class FinancialTransactionMapper {

    public FinancialTransactionResponse toResponse(FinancialTransaction transaction) {
        Category category = transaction.getCategory();

        Long categoryId = category == null ? null : category.getId();
        String categoryName = category == null ? null : category.getName();
        List<FinancialTransactionSplitResponse> splits = transaction.getSplits() == null
                ? List.of()
                : transaction.getSplits().stream()
                .map(split -> new FinancialTransactionSplitResponse(
                        split.getId(),
                        split.getCategory().getId(),
                        split.getCategory().getName(),
                        split.getAmount(),
                        split.getDescription()
                ))
                .toList();

        return new FinancialTransactionResponse(
                transaction.getId(),
                transaction.getAccount().getId(),
                transaction.getAccount().getName(),
                categoryId,
                categoryName,
                transaction.getTransactionType(),
                transaction.getAmount(),
                transaction.getMerchant(),
                transaction.getDescription(),
                transaction.getTransactionDate(),
                transaction.getProcessingStatus(),
                transaction.getSource(),
                transaction.isManualCategoryOverride(),
                transaction.isNeedsReview(),
                transaction.getFailureReason(),
                transaction.getVersion(),
                transaction.getCreatedAt(),
                transaction.getUpdatedAt(),
                transaction.getTransferGroupId(),
                transaction.getParentTransactionId(),
                splits
        );
    }
}