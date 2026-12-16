package com.fintrack.apiservice.transaction.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class TransactionSplitsUpdateRequest {

    @NotNull(message = "Transaction version is required")
    private Long version;

    @NotEmpty(message = "At least one split item is required")
    @Valid
    private List<TransactionSplitItemRequest> splits;
}
