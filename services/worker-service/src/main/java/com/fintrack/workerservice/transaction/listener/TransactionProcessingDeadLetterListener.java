package com.fintrack.workerservice.transaction.listener;

import com.fintrack.eventcontracts.TransactionProcessingReason;
import com.fintrack.eventcontracts.TransactionProcessingRequestEvent;
import com.fintrack.workerservice.transaction.entity.FinancialTransaction;
import com.fintrack.workerservice.transaction.repository.FinancialTransactionRepository;
import io.awspring.cloud.sqs.annotation.SqsListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
public class TransactionProcessingDeadLetterListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(TransactionProcessingDeadLetterListener.class);
    private static final String DLQ_FAILURE_REASON =
            "Transaction processing moved to dead-letter queue after repeated delivery failures";

    private final FinancialTransactionRepository financialTransactionRepository;

    public TransactionProcessingDeadLetterListener(FinancialTransactionRepository financialTransactionRepository) {
        this.financialTransactionRepository = financialTransactionRepository;
    }

    @SqsListener("${fintrack.sqs.transaction-processing-dlq}")
    @Transactional
    public void handleDeadLetter(TransactionProcessingRequestEvent event) {
        if (event.getReason() == TransactionProcessingReason.DELETED) {
            LOGGER.warn(
                    "Dead-lettered delete budget re-evaluation event: eventId={}, transactionId={}, userId={}",
                    event.getEventId(),
                    event.getTransactionId(),
                    event.getUserId()
            );
            return;
        }

        Optional<FinancialTransaction> optionalTransaction = financialTransactionRepository
                .findByIdAndUserId(event.getTransactionId(), event.getUserId());

        if (optionalTransaction.isEmpty()) {
            LOGGER.warn(
                    "Dead-lettered transaction not found or deleted: eventId={}, transactionId={}, userId={}",
                    event.getEventId(),
                    event.getTransactionId(),
                    event.getUserId()
            );
            return;
        }

        FinancialTransaction transaction = optionalTransaction.get();
        transaction.markFailed(DLQ_FAILURE_REASON);
        LOGGER.error(
                "Marked transaction FAILED from dead-letter queue: eventId={}, transactionId={}, userId={}",
                event.getEventId(),
                event.getTransactionId(),
                event.getUserId()
        );
    }
}
