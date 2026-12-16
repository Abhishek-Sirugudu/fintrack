package com.fintrack.apiservice.budget.repository;

import com.fintrack.apiservice.budget.entity.Budget;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    boolean existsByUserIdAndCategoryIdAndBudgetMonth(Long userId, Long categoryId, LocalDate budgetMonth);

    @EntityGraph(attributePaths = "category")
    Optional<Budget> findByIdAndUserId(Long budgetId, Long userId);

    @EntityGraph(attributePaths = "category")
    @Query("""
        SELECT budget
        FROM Budget budget
        WHERE budget.user.id = :userId
          AND budget.budgetMonth = COALESCE(:budgetMonth, budget.budgetMonth)
        """)
    Page<Budget> findAllByUserIdAndOptionalMonth(@Param("userId") Long userId,
                                                 @Param("budgetMonth") LocalDate budgetMonth,
                                                 Pageable pageable);

    Optional<Budget> findByUserIdAndCategoryIdAndBudgetMonth(Long userId, Long categoryId, LocalDate budgetMonth);

    @Modifying
    @Query(value = """
        INSERT INTO budget (
            user_id,
            category_id,
            budget_month,
            amount,
            warning_threshold_percentage,
            template_id
        )
        VALUES (
            :userId,
            :categoryId,
            :budgetMonth,
            :amount,
            :warningThresholdPercentage,
            :templateId
        )
        ON CONFLICT (user_id, category_id, budget_month) DO NOTHING
        """, nativeQuery = true)
    int insertFromTemplateIfAbsent(
            @Param("userId") Long userId,
            @Param("categoryId") Long categoryId,
            @Param("budgetMonth") LocalDate budgetMonth,
            @Param("amount") BigDecimal amount,
            @Param("warningThresholdPercentage") Integer warningThresholdPercentage,
            @Param("templateId") Long templateId
    );
}