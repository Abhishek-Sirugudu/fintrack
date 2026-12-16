package com.fintrack.workerservice.transaction.repository;

import com.fintrack.workerservice.transaction.entity.FinancialTransactionSplit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FinancialTransactionSplitRepository extends JpaRepository<FinancialTransactionSplit, Long> {

    @Query("SELECT DISTINCT s.categoryId FROM FinancialTransactionSplit s WHERE s.transactionId = :transactionId")
    List<Long> findDistinctCategoryIdsByTransactionId(@Param("transactionId") Long transactionId);
}
