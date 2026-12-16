package com.fintrack.apiservice.transactionimport.service;

import com.fintrack.apiservice.account.entity.AccountStatus;
import com.fintrack.apiservice.account.entity.FinancialAccount;
import com.fintrack.apiservice.account.exception.FinancialAccountClosedException;
import com.fintrack.apiservice.account.exception.FinancialAccountNotFoundException;
import com.fintrack.apiservice.account.repository.FinancialAccountRepository;
import com.fintrack.apiservice.outbox.service.OutboxEventWriter;
import com.fintrack.apiservice.transaction.entity.FinancialTransaction;
import com.fintrack.apiservice.transaction.entity.FinancialTransactionAudit;
import com.fintrack.apiservice.transaction.entity.TransactionType;
import com.fintrack.apiservice.transaction.repository.FinancialTransactionAuditRepository;
import com.fintrack.apiservice.transaction.repository.FinancialTransactionRepository;
import com.fintrack.apiservice.transactionimport.dto.TransactionImportPageResponse;
import com.fintrack.apiservice.transactionimport.dto.TransactionImportResponse;
import com.fintrack.apiservice.transactionimport.entity.TransactionImport;
import com.fintrack.apiservice.transactionimport.exception.TransactionImportNotFoundException;
import com.fintrack.apiservice.transactionimport.mapper.TransactionImportMapper;
import com.fintrack.apiservice.transactionimport.repository.TransactionImportRepository;
import com.fintrack.eventcontracts.TransactionProcessingReason;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class TransactionImportService {

    private final TransactionImportRepository transactionImportRepository;
    private final TransactionImportMapper transactionImportMapper;
    private final FinancialAccountRepository accountRepository;
    private final FinancialTransactionRepository transactionRepository;
    private final FinancialTransactionAuditRepository auditRepository;
    private final OutboxEventWriter outboxEventWriter;

    public TransactionImportService(TransactionImportRepository transactionImportRepository,
                                    TransactionImportMapper transactionImportMapper) {
        this(transactionImportRepository, transactionImportMapper, null, null, null, null);
    }

    @Autowired
    public TransactionImportService(TransactionImportRepository transactionImportRepository,
                                    TransactionImportMapper transactionImportMapper,
                                    FinancialAccountRepository accountRepository,
                                    FinancialTransactionRepository transactionRepository,
                                    FinancialTransactionAuditRepository auditRepository,
                                    OutboxEventWriter outboxEventWriter) {
        this.transactionImportRepository = transactionImportRepository;
        this.transactionImportMapper = transactionImportMapper;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.auditRepository = auditRepository;
        this.outboxEventWriter = outboxEventWriter;
    }

    public TransactionImportResponse getImport(Long userId, Long importId) {
        TransactionImport transactionImport = transactionImportRepository
                .findByIdAndAccountUserId(importId, userId)
                .orElseThrow(TransactionImportNotFoundException::new);

        return transactionImportMapper.toResponse(transactionImport);
    }

    public TransactionImportPageResponse getImports(Long userId, int page, int size) {
        Page<TransactionImport> importPage = transactionImportRepository
                .findAllByAccountUserIdOrderByCreatedAtDescIdDesc(userId, PageRequest.of(page, size));

        List<TransactionImportResponse> content = importPage.getContent()
                .stream()
                .map(transactionImportMapper::toResponse)
                .toList();

        return new TransactionImportPageResponse(
                content,
                importPage.getNumber(),
                importPage.getSize(),
                importPage.getTotalElements(),
                importPage.getTotalPages(),
                importPage.isFirst(),
                importPage.isLast()
        );
    }

    @Transactional
    public TransactionImportResponse retryImport(Long userId, Long importId) {
        TransactionImport transactionImport = transactionImportRepository
                .findByIdAndAccountUserIdForUpdate(importId, userId)
                .orElseThrow(TransactionImportNotFoundException::new);

        FinancialAccount account = transactionImport.getAccount();
        if (account.getStatus() == AccountStatus.CLOSED) {
            throw new FinancialAccountClosedException();
        }

        transactionImport.requeueForRetry();

        outboxEventWriter.writeTransactionImportRequested(
                transactionImport.getId(),
                account.getId(),
                userId,
                transactionImport.getSourceObjectKey()
        );

        return transactionImportMapper.toResponse(transactionImport);
    }

    @Transactional
    public TransactionImportResponse undoImport(Long userId, Long importId) {
        TransactionImport transactionImport = transactionImportRepository
                .findByIdAndAccountUserIdForUpdate(importId, userId)
                .orElseThrow(TransactionImportNotFoundException::new);

        FinancialAccount account = accountRepository
                .findByIdAndUserIdForUpdate(transactionImport.getAccount().getId(), userId)
                .orElseThrow(FinancialAccountNotFoundException::new);

        if (account.getStatus() == AccountStatus.CLOSED) {
            throw new FinancialAccountClosedException();
        }

        List<FinancialTransaction> importedTransactions = transactionRepository
                .findAllByImportIdAndAccountUserIdAndDeletedAtIsNull(importId, userId);

        Instant now = Instant.now();
        Map<BudgetEvaluationKey, FinancialTransaction> affectedBudgets = new HashMap<>();

        for (FinancialTransaction transaction : importedTransactions) {
            if (transaction.getTransactionType() == TransactionType.INCOME) {
                account.debit(transaction.getAmount());
            } else {
                account.credit(transaction.getAmount());
            }

            transaction.softDelete(now);
            auditRepository.save(FinancialTransactionAudit.forDelete(transaction, userId));

            if (transaction.getTransactionType() == TransactionType.EXPENSE && transaction.getCategory() != null) {
                BudgetEvaluationKey key = new BudgetEvaluationKey(
                        transaction.getCategory().getId(),
                        transaction.getTransactionDate().withDayOfMonth(1)
                );
                affectedBudgets.putIfAbsent(key, transaction);
            }
        }

        transactionRepository.flush();

        for (Map.Entry<BudgetEvaluationKey, FinancialTransaction> entry : affectedBudgets.entrySet()) {
            outboxEventWriter.writeTransactionProcessingRequested(
                    entry.getValue().getId(),
                    userId,
                    TransactionProcessingReason.DELETED,
                    entry.getKey().categoryId(),
                    entry.getKey().budgetMonth(),
                    null,
                    null
            );
        }

        transactionImport.markUndone(now);
        return transactionImportMapper.toResponse(transactionImport);
    }

    private record BudgetEvaluationKey(Long categoryId, LocalDate budgetMonth) {
    }
}