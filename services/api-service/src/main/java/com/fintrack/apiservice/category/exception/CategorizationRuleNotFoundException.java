package com.fintrack.apiservice.category.exception;

public class CategorizationRuleNotFoundException extends RuntimeException {

    public CategorizationRuleNotFoundException() {
        super("Categorization rule was not found");
    }
}
