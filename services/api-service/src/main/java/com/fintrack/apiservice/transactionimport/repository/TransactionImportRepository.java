package com.fintrack.apiservice.transactionimport.repository;

import com.fintrack.apiservice.transactionimport.entity.TransactionImport;
import com.fintrack.apiservice.transactionimport.entity.TransactionImportStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;

public interface TransactionImportRepository extends JpaRepository<TransactionImport, Long> {

    @EntityGraph(attributePaths = "account")
    Optional<TransactionImport> findByIdAndAccountUserId(Long importId, Long userId);

    boolean existsByAccountIdAndFileSha256AndStatusIn(
            Long accountId,
            String fileSha256,
            Collection<TransactionImportStatus> statuses
    );
}