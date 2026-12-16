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
import com.fintrack.apiservice.transaction.entity.ProcessingStatus;
import com.fintrack.apiservice.transaction.entity.TransactionType;
import com.fintrack.apiservice.transaction.exception.FinancialTransactionNotFoundException;
import com.fintrack.apiservice.transaction.exception.FinancialTransactionVersionConflictException;
import com.fintrack.apiservice.transaction.mapper.FinancialTransactionMapper;
import com.fintrack.apiservice.transaction.repository.FinancialTransactionAuditRepository;
import com.fintrack.apiservice.transaction.repository.FinancialTransactionRepository;
import com.fintrack.apiservice.transaction.repository.FinancialTransactionSpecifications;
import com.fintrack.eventcontracts.TransactionProcessingReason;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class FinancialTransactionService {

    private final FinancialTransactionRepository transactionRepository;
    private final FinancialTransactionAuditRepository auditRepository;
    private final FinancialAccountRepository accountRepository;
    private final FinancialTransactionMapper transactionMapper;
    private final CategoryRepository categoryRepository;
    private final OutboxEventWriter outboxEventWriter;

    public FinancialTransactionService(FinancialTransactionRepository transactionRepository,
                                       FinancialTransactionAuditRepository auditRepository,
                                       FinancialAccountRepository accountRepository,
                                       FinancialTransactionMapper transactionMapper,
                                       CategoryRepository categoryRepository,
                                       OutboxEventWriter outboxEventWriter) {
        this.transactionRepository = transactionRepository;
        this.auditRepository = auditRepository;
        this.accountRepository = accountRepository;
        this.transactionMapper = transactionMapper;
        this.categoryRepository = categoryRepository;
        this.outboxEventWriter = outboxEventWriter;
    }

    @Transactional
    public FinancialTransactionResponse createTransaction(Long userId, FinancialTransactionCreateRequest request) {
        FinancialAccount account = lockOpenAccount(request.getAccountId(), userId);

        FinancialTransaction transaction = FinancialTransaction.createManual(
                account,
                request.getTransactionType(),
                request.getAmount(),
                normalizeOptionalText(request.getMerchant()),
                normalizeOptionalText(request.getDescription()),
                request.getTransactionDate()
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

    @Transactional
    public FinancialTransactionResponse updateTransaction(Long userId, Long transactionId, FinancialTransactionUpdateRequest request) {
        FinancialTransaction transaction = transactionRepository.findByIdAndAccountUserIdAndDeletedAtIsNull(transactionId, userId)
                .orElseThrow(FinancialTransactionNotFoundException::new);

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

        FinancialAccount account = lockOpenAccount(transaction.getAccount().getId(), userId);
        reverseBalanceChange(account, transaction.getTransactionType(), transaction.getAmount());

        Long categoryId = transaction.getCategory() != null ? transaction.getCategory().getId() : null;
        LocalDate transactionDate = transaction.getTransactionDate();

        transaction.softDelete(Instant.now());
        auditRepository.save(FinancialTransactionAudit.forDelete(transaction, userId));
        transactionRepository.flush();

        if (categoryId != null && transaction.getTransactionType() == TransactionType.EXPENSE) {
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

    private FinancialAccount lockOpenAccount(Long accountId, Long userId) {
        FinancialAccount account = accountRepository.findByIdAndUserIdForUpdate(accountId, userId)
                .orElseThrow(FinancialAccountNotFoundException::new);

        if (account.getStatus() == AccountStatus.CLOSED) {
            throw new FinancialAccountClosedException();
        }

        return account;
    }

    private void applyBalanceChange(FinancialAccount account, TransactionType transactionType, BigDecimal amount) {
        if (transactionType == TransactionType.INCOME) {
            account.credit(amount);
        } else {
            account.debit(amount);
        }
    }

    private void reverseBalanceChange(FinancialAccount account, TransactionType transactionType, BigDecimal amount) {
        if (transactionType == TransactionType.INCOME) {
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

    @Transactional
    public FinancialTransactionResponse overrideCategory(Long userId, Long transactionId, FinancialTransactionCategoryOverrideRequest request) {
        FinancialTransaction transaction = transactionRepository.findByIdAndAccountUserIdAndDeletedAtIsNull(transactionId, userId)
                .orElseThrow(FinancialTransactionNotFoundException::new);

        if (!Objects.equals(request.getVersion(), transaction.getVersion())) {
            throw new FinancialTransactionVersionConflictException();
        }

        Category category = categoryRepository.findById(request.getCategoryId())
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
}