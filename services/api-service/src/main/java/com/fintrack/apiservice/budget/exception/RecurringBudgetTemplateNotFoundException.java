package com.fintrack.apiservice.budget.exception;

public class RecurringBudgetTemplateNotFoundException extends RuntimeException {
    public RecurringBudgetTemplateNotFoundException() {
        super("Recurring budget template was not found");
    }
}
