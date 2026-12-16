package com.fintrack.apiservice.budget.repository;

import com.fintrack.apiservice.budget.entity.RecurringBudgetTemplate;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RecurringBudgetTemplateRepository extends JpaRepository<RecurringBudgetTemplate, Long> {

    @EntityGraph(attributePaths = "category")
    List<RecurringBudgetTemplate> findAllByUserIdOrderByIdDesc(Long userId);

    @EntityGraph(attributePaths = "category")
    Optional<RecurringBudgetTemplate> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndCategoryIdAndActiveTrue(Long userId, Long categoryId);

    @EntityGraph(attributePaths = {"user", "category"})
    @Query("""
        SELECT t
        FROM RecurringBudgetTemplate t
        WHERE t.active = true
          AND t.startMonth <= :monthStart
          AND (t.endMonth IS NULL OR t.endMonth >= :monthStart)
        """)
    List<RecurringBudgetTemplate> findAllActiveForMonth(@Param("monthStart") LocalDate monthStart);

    @EntityGraph(attributePaths = {"user", "category"})
    @Query("""
        SELECT t
        FROM RecurringBudgetTemplate t
        WHERE t.user.id = :userId
          AND t.active = true
          AND t.startMonth <= :monthStart
          AND (t.endMonth IS NULL OR t.endMonth >= :monthStart)
        """)
    List<RecurringBudgetTemplate> findActiveForUserAndMonth(
            @Param("userId") Long userId,
            @Param("monthStart") LocalDate monthStart
    );
}
