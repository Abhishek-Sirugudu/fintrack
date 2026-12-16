package com.fintrack.apiservice.transactionimport.dto;

import java.util.List;

public record TransactionImportPageResponse(
        List<TransactionImportResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
}
