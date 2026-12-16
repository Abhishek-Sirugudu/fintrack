package com.fintrack.apiservice.budget.entity;

import com.fintrack.apiservice.category.entity.Category;
import com.fintrack.apiservice.user.entity.FintrackUser;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "recurring_budget_template")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecurringBudgetTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private FintrackUser user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "warning_threshold_percentage", nullable = false)
    private Integer warningThresholdPercentage;

    @Column(name = "start_month", nullable = false)
    private LocalDate startMonth;

    @Column(name = "end_month")
    private LocalDate endMonth;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static RecurringBudgetTemplate create(
            FintrackUser user,
            Category category,
            BigDecimal amount,
            Integer warningThresholdPercentage,
            LocalDate startMonth,
            LocalDate endMonth
    ) {
        RecurringBudgetTemplate template = new RecurringBudgetTemplate();
        template.user = user;
        template.category = category;
        template.amount = amount;
        template.warningThresholdPercentage = warningThresholdPercentage;
        template.startMonth = startMonth;
        template.endMonth = endMonth;
        template.active = true;
        return template;
    }

    public void update(BigDecimal amount, Integer warningThresholdPercentage, LocalDate endMonth, boolean active) {
        this.amount = amount;
        this.warningThresholdPercentage = warningThresholdPercentage;
        this.endMonth = endMonth;
        this.active = active;
    }

    public boolean appliesToMonth(LocalDate monthStart) {
        if (!active || monthStart.isBefore(startMonth)) {
            return false;
        }
        return endMonth == null || !monthStart.isAfter(endMonth);
    }
}
