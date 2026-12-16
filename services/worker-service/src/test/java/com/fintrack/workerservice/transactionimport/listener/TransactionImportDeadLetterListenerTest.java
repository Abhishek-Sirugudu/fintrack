package com.fintrack.workerservice.transactionimport.listener;

import com.fintrack.eventcontracts.TransactionImportRequestedEvent;
import com.fintrack.workerservice.transactionimport.entity.TransactionImport;
import com.fintrack.workerservice.transactionimport.entity.TransactionImportStatus;
import com.fintrack.workerservice.transactionimport.repository.TransactionImportRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionImportDeadLetterListenerTest {

    @Mock
    private TransactionImportRepository transactionImportRepository;

    @InjectMocks
    private TransactionImportDeadLetterListener listener;

    @Test
    void handleDeadLetterMarksNonTerminalImportFailedWithReason() {
        TransactionImport transactionImport = mock(TransactionImport.class);
        when(transactionImport.getStatus()).thenReturn(TransactionImportStatus.RUNNING);
        when(transactionImport.getSuccessfulRows()).thenReturn(2L);
        when(transactionImport.getSkippedRows()).thenReturn(1L);
        when(transactionImport.getFailedRows()).thenReturn(0L);

        TransactionImportRequestedEvent event = TransactionImportRequestedEvent.create(
                UUID.randomUUID(),
                41L,
                15L,
                7L,
                "imports/7/source.csv",
                "corr-1",
                Instant.now()
        );

        when(transactionImportRepository.findById(41L)).thenReturn(Optional.of(transactionImport));

        listener.handleDeadLetter(event);

        verify(transactionImport).markFailed(eq(2L), eq(1L), eq(0L), contains("dead-letter queue"));
    }

    @Test
    void handleDeadLetterIgnoresCompletedImport() {
        TransactionImport transactionImport = mock(TransactionImport.class);
        when(transactionImport.getStatus()).thenReturn(TransactionImportStatus.COMPLETED);

        TransactionImportRequestedEvent event = TransactionImportRequestedEvent.create(
                UUID.randomUUID(),
                41L,
                15L,
                7L,
                "imports/7/source.csv",
                "corr-1",
                Instant.now()
        );

        when(transactionImportRepository.findById(41L)).thenReturn(Optional.of(transactionImport));

        listener.handleDeadLetter(event);

        verify(transactionImport, never()).markFailed(org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyString());
    }
}
