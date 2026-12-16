package com.fintrack.apiservice.budget.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.time.ZoneOffset;

@Slf4j
@Component
public class RecurringBudgetMaterializationJob {

    private final RecurringBudgetTemplateService templateService;

    public RecurringBudgetMaterializationJob(RecurringBudgetTemplateService templateService) {
        this.templateService = templateService;
    }

    @Scheduled(cron = "${fintrack.budgets.recurring-materialization-cron:0 5 0 1 * *}", zone = "UTC")
    public void materializeCurrentMonth() {
        YearMonth currentMonth = YearMonth.now(ZoneOffset.UTC);
        int created = templateService.materializeMonthForAllUsers(currentMonth.atDay(1));
        if (created > 0) {
            log.info("Materialized {} recurring budget(s) for {}", created, currentMonth);
        }
    }
}
