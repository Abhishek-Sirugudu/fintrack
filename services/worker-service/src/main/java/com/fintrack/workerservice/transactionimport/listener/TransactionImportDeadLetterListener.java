package com.fintrack.workerservice.transactionimport.listener;

import com.fintrack.eventcontracts.TransactionImportRequestedEvent;
import com.fintrack.workerservice.transactionimport.entity.TransactionImport;
import com.fintrack.workerservice.transactionimport.entity.TransactionImportStatus;
import com.fintrack.workerservice.transactionimport.repository.TransactionImportRepository;
import io.awspring.cloud.sqs.annotation.SqsListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
public class TransactionImportDeadLetterListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(TransactionImportDeadLetterListener.class);
    private static final String DLQ_FAILURE_SUMMARY =
            "Import job moved to dead-letter queue after repeated delivery failures";

    private final TransactionImportRepository transactionImportRepository;

    public TransactionImportDeadLetterListener(TransactionImportRepository transactionImportRepository) {
        this.transactionImportRepository = transactionImportRepository;
    }

    @SqsListener("${fintrack.sqs.import-jobs-dlq}")
    @Transactional
    public void handleDeadLetter(TransactionImportRequestedEvent event) {
        Optional<TransactionImport> optionalImport = transactionImportRepository.findById(event.getImportId());

        if (optionalImport.isEmpty()) {
            LOGGER.warn(
                    "Dead-lettered import not found: eventId={}, importId={}",
                    event.getEventId(),
                    event.getImportId()
            );
            return;
        }

        TransactionImport transactionImport = optionalImport.get();
        TransactionImportStatus status = transactionImport.getStatus();

        if (status == TransactionImportStatus.COMPLETED
                || status == TransactionImportStatus.ABANDONED
                || status == TransactionImportStatus.UNDONE) {
            LOGGER.info(
                    "Ignoring dead-lettered import in terminal state: eventId={}, importId={}, status={}",
                    event.getEventId(),
                    event.getImportId(),
                    status
            );
            return;
        }

        transactionImport.markFailed(
                transactionImport.getSuccessfulRows(),
                transactionImport.getSkippedRows(),
                transactionImport.getFailedRows(),
                DLQ_FAILURE_SUMMARY
        );

        LOGGER.error(
                "Marked import FAILED from dead-letter queue: eventId={}, importId={}, userId={}",
                event.getEventId(),
                event.getImportId(),
                event.getUserId()
        );
    }
}
