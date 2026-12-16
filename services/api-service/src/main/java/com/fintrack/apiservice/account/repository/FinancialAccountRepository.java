package com.fintrack.apiservice.account.repository;

import com.fintrack.apiservice.account.entity.FinancialAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface FinancialAccountRepository extends JpaRepository<FinancialAccount, Long> {

    @EntityGraph(attributePaths = "user")
    Page<FinancialAccount> findAllByUserId(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = "user")
    Page<FinancialAccount> findAllByUserIdAndNameContainingIgnoreCase(Long userId, String name, Pageable pageable);

    @EntityGraph(attributePaths = "user")
    Optional<FinancialAccount> findByIdAndUserId(Long accountId, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT account FROM FinancialAccount account WHERE account.id = :accountId AND account.user.id = :userId")
    Optional<FinancialAccount> findByIdAndUserIdForUpdate(@Param("accountId") Long accountId, @Param("userId") Long userId);

    boolean existsByUserIdAndNameIgnoreCase(Long userId, String name);
}