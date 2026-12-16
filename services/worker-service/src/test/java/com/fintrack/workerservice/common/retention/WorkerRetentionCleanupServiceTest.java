package com.fintrack.workerservice.common.retention;

import com.fintrack.workerservice.idempotency.repository.ProcessedMessageRepository;
import com.fintrack.workerservice.transactionimport.repository.TransactionImportRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkerRetentionCleanupServiceTest {

    @Mock
    private ProcessedMessageRepository processedMessageRepository;

    @Mock
    private TransactionImportRepository transactionImportRepository;

    @Test
    void constructorRejectsProcessedMessageRetentionShorterThanDlqWindow() {
        assertThatThrownBy(() -> new WorkerRetentionCleanupService(
                processedMessageRepository,
                transactionImportRepository,
                Duration.ofDays(14),
                Duration.ofDays(90),
                500
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cleanupDeletesOldProcessedMessagesAndMarksExpiredImports() {
        when(processedMessageRepository.deleteOlderThanBatch(any(), eq(500))).thenReturn(40);
        when(transactionImportRepository.markExpiredFilesBatch(any(), any(), eq(500))).thenReturn(3);

        WorkerRetentionCleanupService service = new WorkerRetentionCleanupService(
                processedMessageRepository,
                transactionImportRepository,
                Duration.ofDays(30),
                Duration.ofDays(90),
                500
        );

        WorkerRetentionCleanupService.WorkerRetentionResult result = service.cleanup();

        assertThat(result.deletedProcessedMessages()).isEqualTo(40);
        assertThat(result.markedExpiredImports()).isEqualTo(3);
    }
}
