package com.fintrack.apiservice.budget.service;

import com.fintrack.apiservice.budget.dto.RecurringBudgetTemplateCreateRequest;
import com.fintrack.apiservice.budget.dto.RecurringBudgetTemplateResponse;
import com.fintrack.apiservice.budget.dto.RecurringBudgetTemplateUpdateRequest;
import com.fintrack.apiservice.budget.entity.RecurringBudgetTemplate;
import com.fintrack.apiservice.budget.exception.BudgetAlreadyExistsException;
import com.fintrack.apiservice.budget.exception.BudgetVersionConflictException;
import com.fintrack.apiservice.budget.exception.RecurringBudgetTemplateNotFoundException;
import com.fintrack.apiservice.budget.repository.BudgetRepository;
import com.fintrack.apiservice.budget.repository.RecurringBudgetTemplateRepository;
import com.fintrack.apiservice.category.entity.Category;
import com.fintrack.apiservice.category.exception.CategoryNotFoundException;
import com.fintrack.apiservice.category.repository.CategoryRepository;
import com.fintrack.apiservice.outbox.service.OutboxEventWriter;
import com.fintrack.apiservice.user.entity.FintrackUser;
import com.fintrack.apiservice.user.exception.FintrackUserNotFoundException;
import com.fintrack.apiservice.user.repository.FintrackUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class RecurringBudgetTemplateService {

    private final RecurringBudgetTemplateRepository templateRepository;
    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final FintrackUserRepository userRepository;
    private final OutboxEventWriter outboxEventWriter;

    public RecurringBudgetTemplateService(
            RecurringBudgetTemplateRepository templateRepository,
            BudgetRepository budgetRepository,
            CategoryRepository categoryRepository,
            FintrackUserRepository userRepository,
            OutboxEventWriter outboxEventWriter
    ) {
        this.templateRepository = templateRepository;
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.outboxEventWriter = outboxEventWriter;
    }

    public List<RecurringBudgetTemplateResponse> listTemplates(Long userId) {
        return templateRepository.findAllByUserIdOrderByIdDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public RecurringBudgetTemplateResponse createTemplate(Long userId, RecurringBudgetTemplateCreateRequest request) {
        if (request.getEndMonth() != null && request.getEndMonth().isBefore(request.getStartMonth())) {
            throw new IllegalArgumentException("End month cannot be before start month");
        }

        FintrackUser user = userRepository.findById(userId)
                .orElseThrow(() -> new FintrackUserNotFoundException(userId));
        Category category = categoryRepository.findById(request.getCategoryId())
                .filter(found -> found.getUserId() == null || found.getUserId().equals(userId))
                .orElseThrow(CategoryNotFoundException::new);

        if (templateRepository.existsByUserIdAndCategoryIdAndActiveTrue(userId, category.getId())) {
            throw new BudgetAlreadyExistsException(category.getName(), request.getStartMonth());
        }

        RecurringBudgetTemplate template = RecurringBudgetTemplate.create(
                user,
                category,
                request.getAmount(),
                request.getWarningThresholdPercentage(),
                request.getStartMonth().atDay(1),
                request.getEndMonth() == null ? null : request.getEndMonth().atDay(1)
        );

        RecurringBudgetTemplate saved = templateRepository.saveAndFlush(template);
        materializeTemplateForMonth(saved, YearMonth.now(ZoneOffset.UTC).atDay(1));
        return toResponse(saved);
    }

    @Transactional
    public RecurringBudgetTemplateResponse updateTemplate(
            Long userId,
            Long templateId,
            RecurringBudgetTemplateUpdateRequest request
    ) {
        RecurringBudgetTemplate template = templateRepository.findByIdAndUserId(templateId, userId)
                .orElseThrow(RecurringBudgetTemplateNotFoundException::new);

        if (!Objects.equals(request.getVersion(), template.getVersion())) {
            throw new BudgetVersionConflictException();
        }

        LocalDate endMonth = request.getEndMonth() == null ? null : request.getEndMonth().atDay(1);
        if (endMonth != null && endMonth.isBefore(template.getStartMonth())) {
            throw new IllegalArgumentException("End month cannot be before start month");
        }

        template.update(request.getAmount(), request.getWarningThresholdPercentage(), endMonth, request.isActive());
        templateRepository.flush();

        if (request.isActive()) {
            materializeTemplateForMonth(template, YearMonth.now(ZoneOffset.UTC).atDay(1));
        }

        return toResponse(template);
    }

    @Transactional
    public void deleteTemplate(Long userId, Long templateId, Long version) {
        RecurringBudgetTemplate template = templateRepository.findByIdAndUserId(templateId, userId)
                .orElseThrow(RecurringBudgetTemplateNotFoundException::new);
        if (!Objects.equals(version, template.getVersion())) {
            throw new BudgetVersionConflictException();
        }
        templateRepository.delete(template);
    }

    @Transactional
    public int materializeMonthForUser(Long userId, LocalDate monthStart) {
        if (monthStart == null) {
            return 0;
        }
        LocalDate normalizedMonth = monthStart.withDayOfMonth(1);
        List<RecurringBudgetTemplate> templates = templateRepository.findActiveForUserAndMonth(userId, normalizedMonth);
        int createdCount = 0;
        for (RecurringBudgetTemplate template : templates) {
            createdCount += materializeTemplateForMonth(template, normalizedMonth);
        }
        return createdCount;
    }

    @Transactional
    public int materializeMonthForAllUsers(LocalDate monthStart) {
        LocalDate normalizedMonth = monthStart.withDayOfMonth(1);
        List<RecurringBudgetTemplate> templates = templateRepository.findAllActiveForMonth(normalizedMonth);
        int createdCount = 0;
        for (RecurringBudgetTemplate template : templates) {
            createdCount += materializeTemplateForMonth(template, normalizedMonth);
        }
        return createdCount;
    }

    private int materializeTemplateForMonth(RecurringBudgetTemplate template, LocalDate monthStart) {
        if (!template.appliesToMonth(monthStart)) {
            return 0;
        }
        int inserted = budgetRepository.insertFromTemplateIfAbsent(
                template.getUser().getId(),
                template.getCategory().getId(),
                monthStart,
                template.getAmount(),
                template.getWarningThresholdPercentage(),
                template.getId()
        );
        if (inserted > 0 && outboxEventWriter != null) {
            budgetRepository.findByUserIdAndCategoryIdAndBudgetMonth(
                    template.getUser().getId(),
                    template.getCategory().getId(),
                    monthStart
            ).ifPresent(budget -> outboxEventWriter.writeBudgetEvaluationRequested(
                    budget.getId(),
                    template.getUser().getId(),
                    template.getCategory().getId(),
                    monthStart
            ));
        }
        return inserted;
    }

    private RecurringBudgetTemplateResponse toResponse(RecurringBudgetTemplate template) {
        return new RecurringBudgetTemplateResponse(
                template.getId(),
                template.getCategory().getId(),
                template.getCategory().getName(),
                template.getAmount(),
                template.getWarningThresholdPercentage(),
                YearMonth.from(template.getStartMonth()),
                template.getEndMonth() == null ? null : YearMonth.from(template.getEndMonth()),
                template.isActive(),
                template.getVersion(),
                template.getCreatedAt(),
                template.getUpdatedAt()
        );
    }
}
