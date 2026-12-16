package com.fintrack.apiservice.transaction.entity;

import com.fintrack.apiservice.category.entity.Category;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "financial_transaction_split")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FinancialTransactionSplit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false)
    private FinancialTransaction transaction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "description", length = 500)
    private String description;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static FinancialTransactionSplit create(
            FinancialTransaction transaction,
            Category category,
            BigDecimal amount,
            String description
    ) {
        FinancialTransactionSplit split = new FinancialTransactionSplit();
        split.transaction = transaction;
        split.category = category;
        split.amount = amount;
        split.description = description;
        return split;
    }
}
