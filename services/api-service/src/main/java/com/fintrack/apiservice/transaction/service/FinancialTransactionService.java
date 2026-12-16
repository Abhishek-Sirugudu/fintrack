package com.fintrack.apiservice.transaction.service;

import com.fintrack.apiservice.account.entity.AccountStatus;
import com.fintrack.apiservice.account.entity.FinancialAccount;
import com.fintrack.apiservice.account.exception.FinancialAccountClosedException;
import com.fintrack.apiservice.account.exception.FinancialAccountNotFoundException;
import com.fintrack.apiservice.account.repository.FinancialAccountRepository;
import com.fintrack.apiservice.category.entity.Category;
import com.fintrack.apiservice.category.exception.CategoryNotFoundException;
import com.fintrack.apiservice.category.repository.CategoryRepository;
import com.fintrack.apiservice.outbox.service.OutboxEventWriter;
import com.fintrack.apiservice.transaction.dto.*;
import com.fintrack.apiservice.transaction.entity.FinancialTransaction;
import com.fintrack.apiservice.transaction.entity.FinancialTransactionAudit;
import com.fintrack.apiservice.transaction.entity.FinancialTransactionSplit;
import com.fintrack.apiservice.transaction.entity.ProcessingStatus;
import com.fintrack.apiservice.transaction.entity.TransactionIdempotencyKey;
import com.fintrack.apiservice.transaction.entity.TransactionType;
import com.fintrack.apiservice.transaction.exception.FinancialTransactionNotFoundException;
import com.fintrack.apiservice.transaction.exception.FinancialTransactionVersionConflictException;
import com.fintrack.apiservice.transaction.exception.IdempotencyKeyConflictException;
import com.fintrack.apiservice.transaction.mapper.FinancialTransactionMapper;
import com.fintrack.apiservice.transaction.repository.FinancialTransactionAuditRepository;
import com.fintrack.apiservice.transaction.repository.FinancialTransactionRepository;
import com.fintrack.apiservice.transaction.repository.FinancialTransactionSpecifications;
import com.fintrack.apiservice.transaction.repository.TransactionIdempotencyKeyRepository;
import com.fintrack.eventcontracts.TransactionProcessingReason;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class FinancialTransactionService {

    private final FinancialTransactionRepository transactionRepository;
    private final FinancialTransactionAuditRepository auditRepository;
    private final TransactionIdempotencyKeyRepository idempotencyKeyRepository;
    private final FinancialAccountRepository accountRepository;
    private final FinancialTransactionMapper transactionMapper;
    private final CategoryRepository categoryRepository;
    private final OutboxEventWriter outboxEventWriter;
    private final JsonMapper jsonMapper;
    private final FinancialTransactionCsvExportBuilder csvExportBuilder = new FinancialTransactionCsvExportBuilder();

    public FinancialTransactionService(FinancialTransactionRepository transactionRepository,
                                       FinancialTransactionAuditRepository auditRepository,
                                       TransactionIdempotencyKeyRepository idempotencyKeyRepository,
                                       FinancialAccountRepository accountRepository,
                                       FinancialTransactionMapper transactionMapper,
                                       CategoryRepository categoryRepository,
                                       OutboxEventWriter outboxEventWriter,
                                       JsonMapper jsonMapper) {
        this.transactionRepository = transactionRepository;
        this.auditRepository = auditRepository;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.accountRepository = accountRepository;
        this.transactionMapper = transactionMapper;
        this.categoryRepository = categoryRepository;
        this.outboxEventWriter = outboxEventWriter;
        this.jsonMapper = jsonMapper;
    }

    @Transactional
    public FinancialTransactionResponse createTransaction(Long userId, FinancialTransactionCreateRequest request) {
        return executeCreateTransaction(userId, request);
    }

    @Transactional
    public FinancialTransactionResponse createTransaction(Long userId, FinancialTransactionCreateRequest request, String idempotencyKey) {
        String normalizedKey = idempotencyKey.strip();
        String requestHash = hashCreateRequest(request);

        Optional<TransactionIdempotencyKey> existing = idempotencyKeyRepository
                .findByUserIdAndIdempotencyKey(userId, normalizedKey);

        if (existing.isPresent()) {
            TransactionIdempotencyKey record = existing.get();
            if (!record.getRequestHash().equals(requestHash)) {
                throw new IdempotencyKeyConflictException();
            }

            return jsonMapper.convertValue(record.getResponseBody(), FinancialTransactionResponse.class);
        }

        FinancialTransactionResponse response = executeCreateTransaction(userId, request);
        Map<String, Object> responseBody = jsonMapper.convertValue(response, new TypeReference<Map<String, Object>>() {});
        idempotencyKeyRepository.save(TransactionIdempotencyKey.create(
                userId,
                normalizedKey,
                requestHash,
                HttpStatus.CREATED.value(),
                responseBody
        ));

        return response;
    }

    private FinancialTransactionResponse executeCreateTransaction(Long userId, FinancialTransactionCreateRequest request) {
        if (request.getTransactionType() == TransactionType.TRANSFER) {
            throw new IllegalArgumentException("Use /api/v1/transactions/transfers to create a transfer");
        }
        if (request.getParentTransactionId() != null && request.getTransactionType() != TransactionType.REFUND) {
            throw new IllegalArgumentException("Parent transaction ID is only supported for refunds");
        }

        FinancialAccount account = lockOpenAccount(request.getAccountId(), userId);

        Category initialCategory = null;
        if (request.getParentTransactionId() != null) {
            FinancialTransaction parent = transactionRepository
                    .findByIdAndAccountUserIdAndDeletedAtIsNull(request.getParentTransactionId(), userId)
                    .orElseThrow(FinancialTransactionNotFoundException::new);
            if (parent.getTransactionType() != TransactionType.EXPENSE) {
                throw new IllegalArgumentException("Refund parent transaction must be an expense");
            }
            initialCategory = parent.getCategory();
        }

        FinancialTransaction transaction = FinancialTransaction.createManual(
                account,
                request.getTransactionType(),
                request.getAmount(),
                normalizeOptionalText(request.getMerchant()),
                normalizeOptionalText(request.getDescription()),
                request.getTransactionDate(),
                request.getParentTransactionId(),
                initialCategory
        );

        applyBalanceChange(account, request.getTransactionType(), request.getAmount());

        FinancialTransaction savedTransaction = transactionRepository.save(transaction);

        outboxEventWriter.writeTransactionProcessingRequested(
                transaction.getId(),
                userId,
                TransactionProcessingReason.CREATED
        );

        return transactionMapper.toResponse(savedTransaction);
    }

    private String hashCreateRequest(FinancialTransactionCreateRequest request) {
        String canonicalPayload = String.join("|",
                String.valueOf(request.getAccountId()),
                String.valueOf(request.getTransactionType()),
                request.getAmount() != null ? request.getAmount().stripTrailingZeros().toPlainString() : "",
                Objects.toString(normalizeOptionalText(request.getMerchant()), ""),
                Objects.toString(normalizeOptionalText(request.getDescription()), ""),
                String.valueOf(request.getTransactionDate())
        );

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonicalPayload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable", exception);
        }
    }

    @Transactional
    public FinancialTransactionResponse updateTransaction(Long userId, Long transactionId, FinancialTransactionUpdateRequest request) {
        FinancialTransaction transaction = transactionRepository.findByIdAndAccountUserIdAndDeletedAtIsNull(transactionId, userId)
                .orElseThrow(FinancialTransactionNotFoundException::new);

        if (transaction.isTransfer() || request.getTransactionType() == TransactionType.TRANSFER) {
            throw new IllegalArgumentException("Transfers cannot be edited directly; delete and recreate the transfer");
        }
        if (!transaction.getSplits().isEmpty() && request.getAmount().compareTo(transaction.getAmount()) != 0) {
            throw new IllegalArgumentException("Update splits before changing the transaction amount");
        }

        if (!Objects.equals(request.getVersion(), transaction.getVersion())) {
            throw new FinancialTransactionVersionConflictException();
        }

        Long oldAccountId = transaction.getAccount().getId();
        Long newAccountId = request.getAccountId();
        FinancialAccount oldAccount;
        FinancialAccount newAccount;

        if (Objects.equals(oldAccountId, newAccountId)) {
            oldAccount = lockOpenAccount(oldAccountId, userId);
            newAccount = oldAccount;
        } else if (oldAccountId < newAccountId) {
            oldAccount = lockOpenAccount(oldAccountId, userId);
            newAccount = lockOpenAccount(newAccountId, userId);
        } else {
            newAccount = lockOpenAccount(newAccountId, userId);
            oldAccount = lockOpenAccount(oldAccountId, userId);
        }

        Long oldCategoryId = transaction.getCategory() != null ? transaction.getCategory().getId() : null;
        TransactionType oldType = transaction.getTransactionType();
        BigDecimal oldAmount = transaction.getAmount();
        String oldMerchant = transaction.getMerchant();
        String oldDescription = transaction.getDescription();
        LocalDate oldDate = transaction.getTransactionDate();

        String newMerchant = normalizeOptionalText(request.getMerchant());
        String newDescription = normalizeOptionalText(request.getDescription());

        reverseBalanceChange(oldAccount, oldType, oldAmount);
        applyBalanceChange(newAccount, request.getTransactionType(), request.getAmount());

        transaction.updateDetails(
                newAccount,
                request.getTransactionType(),
                request.getAmount(),
                newMerchant,
                newDescription,
                request.getTransactionDate()
        );

        auditRepository.save(FinancialTransactionAudit.forUpdate(
                transaction.getId(),
                userId,
                oldAccountId,
                newAccountId,
                oldCategoryId,
                oldCategoryId,
                oldType,
                request.getTransactionType(),
                oldAmount,
                request.getAmount(),
                oldMerchant,
                newMerchant,
                oldDescription,
                newDescription,
                oldDate,
                request.getTransactionDate()
        ));

        transactionRepository.flush();

        outboxEventWriter.writeTransactionProcessingRequested(
                transaction.getId(),
                userId,
                TransactionProcessingReason.UPDATED,
                oldCategoryId,
                request.getTransactionDate(),
                oldCategoryId,
                oldDate
        );

        return transactionMapper.toResponse(transaction);
    }

    @Transactional
    public void deleteTransaction(Long userId, Long transactionId, Long version) {
        FinancialTransaction transaction = transactionRepository.findByIdAndAccountUserIdAndDeletedAtIsNull(transactionId, userId)
                .orElseThrow(FinancialTransactionNotFoundException::new);

        if (!Objects.equals(version, transaction.getVersion())) {
            throw new FinancialTransactionVersionConflictException();
        }

        if (transaction.isTransfer()) {
            deleteTransferGroup(userId, transaction);
            return;
        }

        FinancialAccount account = lockOpenAccount(transaction.getAccount().getId(), userId);
        reverseBalanceChange(account, transaction.getTransactionType(), transaction.getAmount());

        Long categoryId = transaction.getCategory() != null ? transaction.getCategory().getId() : null;
        LocalDate transactionDate = transaction.getTransactionDate();
        Set<Long> splitCategoryIds = new LinkedHashSet<>();
        for (FinancialTransactionSplit split : transaction.getSplits()) {
            splitCategoryIds.add(split.getCategory().getId());
        }

        transaction.softDelete(Instant.now());
        auditRepository.save(FinancialTransactionAudit.forDelete(transaction, userId));
        transactionRepository.flush();

        if (transaction.getTransactionType() == TransactionType.EXPENSE
                || transaction.getTransactionType() == TransactionType.REFUND) {
            if (!splitCategoryIds.isEmpty()) {
                for (Long splitCategoryId : splitCategoryIds) {
                    outboxEventWriter.writeTransactionProcessingRequested(
                            transaction.getId(),
                            userId,
                            TransactionProcessingReason.DELETED,
                            splitCategoryId,
                            transactionDate,
                            null,
                            null
                    );
                }
            } else if (categoryId != null) {
                outboxEventWriter.writeTransactionProcessingRequested(
                        transaction.getId(),
                        userId,
                        TransactionProcessingReason.DELETED,
                        categoryId,
                        transactionDate,
                        null,
                        null
                );
            }
        }
    }

    private void deleteTransferGroup(Long userId, FinancialTransaction clickedLeg) {
        List<FinancialTransaction> legs = clickedLeg.getTransferGroupId() != null
                ? transactionRepository.findAllByTransferGroupIdAndAccountUserIdAndDeletedAtIsNull(clickedLeg.getTransferGroupId(), userId)
                : List.of(clickedLeg);

        List<Long> sortedAccountIds = legs.stream()
                .map(leg -> leg.getAccount().getId())
                .distinct()
                .sorted()
                .toList();

        Map<Long, FinancialAccount> lockedAccounts = new java.util.HashMap<>();
        for (Long accountId : sortedAccountIds) {
            lockedAccounts.put(accountId, lockOpenAccount(accountId, userId));
        }

        Instant now = Instant.now();
        for (FinancialTransaction leg : legs) {
            FinancialAccount account = lockedAccounts.get(leg.getAccount().getId());
            if (leg.getParentTransactionId() == null) {
                account.credit(leg.getAmount());
            } else {
                account.debit(leg.getAmount());
            }
            leg.softDelete(now);
            auditRepository.save(FinancialTransactionAudit.forDelete(leg, userId));
        }
        transactionRepository.flush();
    }

    @Transactional
    public TransferCreateResponse createTransfer(Long userId, TransferCreateRequest request) {
        if (Objects.equals(request.getSourceAccountId(), request.getDestinationAccountId())) {
            throw new IllegalArgumentException("Source and destination accounts must be different");
        }

        FinancialAccount sourceAccount;
        FinancialAccount destinationAccount;
        if (request.getSourceAccountId() < request.getDestinationAccountId()) {
            sourceAccount = lockOpenAccount(request.getSourceAccountId(), userId);
            destinationAccount = lockOpenAccount(request.getDestinationAccountId(), userId);
        } else {
            destinationAccount = lockOpenAccount(request.getDestinationAccountId(), userId);
            sourceAccount = lockOpenAccount(request.getSourceAccountId(), userId);
        }

        sourceAccount.debit(request.getAmount());
        destinationAccount.credit(request.getAmount());

        UUID transferGroupId = UUID.randomUUID();
        String description = normalizeOptionalText(request.getDescription());

        FinancialTransaction sourceLeg = FinancialTransaction.createTransferLeg(
                sourceAccount,
                request.getAmount(),
                "Transfer to " + destinationAccount.getName(),
                description,
                request.getTransactionDate(),
                transferGroupId
        );
        FinancialTransaction savedSource = transactionRepository.saveAndFlush(sourceLeg);

        FinancialTransaction destinationLeg = FinancialTransaction.createTransferLeg(
                destinationAccount,
                request.getAmount(),
                "Transfer from " + sourceAccount.getName(),
                description,
                request.getTransactionDate(),
                transferGroupId
        );
        destinationLeg.linkTransferSourceLeg(savedSource.getId());
        FinancialTransaction savedDestination = transactionRepository.saveAndFlush(destinationLeg);

        return new TransferCreateResponse(
                transferGroupId,
                transactionMapper.toResponse(savedSource),
                transactionMapper.toResponse(savedDestination)
        );
    }

    @Transactional
    public FinancialTransactionResponse updateSplits(Long userId, Long transactionId, TransactionSplitsUpdateRequest request) {
        FinancialTransaction transaction = transactionRepository.findByIdAndAccountUserIdAndDeletedAtIsNull(transactionId, userId)
                .orElseThrow(FinancialTransactionNotFoundException::new);

        if (transaction.isTransfer()) {
            throw new IllegalArgumentException("Transfers cannot be split");
        }
        if (!Objects.equals(request.getVersion(), transaction.getVersion())) {
            throw new FinancialTransactionVersionConflictException();
        }

        BigDecimal splitTotal = request.getSplits().stream()
                .map(TransactionSplitItemRequest::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (splitTotal.compareTo(transaction.getAmount()) != 0) {
            throw new IllegalArgumentException("Split amounts must sum to the transaction amount");
        }

        Set<Long> affectedCategoryIds = new LinkedHashSet<>();
        if (transaction.getSplits().isEmpty()) {
            if (transaction.getCategory() != null) {
                affectedCategoryIds.add(transaction.getCategory().getId());
            }
        } else {
            for (FinancialTransactionSplit existing : transaction.getSplits()) {
                affectedCategoryIds.add(existing.getCategory().getId());
            }
        }

        List<FinancialTransactionSplit> newSplits = new ArrayList<>();
        for (TransactionSplitItemRequest item : request.getSplits()) {
            Category category = categoryRepository.findById(item.getCategoryId())
                    .filter(found -> found.getUserId() == null || found.getUserId().equals(userId))
                    .orElseThrow(CategoryNotFoundException::new);
            newSplits.add(FinancialTransactionSplit.create(
                    transaction,
                    category,
                    item.getAmount(),
                    normalizeOptionalText(item.getDescription())
            ));
            affectedCategoryIds.add(category.getId());
        }

        transaction.replaceSplits(newSplits);
        transactionRepository.flush();

        if (transaction.getProcessingStatus() == ProcessingStatus.PROCESSED
                && (transaction.getTransactionType() == TransactionType.EXPENSE
                || transaction.getTransactionType() == TransactionType.REFUND)) {
            for (Long categoryId : affectedCategoryIds) {
                outboxEventWriter.writeTransactionProcessingRequested(
                        transaction.getId(),
                        userId,
                        TransactionProcessingReason.BUDGET_CHANGED,
                        categoryId,
                        transaction.getTransactionDate(),
                        null,
                        null
                );
            }
        }

        return transactionMapper.toResponse(transaction);
    }

    private FinancialAccount lockOpenAccount(Long accountId, Long userId) {
        FinancialAccount account = accountRepository.findByIdAndUserIdForUpdate(accountId, userId)
                .orElseThrow(FinancialAccountNotFoundException::new);

        if (account.getStatus() == AccountStatus.CLOSED) {
            throw new FinancialAccountClosedException();
        }

        return account;
    }

    private void applyBalanceChange(FinancialAccount account, TransactionType transactionType, BigDecimal amount) {
        if (transactionType == TransactionType.INCOME || transactionType == TransactionType.REFUND) {
            account.credit(amount);
        } else {
            account.debit(amount);
        }
    }

    private void reverseBalanceChange(FinancialAccount account, TransactionType transactionType, BigDecimal amount) {
        if (transactionType == TransactionType.INCOME || transactionType == TransactionType.REFUND) {
            account.debit(amount);
        } else {
            account.credit(amount);
        }
    }

    private String normalizeOptionalText(String value) {
        return value == null ? null : value.strip();
    }

    public FinancialTransactionResponse getTransaction(Long userId, Long transactionId) {
        FinancialTransaction transaction = transactionRepository.findByIdAndAccountUserIdAndDeletedAtIsNull(transactionId, userId)
                .orElseThrow(FinancialTransactionNotFoundException::new);

        return transactionMapper.toResponse(transaction);
    }

    public FinancialTransactionPageResponse getTransactions(Long userId, FinancialTransactionFilterRequest filter) {
        Sort sort = Sort.by(Sort.Direction.DESC, "transactionDate").and(Sort.by(Sort.Direction.DESC, "id"));

        Pageable pageable = PageRequest.of(filter.getPage(), filter.getSize(), sort);

        Page<FinancialTransaction> transactionPage = transactionRepository.findAll(
                FinancialTransactionSpecifications.matches(userId, filter),
                pageable
        );

        List<FinancialTransactionResponse> content = transactionPage.getContent()
                .stream()
                .map(transactionMapper::toResponse)
                .toList();

        return new FinancialTransactionPageResponse(
                content,
                transactionPage.getNumber(),
                transactionPage.getSize(),
                transactionPage.getTotalElements(),
                transactionPage.getTotalPages(),
                transactionPage.isFirst(),
                transactionPage.isLast()
        );
    }

    public byte[] exportTransactionsCsv(Long userId, FinancialTransactionFilterRequest filter) {
        Sort sort = Sort.by(Sort.Direction.DESC, "transactionDate").and(Sort.by(Sort.Direction.DESC, "id"));
        Pageable pageable = PageRequest.of(0, 10_000, sort);

        List<FinancialTransaction> transactions = transactionRepository.findAll(
                FinancialTransactionSpecifications.matches(userId, filter),
                pageable
        ).getContent();

        return csvExportBuilder.buildCsv(transactions);
    }

    @Transactional
    public FinancialTransactionResponse overrideCategory(Long userId, Long transactionId, FinancialTransactionCategoryOverrideRequest request) {
        FinancialTransaction transaction = transactionRepository.findByIdAndAccountUserIdAndDeletedAtIsNull(transactionId, userId)
                .orElseThrow(FinancialTransactionNotFoundException::new);

        if (transaction.isTransfer()) {
            throw new IllegalArgumentException("Transfers cannot be categorized");
        }

        if (!Objects.equals(request.getVersion(), transaction.getVersion())) {
            throw new FinancialTransactionVersionConflictException();
        }

        Category category = categoryRepository.findById(request.getCategoryId())
                .filter(found -> found.getUserId() == null || found.getUserId().equals(userId))
                .orElseThrow(CategoryNotFoundException::new);

        ProcessingStatus processingStatus = transaction.getProcessingStatus();

        transaction.overrideCategory(category);
        transactionRepository.flush();

        if (processingStatus == ProcessingStatus.PROCESSED) {
            outboxEventWriter.writeTransactionProcessingRequested(
                    transactionId,
                    userId,
                    TransactionProcessingReason.CATEGORY_OVERRIDDEN
            );
        }

        return transactionMapper.toResponse(transaction);
    }

    @Transactional
    public FinancialTransactionResponse retryTransaction(Long userId, Long transactionId) {
        FinancialTransaction transaction = transactionRepository.findByIdAndAccountUserIdAndDeletedAtIsNull(transactionId, userId)
                .orElseThrow(FinancialTransactionNotFoundException::new);

        transaction.retryProcessing();
        transactionRepository.flush();

        outboxEventWriter.writeTransactionProcessingRequested(
                transactionId,
                userId,
                TransactionProcessingReason.CREATED
        );

        return transactionMapper.toResponse(transaction);
    }
}