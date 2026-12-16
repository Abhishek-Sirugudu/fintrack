package com.fintrack.workerservice.transaction.repository;

import com.fintrack.workerservice.transaction.entity.FinancialTransaction;
import com.fintrack.workerservice.transaction.entity.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

public interface FinancialTransactionRepository extends JpaRepository<FinancialTransaction, Long> {

    @Query(value = """
            SELECT ft.*
            FROM financial_transaction ft
            JOIN financial_account fa
              ON fa.id = ft.account_id
            WHERE ft.id = :transactionId
              AND fa.user_id = :userId
              AND ft.deleted_at IS NULL
            """, nativeQuery = true)
    Optional<FinancialTransaction> findByIdAndUserId(@Param("transactionId") Long transactionId,
                                                     @Param("userId") Long userId);

    @Query(value = """
            SELECT COALESCE(SUM(ft.amount), 0)
            FROM financial_transaction ft
            JOIN financial_account fa
              ON fa.id = ft.account_id
            WHERE fa.user_id = :userId
              AND ft.category_id = :categoryId
              AND ft.deleted_at IS NULL
              AND ft.transaction_type = 'EXPENSE'
              AND ft.processing_status = 'PROCESSED'
              AND ft.transaction_date >= :monthStart
              AND ft.transaction_date < :nextMonthStart
            """, nativeQuery = true)
    BigDecimal sumProcessedExpenses(@Param("userId") Long userId,
                                    @Param("categoryId") Long categoryId,
                                    @Param("monthStart") LocalDate monthStart,
                                    @Param("nextMonthStart") LocalDate nextMonthStart);

    @Query("""
            SELECT COUNT(ft)
            FROM FinancialTransaction ft
            WHERE ft.importId = :importId
              AND ft.deletedAt IS NULL
            """)
    long countByImportId(@Param("importId") Long importId);

    @Query("""
            SELECT CASE WHEN COUNT(ft) > 0 THEN true ELSE false END
            FROM FinancialTransaction ft
            WHERE ft.accountId = :accountId
              AND ft.deletedAt IS NULL
              AND ft.transactionDate = :transactionDate
              AND ft.transactionType = :transactionType
              AND ft.amount = :amount
              AND LOWER(COALESCE(ft.merchant, '')) = LOWER(COALESCE(:merchant, ''))
            """)
    boolean existsLookalike(@Param("accountId") Long accountId,
                            @Param("transactionDate") LocalDate transactionDate,
                            @Param("transactionType") TransactionType transactionType,
                            @Param("amount") BigDecimal amount,
                            @Param("merchant") String merchant);
}