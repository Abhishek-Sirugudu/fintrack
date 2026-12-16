package com.fintrack.apiservice.transaction.repository;

import com.fintrack.apiservice.transaction.entity.FinancialTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FinancialTransactionRepository extends JpaRepository<FinancialTransaction, Long>,
        JpaSpecificationExecutor<FinancialTransaction> {

    @EntityGraph(attributePaths = {"account", "category"})
    Optional<FinancialTransaction> findByIdAndAccountUserId(Long transactionId, Long userId);

    @EntityGraph(attributePaths = {"account", "category"})
    Optional<FinancialTransaction> findByIdAndAccountUserIdAndDeletedAtIsNull(Long transactionId, Long userId);

    List<FinancialTransaction> findAllByTransferGroupIdAndAccountUserIdAndDeletedAtIsNull(UUID transferGroupId, Long userId);

    List<FinancialTransaction> findAllByImportIdAndAccountUserIdAndDeletedAtIsNull(Long importId, Long userId);

    @Override
    @EntityGraph(attributePaths = {"account", "category"})
    Page<FinancialTransaction> findAll(Specification<FinancialTransaction> specification, Pageable pageable);
}