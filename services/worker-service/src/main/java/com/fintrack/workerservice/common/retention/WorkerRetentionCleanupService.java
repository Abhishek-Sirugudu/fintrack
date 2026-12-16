package com.fintrack.workerservice.common.retention;

import com.fintrack.workerservice.idempotency.repository.ProcessedMessageRepository;
import com.fintrack.workerservice.transactionimport.repository.TransactionImportRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
public class WorkerRetentionCleanupService {

    private static final Duration MIN_PROCESSED_MESSAGE_RETENTION = Duration.ofDays(15);

    private final ProcessedMessageRepository processedMessageRepository;
    private final TransactionImportRepository transactionImportRepository;
    private final Duration processedMessageRetention;
    private final Duration importFileRetention;
    private final int batchSize;

    public WorkerRetentionCleanupService(
            ProcessedMessageRepository processedMessageRepository,
            TransactionImportRepository transactionImportRepository,
            @Value("${fintrack.retention.processed-message:P30D}") Duration processedMessageRetention,
            @Value("${fintrack.retention.import-files:P90D}") Duration importFileRetention,
            @Value("${fintrack.retention.batch-size:500}") int batchSize
    ) {
        if (processedMessageRetention.compareTo(MIN_PROCESSED_MESSAGE_RETENTION) < 0) {
            throw new IllegalArgumentException(
                    "Processed-message retention must exceed the 14-day dead-letter queue retention"
            );
        }
        this.processedMessageRepository = processedMessageRepository;
        this.transactionImportRepository = transactionImportRepository;
        this.processedMessageRetention = processedMessageRetention;
        this.importFileRetention = importFileRetention;
        this.batchSize = batchSize;
    }

    @Scheduled(
            fixedDelayString = "${fintrack.retention.cleanup-delay:PT6H}",
            initialDelayString = "${fintrack.retention.cleanup-initial-delay:PT5M}"
    )
    @Transactional
    public WorkerRetentionResult cleanup() {
        Instant now = Instant.now();
        int deletedProcessedMessages = processedMessageRepository.deleteOlderThanBatch(
                now.minus(processedMessageRetention),
                batchSize
        );
        int markedExpiredImports = transactionImportRepository.markExpiredFilesBatch(
                now.minus(importFileRetention),
                now,
                batchSize
        );
        if (deletedProcessedMessages > 0 || markedExpiredImports > 0) {
            log.info(
                    "Worker retention cleanup: deletedProcessedMessages={}, markedExpiredImports={}",
                    deletedProcessedMessages,
                    markedExpiredImports
            );
        }
        return new WorkerRetentionResult(deletedProcessedMessages, markedExpiredImports);
    }

    public record WorkerRetentionResult(
            int deletedProcessedMessages,
            int markedExpiredImports
    ) {
    }
}
