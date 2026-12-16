package com.fintrack.apiservice.budget.service;

import com.fintrack.apiservice.budget.dto.RecurringBudgetTemplateCreateRequest;
import com.fintrack.apiservice.budget.dto.RecurringBudgetTemplateResponse;
import com.fintrack.apiservice.budget.entity.Budget;
import com.fintrack.apiservice.budget.entity.RecurringBudgetTemplate;
import com.fintrack.apiservice.budget.exception.BudgetAlreadyExistsException;
import com.fintrack.apiservice.budget.repository.BudgetRepository;
import com.fintrack.apiservice.budget.repository.RecurringBudgetTemplateRepository;
import com.fintrack.apiservice.category.entity.Category;
import com.fintrack.apiservice.category.repository.CategoryRepository;
import com.fintrack.apiservice.outbox.service.OutboxEventWriter;
import com.fintrack.apiservice.user.entity.FintrackUser;
import com.fintrack.apiservice.user.repository.FintrackUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecurringBudgetTemplateServiceTest {

    @Mock
    private RecurringBudgetTemplateRepository templateRepository;

    @Mock
    private BudgetRepository budgetRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private FintrackUserRepository userRepository;

    @Mock
    private OutboxEventWriter outboxEventWriter;

    @InjectMocks
    private RecurringBudgetTemplateService service;

    @Test
    void createTemplateRejectsDuplicateActiveCategoryTemplate() {
        FintrackUser user = new FintrackUser();
        user.setId(7L);
        Category category = Category.createForUser(null, "Groceries");
        ReflectionTestUtils.setField(category, "id", 2L);

        RecurringBudgetTemplateCreateRequest request = new RecurringBudgetTemplateCreateRequest();
        request.setCategoryId(2L);
        request.setAmount(new BigDecimal("500.00"));
        request.setWarningThresholdPercentage(80);
        request.setStartMonth(YearMonth.of(2026, 12));

        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(templateRepository.existsByUserIdAndCategoryIdAndActiveTrue(7L, 2L)).thenReturn(true);

        assertThatThrownBy(() -> service.createTemplate(7L, request))
                .isInstanceOf(BudgetAlreadyExistsException.class);
        verify(templateRepository, never()).saveAndFlush(any());
    }

    @Test
    void materializeMonthForUserSkipsOutboxWhenManualBudgetAlreadyExists() {
        FintrackUser user = new FintrackUser();
        user.setId(7L);
        Category category = Category.createForUser(null, "Groceries");
        ReflectionTestUtils.setField(category, "id", 2L);

        LocalDate month = LocalDate.of(2026, 12, 1);
        RecurringBudgetTemplate template = RecurringBudgetTemplate.create(
                user, category, new BigDecimal("400.00"), 80, month, null
        );
        ReflectionTestUtils.setField(template, "id", 11L);

        when(templateRepository.findActiveForUserAndMonth(7L, month)).thenReturn(List.of(template));
        when(budgetRepository.insertFromTemplateIfAbsent(7L, 2L, month, new BigDecimal("400.00"), 80, 11L))
                .thenReturn(0);

        int created = service.materializeMonthForUser(7L, month);

        assertThat(created).isZero();
        verify(outboxEventWriter, never()).writeBudgetEvaluationRequested(any(), any(), any(), any());
    }

    @Test
    void createTemplateMaterializesCurrentMonthAndWritesOutboxEvent() {
        FintrackUser user = new FintrackUser();
        user.setId(7L);
        Category category = Category.createForUser(null, "Groceries");
        ReflectionTestUtils.setField(category, "id", 2L);

        YearMonth currentMonth = YearMonth.now(ZoneOffset.UTC);
        LocalDate currentMonthDate = currentMonth.atDay(1);

        RecurringBudgetTemplateCreateRequest request = new RecurringBudgetTemplateCreateRequest();
        request.setCategoryId(2L);
        request.setAmount(new BigDecimal("500.00"));
        request.setWarningThresholdPercentage(80);
        request.setStartMonth(currentMonth);

        Budget materialized = Budget.create(user, category, currentMonthDate, new BigDecimal("500.00"), 80);
        ReflectionTestUtils.setField(materialized, "id", 99L);

        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category));
        when(templateRepository.existsByUserIdAndCategoryIdAndActiveTrue(7L, 2L)).thenReturn(false);
        when(templateRepository.saveAndFlush(any(RecurringBudgetTemplate.class))).thenAnswer(inv -> {
            RecurringBudgetTemplate saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 11L);
            ReflectionTestUtils.setField(saved, "version", 0L);
            return saved;
        });
        when(budgetRepository.insertFromTemplateIfAbsent(7L, 2L, currentMonthDate, new BigDecimal("500.00"), 80, 11L))
                .thenReturn(1);
        when(budgetRepository.findByUserIdAndCategoryIdAndBudgetMonth(7L, 2L, currentMonthDate))
                .thenReturn(Optional.of(materialized));

        RecurringBudgetTemplateResponse response = service.createTemplate(7L, request);

        assertThat(response.id()).isEqualTo(11L);
        verify(outboxEventWriter).writeBudgetEvaluationRequested(eq(99L), eq(7L), eq(2L), eq(currentMonthDate));
    }
}
