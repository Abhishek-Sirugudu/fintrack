package com.fintrack.apiservice.transaction.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "financial_transaction_audit")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FinancialTransactionAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false)
    private Long transactionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "action", nullable = false, length = 30)
    private String action;

    @Column(name = "old_account_id")
    private Long oldAccountId;

    @Column(name = "new_account_id")
    private Long newAccountId;

    @Column(name = "old_category_id")
    private Long oldCategoryId;

    @Column(name = "new_category_id")
    private Long newCategoryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_transaction_type", length = 20)
    private TransactionType oldTransactionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_transaction_type", length = 20)
    private TransactionType newTransactionType;

    @Column(name = "old_amount", precision = 19, scale = 2)
    private BigDecimal oldAmount;

    @Column(name = "new_amount", precision = 19, scale = 2)
    private BigDecimal newAmount;

    @Column(name = "old_merchant", length = 200)
    private String oldMerchant;

    @Column(name = "new_merchant", length = 200)
    private String newMerchant;

    @Column(name = "old_description", length = 500)
    private String oldDescription;

    @Column(name = "new_description", length = 500)
    private String newDescription;

    @Column(name = "old_transaction_date")
    private LocalDate oldTransactionDate;

    @Column(name = "new_transaction_date")
    private LocalDate newTransactionDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static FinancialTransactionAudit forUpdate(
            Long transactionId,
            Long userId,
            Long oldAccountId,
            Long newAccountId,
            Long oldCategoryId,
            Long newCategoryId,
            TransactionType oldType,
            TransactionType newType,
            BigDecimal oldAmount,
            BigDecimal newAmount,
            String oldMerchant,
            String newMerchant,
            String oldDescription,
            String newDescription,
            LocalDate oldDate,
            LocalDate newDate
    ) {
        FinancialTransactionAudit audit = new FinancialTransactionAudit();
        audit.transactionId = transactionId;
        audit.userId = userId;
        audit.action = "UPDATE";
        audit.oldAccountId = oldAccountId;
        audit.newAccountId = newAccountId;
        audit.oldCategoryId = oldCategoryId;
        audit.newCategoryId = newCategoryId;
        audit.oldTransactionType = oldType;
        audit.newTransactionType = newType;
        audit.oldAmount = oldAmount;
        audit.newAmount = newAmount;
        audit.oldMerchant = oldMerchant;
        audit.newMerchant = newMerchant;
        audit.oldDescription = oldDescription;
        audit.newDescription = newDescription;
        audit.oldTransactionDate = oldDate;
        audit.newTransactionDate = newDate;
        return audit;
    }

    public static FinancialTransactionAudit forDelete(FinancialTransaction transaction, Long userId) {
        FinancialTransactionAudit audit = new FinancialTransactionAudit();
        audit.transactionId = transaction.getId();
        audit.userId = userId;
        audit.action = "DELETE";
        audit.oldAccountId = transaction.getAccount().getId();
        audit.oldCategoryId = transaction.getCategory() != null ? transaction.getCategory().getId() : null;
        audit.oldTransactionType = transaction.getTransactionType();
        audit.oldAmount = transaction.getAmount();
        audit.oldMerchant = transaction.getMerchant();
        audit.oldDescription = transaction.getDescription();
        audit.oldTransactionDate = transaction.getTransactionDate();
        return audit;
    }
}
