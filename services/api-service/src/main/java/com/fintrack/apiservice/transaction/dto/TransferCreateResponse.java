package com.fintrack.apiservice.transaction.dto;

import lombok.Getter;

import java.util.UUID;

@Getter
public class TransferCreateResponse {

    private final UUID transferGroupId;
    private final FinancialTransactionResponse sourceTransaction;
    private final FinancialTransactionResponse destinationTransaction;

    public TransferCreateResponse(
            UUID transferGroupId,
            FinancialTransactionResponse sourceTransaction,
            FinancialTransactionResponse destinationTransaction
    ) {
        this.transferGroupId = transferGroupId;
        this.sourceTransaction = sourceTransaction;
        this.destinationTransaction = destinationTransaction;
    }
}
