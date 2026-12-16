package com.fintrack.apiservice.summary.repository;

import com.fintrack.apiservice.summary.projection.AccountSpendingProjection;
import com.fintrack.apiservice.summary.projection.BudgetUsageProjection;
import com.fintrack.apiservice.summary.projection.CategorySpendingProjection;
import com.fintrack.apiservice.summary.projection.MonthlyCashFlowProjection;
import com.fintrack.apiservice.transaction.entity.FinancialTransaction;
import com.fintrack.apiservice.transaction.entity.ProcessingStatus;
import com.fintrack.apiservice.transaction.entity.TransactionType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface SpendingSummaryRepository extends Repository<FinancialTransaction, Long> {

    @Query("""
            SELECT
                COALESCE(
                    SUM(
                        CASE
                            WHEN transaction.transactionType = :incomeType
                            THEN transaction.amount
                            ELSE 0
                        END
                    ),
                    0
                ) AS income,
                COALESCE(
                    SUM(
                        CASE
                            WHEN transaction.transactionType = :expenseType
                            THEN transaction.amount
                            WHEN transaction.transactionType = com.fintrack.apiservice.transaction.entity.TransactionType.REFUND
                            THEN -transaction.amount
                            ELSE 0
                        END
                    ),
                    0
                ) AS expenses
            FROM FinancialTransaction transaction
            JOIN transaction.account account
            WHERE account.user.id = :userId
              AND transaction.deletedAt IS NULL
              AND transaction.processingStatus = :processingStatus
              AND transaction.transactionDate >= :startDate
              AND transaction.transactionDate < :endDateExclusive
            """)
    MonthlyCashFlowProjection summarizeCashFlow(@Param("userId") Long userId,
                                                @Param("startDate") LocalDate startDate,
                                                @Param("endDateExclusive") LocalDate endDateExclusive,
                                                @Param("incomeType") TransactionType incomeType,
                                                @Param("expenseType") TransactionType expenseType,
                                                @Param("processingStatus") ProcessingStatus processingStatus);

    @Query(value = """
            SELECT
                combined.category_id AS "categoryId",
                combined.category_name AS "categoryName",
                SUM(combined.signed_amount) AS "spentAmount"
            FROM (
                SELECT
                    c.id AS category_id,
                    c.name AS category_name,
                    CASE
                        WHEN ft.transaction_type = :#{#expenseType.name()} THEN ft.amount
                        WHEN ft.transaction_type = 'REFUND' THEN -ft.amount
                        ELSE 0
                    END AS signed_amount
                FROM financial_transaction ft
                JOIN financial_account fa ON fa.id = ft.account_id
                JOIN category c ON c.id = ft.category_id
                WHERE fa.user_id = :userId
                  AND ft.deleted_at IS NULL
                  AND ft.transaction_type IN (:#{#expenseType.name()}, 'REFUND')
                  AND ft.processing_status = :#{#processingStatus.name()}
                  AND ft.transaction_date >= :startDate
                  AND ft.transaction_date < :endDateExclusive
                  AND NOT EXISTS (
                      SELECT 1 FROM financial_transaction_split s WHERE s.transaction_id = ft.id
                  )
                UNION ALL
                SELECT
                    c.id AS category_id,
                    c.name AS category_name,
                    CASE
                        WHEN ft.transaction_type = :#{#expenseType.name()} THEN s.amount
                        WHEN ft.transaction_type = 'REFUND' THEN -s.amount
                        ELSE 0
                    END AS signed_amount
                FROM financial_transaction_split s
                JOIN financial_transaction ft ON ft.id = s.transaction_id
                JOIN financial_account fa ON fa.id = ft.account_id
                JOIN category c ON c.id = s.category_id
                WHERE fa.user_id = :userId
                  AND ft.deleted_at IS NULL
                  AND ft.transaction_type IN (:#{#expenseType.name()}, 'REFUND')
                  AND ft.processing_status = :#{#processingStatus.name()}
                  AND ft.transaction_date >= :startDate
                  AND ft.transaction_date < :endDateExclusive
            ) combined
            GROUP BY combined.category_id, combined.category_name
            HAVING SUM(combined.signed_amount) <> 0
            ORDER BY SUM(combined.signed_amount) DESC, combined.category_id ASC
            """, nativeQuery = true)
    List<CategorySpendingProjection> summarizeSpendingByCategory(@Param("userId") Long userId,
                                                                 @Param("startDate") LocalDate startDate,
                                                                 @Param("endDateExclusive") LocalDate endDateExclusive,
                                                                 @Param("expenseType") TransactionType expenseType,
                                                                 @Param("processingStatus") ProcessingStatus processingStatus);

    @Query("""
        SELECT
            account.id AS accountId,
            account.name AS accountName,
            SUM(
                CASE
                    WHEN transaction.transactionType = :expenseType THEN transaction.amount
                    WHEN transaction.transactionType = com.fintrack.apiservice.transaction.entity.TransactionType.REFUND THEN -transaction.amount
                    ELSE 0
                END
            ) AS spentAmount
        FROM FinancialTransaction transaction
        JOIN transaction.account account
        WHERE account.user.id = :userId
          AND transaction.deletedAt IS NULL
          AND transaction.transactionType IN (:expenseType, com.fintrack.apiservice.transaction.entity.TransactionType.REFUND)
          AND transaction.processingStatus = :processingStatus
          AND transaction.transactionDate >= :startDate
          AND transaction.transactionDate < :endDateExclusive
        GROUP BY account.id, account.name
        HAVING SUM(
            CASE
                WHEN transaction.transactionType = :expenseType THEN transaction.amount
                WHEN transaction.transactionType = com.fintrack.apiservice.transaction.entity.TransactionType.REFUND THEN -transaction.amount
                ELSE 0
            END
        ) <> 0
        ORDER BY SUM(
            CASE
                WHEN transaction.transactionType = :expenseType THEN transaction.amount
                WHEN transaction.transactionType = com.fintrack.apiservice.transaction.entity.TransactionType.REFUND THEN -transaction.amount
                ELSE 0
            END
        ) DESC, account.id ASC
        """)
    List<AccountSpendingProjection> summarizeSpendingByAccount(@Param("userId") Long userId,
                                                               @Param("startDate") LocalDate startDate,
                                                               @Param("endDateExclusive") LocalDate endDateExclusive,
                                                               @Param("expenseType") TransactionType expenseType,
                                                               @Param("processingStatus") ProcessingStatus processingStatus);

    @Query(value = """
        SELECT
            budget.id AS "budgetId",
            category.id AS "categoryId",
            category.name AS "categoryName",
            budget.amount AS "budgetAmount",
            budget.warning_threshold_percentage AS "warningThresholdPercentage",
            COALESCE((
                SELECT SUM(
                    CASE
                        WHEN ft.transaction_type = :expenseType THEN ft.amount
                        WHEN ft.transaction_type = 'REFUND' THEN -ft.amount
                        ELSE 0
                    END
                )
                FROM financial_transaction ft
                JOIN financial_account fa ON fa.id = ft.account_id
                WHERE fa.user_id = budget.user_id
                  AND ft.category_id = budget.category_id
                  AND ft.deleted_at IS NULL
                  AND ft.transaction_type IN (:expenseType, 'REFUND')
                  AND ft.processing_status = :processingStatus
                  AND ft.transaction_date >= :monthStart
                  AND ft.transaction_date < :endDateExclusive
                  AND NOT EXISTS (
                      SELECT 1 FROM financial_transaction_split s WHERE s.transaction_id = ft.id
                  )
            ), 0) + COALESCE((
                SELECT SUM(
                    CASE
                        WHEN ft.transaction_type = :expenseType THEN s.amount
                        WHEN ft.transaction_type = 'REFUND' THEN -s.amount
                        ELSE 0
                    END
                )
                FROM financial_transaction_split s
                JOIN financial_transaction ft ON ft.id = s.transaction_id
                JOIN financial_account fa ON fa.id = ft.account_id
                WHERE fa.user_id = budget.user_id
                  AND s.category_id = budget.category_id
                  AND ft.deleted_at IS NULL
                  AND ft.transaction_type IN (:expenseType, 'REFUND')
                  AND ft.processing_status = :processingStatus
                  AND ft.transaction_date >= :monthStart
                  AND ft.transaction_date < :endDateExclusive
            ), 0) AS "spentAmount"
        FROM budget
        JOIN category
          ON category.id = budget.category_id
        WHERE budget.user_id = :userId
          AND budget.budget_month = :monthStart
        ORDER BY category.name ASC, budget.id ASC
        """, nativeQuery = true)
    List<BudgetUsageProjection> summarizeBudgetUsage(@Param("userId") Long userId,
                                                     @Param("monthStart") LocalDate monthStart,
                                                     @Param("endDateExclusive") LocalDate endDateExclusive,
                                                     @Param("expenseType") String expenseType,
                                                     @Param("processingStatus") String processingStatus);
}