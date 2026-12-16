package com.fintrack.workerservice.transaction.service;

import com.fintrack.eventcontracts.TransactionProcessingReason;
import com.fintrack.eventcontracts.TransactionProcessingRequestEvent;
import com.fintrack.workerservice.budget.model.BudgetEvaluationResult;
import com.fintrack.workerservice.budget.service.BudgetEvaluationService;
import com.fintrack.workerservice.category.service.CategorizationService;
import com.fintrack.workerservice.idempotency.service.ProcessedMessageService;
import com.fintrack.workerservice.notification.service.NotificationService;
import com.fintrack.workerservice.transaction.entity.FinancialTransaction;
import com.fintrack.workerservice.transaction.entity.TransactionType;
import com.fintrack.workerservice.transaction.exception.FinancialTransactionNotFoundException;
import com.fintrack.workerservice.transaction.repository.FinancialTransactionRepository;
import com.fintrack.workerservice.transaction.repository.FinancialTransactionSplitRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class TransactionProcessingRequestEventProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(TransactionProcessingRequestEventProcessor.class);
    private static final String CONSUMER_NAME = "transaction-processing-request-processor";
    private static final String EVENT_TYPE = "TRANSACTION_PROCESSING_REQUESTED";

    private final ProcessedMessageService processedMessageService;
    private final FinancialTransactionRepository financialTransactionRepository;
    private final CategorizationService categorizationService;
    private final BudgetEvaluationService budgetEvaluationService;
    private final NotificationService notificationService;

    @Autowired(required = false)
    private FinancialTransactionSplitRepository splitRepository;

    public TransactionProcessingRequestEventProcessor(ProcessedMessageService processedMessageService,
                                                      FinancialTransactionRepository financialTransactionRepository,
                                                      CategorizationService categorizationService,
                                                      BudgetEvaluationService budgetEvaluationService,
                                                      NotificationService notificationService) {
        this.processedMessageService = processedMessageService;
        this.financialTransactionRepository = financialTransactionRepository;
        this.categorizationService = categorizationService;
        this.budgetEvaluationService = budgetEvaluationService;
        this.notificationService = notificationService;
    }

    @Transactional
    public boolean process(TransactionProcessingRequestEvent event) {
        boolean firstProcessing = processedMessageService.recordIfFirst(
                event.getEventId(),
                CONSUMER_NAME,
                EVENT_TYPE,
                event.getEventVersion()
        );

        if (!firstProcessing) {
            LOGGER.info(
                    "Skipping duplicate transaction-processing request: eventId={}, reason={}",
                    event.getEventId(),
                    event.getReason()
            );

            return false;
        }

        if (event.getReason() == TransactionProcessingReason.DELETED
                || event.getReason() == TransactionProcessingReason.BUDGET_CHANGED) {
            if (event.getCategoryId() != null && event.getTransactionDate() != null) {
                evaluateBudgetForCategoryAndDate(event, event.getCategoryId(), event.getTransactionDate());
            }

            LOGGER.info(
                    "Processed budget re-evaluation: eventId={}, reason={}, transactionId={}, categoryId={}",
                    event.getEventId(),
                    event.getReason(),
                    event.getTransactionId(),
                    event.getCategoryId()
            );
            return true;
        }

        FinancialTransaction transaction = financialTransactionRepository
                .findByIdAndUserId(event.getTransactionId(), event.getUserId())
                .orElseThrow(() -> new FinancialTransactionNotFoundException(
                        event.getTransactionId(),
                        event.getUserId()
                ));

        if (transaction.getTransactionType() != TransactionType.TRANSFER
                && !transaction.isManualCategoryOverride()) {
            Long categoryId = categorizationService.categorizeMerchant(transaction.getMerchant(), event.getUserId());
            transaction.assignAutomaticCategory(categoryId);
        }

        transaction.markProcessed();

        if (transaction.getTransactionType() == TransactionType.EXPENSE
                || transaction.getTransactionType() == TransactionType.REFUND) {
            LocalDate transactionDate = transaction.getTransactionDate();
            Set<Long> affectedCategories = new LinkedHashSet<>();
            List<Long> splitCategories = splitRepository != null
                    ? splitRepository.findDistinctCategoryIdsByTransactionId(transaction.getId())
                    : List.of();
            if (!splitCategories.isEmpty()) {
                affectedCategories.addAll(splitCategories);
            } else if (transaction.getCategoryId() != null) {
                affectedCategories.add(transaction.getCategoryId());
            }

            for (Long categoryId : affectedCategories) {
                evaluateBudgetForCategoryAndDate(event, categoryId, transactionDate);
            }

            Long previousCategoryId = event.getPreviousCategoryId();
            LocalDate previousTransactionDate = event.getPreviousTransactionDate();
            if (previousCategoryId != null && previousTransactionDate != null
                    && (!affectedCategories.contains(previousCategoryId)
                    || !previousTransactionDate.withDayOfMonth(1).equals(transactionDate.withDayOfMonth(1)))) {
                evaluateBudgetForCategoryAndDate(event, previousCategoryId, previousTransactionDate);
            }
        }

        LOGGER.info(
                "Processed transaction-processing request: eventId={}, reason={}, transactionId={}, categoryId={}, manualCategoryOverride={}, processingStatus={}",
                event.getEventId(),
                event.getReason(),
                transaction.getId(),
                transaction.getCategoryId(),
                transaction.isManualCategoryOverride(),
                transaction.getProcessingStatus()
        );

        return true;
    }

    private void evaluateBudgetForCategoryAndDate(TransactionProcessingRequestEvent event,
                                                  Long categoryId,
                                                  LocalDate transactionDate) {
        Optional<BudgetEvaluationResult> evaluation = budgetEvaluationService.evaluate(
                event.getUserId(),
                categoryId,
                transactionDate
        );

        evaluation.ifPresent(result ->
                handleBudgetEvaluation(event, categoryId, transactionDate, result)
        );
    }

    private void handleBudgetEvaluation(TransactionProcessingRequestEvent event, Long categoryId,
                                        LocalDate transactionDate, BudgetEvaluationResult result) {
        logBudgetEvaluation(event, result);

        boolean notificationCreated = notificationService.createIfRequired(
                event.getUserId(),
                categoryId,
                event.getTransactionId(),
                transactionDate,
                result
        );

        if (notificationCreated) {
            LOGGER.info(
                    "Created budget notification: eventId={}, reason={}, budgetId={}, categoryId={}, budgetMonth={}, status={}",
                    event.getEventId(),
                    event.getReason(),
                    result.getBudgetId(),
                    categoryId,
                    transactionDate.withDayOfMonth(1),
                    result.getStatus()
            );
        }
    }

    private void logBudgetEvaluation(TransactionProcessingRequestEvent event, BudgetEvaluationResult result) {
        LOGGER.info(
                "Evaluated budget: eventId={}, reason={}, budgetId={}, status={}, spentAmount={}, budgetAmount={}, usagePercentage={}",
                event.getEventId(),
                event.getReason(),
                result.getBudgetId(),
                result.getStatus(),
                result.getSpentAmount(),
                result.getBudgetAmount(),
                result.getUsagePercentage()
        );
    }
}