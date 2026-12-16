package com.fintrack.apiservice.transaction.repository;

import com.fintrack.apiservice.transaction.entity.FinancialTransactionSplit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FinancialTransactionSplitRepository extends JpaRepository<FinancialTransactionSplit, Long> {

    List<FinancialTransactionSplit> findAllByTransactionIdOrderByIdAsc(Long transactionId);
}
