package com.fintrack.apiservice.category.repository;

import com.fintrack.apiservice.category.entity.CategorizationRule;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CategorizationRuleRepository extends JpaRepository<CategorizationRule, Long> {

    List<CategorizationRule> findAllByActiveTrueOrderByPriorityAscIdAsc();

    @EntityGraph(attributePaths = "category")
    @Query("""
            SELECT rule
            FROM CategorizationRule rule
            WHERE (rule.userId IS NULL OR rule.userId = :userId)
              AND rule.active = true
            ORDER BY CASE WHEN rule.userId IS NOT NULL THEN 0 ELSE 1 END,
                     rule.priority ASC,
                     rule.id ASC
            """)
    List<CategorizationRule> findAllVisibleToUser(@Param("userId") Long userId);

    Optional<CategorizationRule> findByIdAndUserId(Long ruleId, Long userId);

    boolean existsByUserIdAndMerchantPatternIgnoreCase(Long userId, String merchantPattern);
}
