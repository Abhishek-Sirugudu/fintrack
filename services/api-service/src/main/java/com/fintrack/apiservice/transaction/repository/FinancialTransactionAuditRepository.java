package com.fintrack.apiservice.transaction.repository;

import com.fintrack.apiservice.transaction.entity.FinancialTransactionAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FinancialTransactionAuditRepository extends JpaRepository<FinancialTransactionAudit, Long> {

    List<FinancialTransactionAudit> findByTransactionIdAndUserIdOrderByCreatedAtDescIdDesc(Long transactionId, Long userId);
}
