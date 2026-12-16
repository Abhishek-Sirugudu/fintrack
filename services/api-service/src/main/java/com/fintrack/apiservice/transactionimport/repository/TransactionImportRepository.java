package com.fintrack.apiservice.transactionimport.repository;

import com.fintrack.apiservice.transactionimport.entity.TransactionImport;
import com.fintrack.apiservice.transactionimport.entity.TransactionImportStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface TransactionImportRepository extends JpaRepository<TransactionImport, Long> {

    @EntityGraph(attributePaths = "account")
    Optional<TransactionImport> findByIdAndAccountUserId(Long importId, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ti FROM TransactionImport ti JOIN FETCH ti.account a WHERE ti.id = :importId AND a.user.id = :userId")
    Optional<TransactionImport> findByIdAndAccountUserIdForUpdate(@Param("importId") Long importId,
                                                                  @Param("userId") Long userId);

    @EntityGraph(attributePaths = "account")
    Page<TransactionImport> findAllByAccountUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    boolean existsByAccountIdAndFileSha256AndStatusIn(
            Long accountId,
            String fileSha256,
            Collection<TransactionImportStatus> statuses
    );
}