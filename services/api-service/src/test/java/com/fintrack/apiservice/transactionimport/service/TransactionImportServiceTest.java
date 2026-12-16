package com.fintrack.apiservice.transactionimport.service;

import com.fintrack.apiservice.account.entity.AccountStatus;
import com.fintrack.apiservice.account.entity.FinancialAccount;
import com.fintrack.apiservice.account.repository.FinancialAccountRepository;
import com.fintrack.apiservice.category.entity.Category;
import com.fintrack.apiservice.outbox.service.OutboxEventWriter;
import com.fintrack.apiservice.transaction.entity.FinancialTransaction;
import com.fintrack.apiservice.transaction.entity.FinancialTransactionAudit;
import com.fintrack.apiservice.transaction.entity.TransactionType;
import com.fintrack.apiservice.transaction.repository.FinancialTransactionAuditRepository;
import com.fintrack.apiservice.transaction.repository.FinancialTransactionRepository;
import com.fintrack.apiservice.transactionimport.dto.TransactionImportPageResponse;
import com.fintrack.apiservice.transactionimport.dto.TransactionImportResponse;
import com.fintrack.apiservice.transactionimport.entity.TransactionImport;
import com.fintrack.apiservice.transactionimport.entity.TransactionImportStatus;
import com.fintrack.apiservice.transactionimport.exception.TransactionImportNotFoundException;
import com.fintrack.apiservice.transactionimport.mapper.TransactionImportMapper;
import com.fintrack.apiservice.transactionimport.repository.TransactionImportRepository;
import com.fintrack.eventcontracts.TransactionProcessingReason;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionImportServiceTest {

    @Mock
    private TransactionImportRepository transactionImportRepository;

    @Mock
    private TransactionImportMapper transactionImportMapper;

    @Mock
    private FinancialAccountRepository accountRepository;

    @Mock
    private FinancialTransactionRepository transactionRepository;

    @Mock
    private FinancialTransactionAuditRepository auditRepository;

    @Mock
    private OutboxEventWriter outboxEventWriter;

    @InjectMocks
    private TransactionImportService transactionImportService;

    @Test
    void getImportReturnsOwnedImport() {
        TransactionImport transactionImport = mock(TransactionImport.class);
        TransactionImportResponse expectedResponse = mock(TransactionImportResponse.class);

        when(transactionImportRepository.findByIdAndAccountUserId(41L, 7L))
                .thenReturn(Optional.of(transactionImport));
        when(transactionImportMapper.toResponse(transactionImport)).thenReturn(expectedResponse);

        TransactionImportResponse result = transactionImportService.getImport(7L, 41L);

        assertThat(result).isSameAs(expectedResponse);

        verify(transactionImportRepository).findByIdAndAccountUserId(41L, 7L);
        verify(transactionImportMapper).toResponse(transactionImport);
    }

    @Test
    void getImportRejectsMissingOrUnownedImport() {
        when(transactionImportRepository.findByIdAndAccountUserId(41L, 7L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionImportService.getImport(7L, 41L))
                .isInstanceOf(TransactionImportNotFoundException.class)
                .hasMessage("Transaction import was not found");

        verify(transactionImportRepository).findByIdAndAccountUserId(41L, 7L);
        verifyNoInteractions(transactionImportMapper);
    }

    @Test
    void getImportsReturnsPaginatedOwnedImports() {
        TransactionImport transactionImport = mock(TransactionImport.class);
        TransactionImportResponse mapped = mock(TransactionImportResponse.class);

        when(transactionImportRepository.findAllByAccountUserIdOrderByCreatedAtDescIdDesc(7L, PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(transactionImport), PageRequest.of(0, 10), 1));
        when(transactionImportMapper.toResponse(transactionImport)).thenReturn(mapped);

        TransactionImportPageResponse page = transactionImportService.getImports(7L, 0, 10);

        assertThat(page.content()).containsExactly(mapped);
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    void retryImportRequeuesFailedImportAndWritesOutboxEvent() {
        FinancialAccount account = new FinancialAccount();
        account.setId(15L);
        account.setStatus(AccountStatus.ACTIVE);

        TransactionImport transactionImport = TransactionImport.createQueued(
                account, "demo.csv", "text/csv", 128L, "sha", "imports/7/demo.csv"
        );
        ReflectionTestUtils.setField(transactionImport, "id", 41L);
        ReflectionTestUtils.setField(transactionImport, "status", TransactionImportStatus.FAILED);

        TransactionImportResponse expected = mock(TransactionImportResponse.class);

        when(transactionImportRepository.findByIdAndAccountUserIdForUpdate(41L, 7L))
                .thenReturn(Optional.of(transactionImport));
        when(transactionImportMapper.toResponse(transactionImport)).thenReturn(expected);

        TransactionImportResponse result = transactionImportService.retryImport(7L, 41L);

        assertThat(result).isSameAs(expected);
        assertThat(transactionImport.getStatus()).isEqualTo(TransactionImportStatus.QUEUED);
        verify(outboxEventWriter).writeTransactionImportRequested(41L, 15L, 7L, "imports/7/demo.csv");
    }

    @Test
    void undoImportReversesBalancesSoftDeletesTransactionsAndReevaluatesBudgets() {
        FinancialAccount account = new FinancialAccount();
        account.setId(15L);
        account.setStatus(AccountStatus.ACTIVE);
        account.setCurrentBalance(new BigDecimal("850.00"));

        TransactionImport transactionImport = TransactionImport.createQueued(
                account, "demo.csv", "text/csv", 128L, "sha", "imports/7/demo.csv"
        );
        ReflectionTestUtils.setField(transactionImport, "id", 41L);
        ReflectionTestUtils.setField(transactionImport, "status", TransactionImportStatus.COMPLETED);

        Category groceries = mock(Category.class);
        when(groceries.getId()).thenReturn(9L);

        FinancialTransaction expense = FinancialTransaction.createManual(
                account, TransactionType.EXPENSE, new BigDecimal("150.00"), "Publix", "Food", LocalDate.of(2026, 8, 5)
        );
        ReflectionTestUtils.setField(expense, "id", 101L);
        ReflectionTestUtils.setField(expense, "category", groceries);

        TransactionImportResponse expected = mock(TransactionImportResponse.class);

        when(transactionImportRepository.findByIdAndAccountUserIdForUpdate(41L, 7L))
                .thenReturn(Optional.of(transactionImport));
        when(accountRepository.findByIdAndUserIdForUpdate(15L, 7L))
                .thenReturn(Optional.of(account));
        when(transactionRepository.findAllByImportIdAndAccountUserIdAndDeletedAtIsNull(41L, 7L))
                .thenReturn(List.of(expense));
        when(transactionImportMapper.toResponse(transactionImport)).thenReturn(expected);

        TransactionImportResponse result = transactionImportService.undoImport(7L, 41L);

        assertThat(result).isSameAs(expected);
        assertThat(transactionImport.getStatus()).isEqualTo(TransactionImportStatus.UNDONE);
        assertThat(account.getCurrentBalance()).isEqualByComparingTo("1000.00");
        assertThat(expense.isDeleted()).isTrue();
        verify(auditRepository).save(any(FinancialTransactionAudit.class));
        verify(outboxEventWriter).writeTransactionProcessingRequested(
                101L, 7L, TransactionProcessingReason.DELETED, 9L, LocalDate.of(2026, 8, 1), null, null
        );
    }
}