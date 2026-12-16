package com.fintrack.workerservice.transaction.listener;

import com.fintrack.eventcontracts.TransactionProcessingReason;
import com.fintrack.eventcontracts.TransactionProcessingRequestEvent;
import com.fintrack.workerservice.transaction.entity.FinancialTransaction;
import com.fintrack.workerservice.transaction.entity.ProcessingStatus;
import com.fintrack.workerservice.transaction.repository.FinancialTransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionProcessingDeadLetterListenerTest {

    @Mock
    private FinancialTransactionRepository financialTransactionRepository;

    @InjectMocks
    private TransactionProcessingDeadLetterListener listener;

    @Test
    void handleDeadLetterMarksTransactionFailedWithReason() {
        FinancialTransaction transaction = mock(FinancialTransaction.class);
        TransactionProcessingRequestEvent event = TransactionProcessingRequestEvent.create(
                UUID.randomUUID(),
                41L,
                7L,
                TransactionProcessingReason.CREATED,
                "corr-1",
                Instant.now()
        );

        when(financialTransactionRepository.findByIdAndUserId(41L, 7L))
                .thenReturn(Optional.of(transaction));

        listener.handleDeadLetter(event);

        verify(transaction).markFailed(contains("dead-letter queue"));
    }
}
