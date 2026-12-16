package com.fintrack.apiservice.transaction.controller;

import com.fintrack.apiservice.auth.dto.AuthenticatedUserPrincipal;
import com.fintrack.apiservice.transaction.dto.*;
import com.fintrack.apiservice.transaction.service.FinancialTransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static com.fintrack.apiservice.common.config.OpenApiConfig.BEARER_AUTH;

@RestController
@RequestMapping("/api/v1/transactions")
@Tag(name = "Transactions", description = "Create and manage the authenticated user's financial transactions")
@SecurityRequirement(name = BEARER_AUTH)
public class FinancialTransactionController {

    private final FinancialTransactionService transactionService;

    public FinancialTransactionController(FinancialTransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    @Operation(
            summary = "Create transaction",
            description = "Creates a manual transaction and immediately updates the associated account balance"
    )
    public ResponseEntity<FinancialTransactionResponse> createTransaction(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @RequestHeader("Idempotency-Key") @NotBlank(message = "Idempotency-Key header is required") @Size(max = 128, message = "Idempotency-Key must not exceed 128 characters") String idempotencyKey,
            @Valid @RequestBody FinancialTransactionCreateRequest request) {

        FinancialTransactionResponse response = transactionService.createTransaction(principal.getUserId(), request, idempotencyKey);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{transactionId}")
    @Operation(summary = "Get transaction", description = "Returns one financial transaction owned by the authenticated user")
    public ResponseEntity<FinancialTransactionResponse> getTransaction(@AuthenticationPrincipal AuthenticatedUserPrincipal principal,
                                                                       @PathVariable Long transactionId) {

        FinancialTransactionResponse response = transactionService.getTransaction(principal.getUserId(), transactionId);

        return ResponseEntity.ok(response);
    }

    @GetMapping
    @Operation(summary = "List transactions", description = "Returns the authenticated user's transactions using optional filters, pagination, and newest-first sorting")
    public ResponseEntity<FinancialTransactionPageResponse> getTransactions(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,

            @Valid
            @ModelAttribute
            FinancialTransactionFilterRequest filter
    ) {
        FinancialTransactionPageResponse response = transactionService.getTransactions(principal.getUserId(), filter);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/export")
    @Operation(summary = "Export transactions as CSV", description = "Exports filtered transactions as a formula-safe UTF-8 CSV file")
    public ResponseEntity<byte[]> exportTransactions(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @Valid @ModelAttribute FinancialTransactionFilterRequest filter
    ) {
        byte[] csvBytes = transactionService.exportTransactionsCsv(principal.getUserId(), filter);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"transactions.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvBytes);
    }

    @PostMapping("/transfers")
    @Operation(summary = "Create transfer", description = "Creates a linked transfer between two user accounts without affecting spending budgets or cash flow")
    public ResponseEntity<TransferCreateResponse> createTransfer(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @Valid @RequestBody TransferCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.createTransfer(principal.getUserId(), request));
    }

    @PutMapping("/{transactionId}/splits")
    @Operation(summary = "Split transaction", description = "Splits a transaction across multiple categories with exact sum validation")
    public ResponseEntity<FinancialTransactionResponse> updateSplits(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long transactionId,
            @Valid @RequestBody TransactionSplitsUpdateRequest request) {
        return ResponseEntity.ok(
                transactionService.updateSplits(principal.getUserId(), transactionId, request)
        );
    }

    @PatchMapping("/{transactionId}/category")
    @Operation(summary = "Override transaction category", description = "Manually assigns a category and prevents automatic categorization from overwriting it")
    public ResponseEntity<FinancialTransactionResponse> overrideCategory(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long transactionId,
            @Valid
            @RequestBody FinancialTransactionCategoryOverrideRequest request) {
        FinancialTransactionResponse response = transactionService.overrideCategory(principal.getUserId(), transactionId, request);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{transactionId}")
    @Operation(summary = "Update transaction", description = "Updates a financial transaction using optimistic locking, adjusts balances, and re-evaluates budgets")
    public ResponseEntity<FinancialTransactionResponse> updateTransaction(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long transactionId,
            @Valid @RequestBody FinancialTransactionUpdateRequest request) {
        FinancialTransactionResponse response = transactionService.updateTransaction(principal.getUserId(), transactionId, request);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{transactionId}")
    @Operation(summary = "Delete transaction", description = "Soft-deletes a financial transaction using optimistic locking, reverses its balance effect, and re-evaluates budgets")
    public ResponseEntity<Void> deleteTransaction(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long transactionId,
            @RequestParam @NotNull Long version) {
        transactionService.deleteTransaction(principal.getUserId(), transactionId, version);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{transactionId}/retry")
    @Operation(summary = "Retry failed transaction processing", description = "Requeues a failed transaction for automatic categorization and budget evaluation")
    public ResponseEntity<FinancialTransactionResponse> retryTransaction(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long transactionId) {
        return ResponseEntity.accepted().body(transactionService.retryTransaction(principal.getUserId(), transactionId));
    }
}