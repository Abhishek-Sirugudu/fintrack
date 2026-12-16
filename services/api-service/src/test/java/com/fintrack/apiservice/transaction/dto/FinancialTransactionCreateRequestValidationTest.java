package com.fintrack.apiservice.transaction.dto;

import com.fintrack.apiservice.transaction.entity.TransactionType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class FinancialTransactionCreateRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void acceptsTransactionDateUpToOneDayAheadOfUtc() {
        FinancialTransactionCreateRequest request = validRequest(LocalDate.now(ZoneOffset.UTC).plusDays(1));

        Set<ConstraintViolation<FinancialTransactionCreateRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    void rejectsTransactionDateMoreThanOneDayAheadOfUtc() {
        FinancialTransactionCreateRequest request = validRequest(LocalDate.now(ZoneOffset.UTC).plusDays(2));

        Set<ConstraintViolation<FinancialTransactionCreateRequest>> violations = validator.validate(request);

        assertThat(violations)
                .anyMatch(v -> v.getPropertyPath().toString().equals("transactionDate"));
    }

    private FinancialTransactionCreateRequest validRequest(LocalDate transactionDate) {
        FinancialTransactionCreateRequest request = new FinancialTransactionCreateRequest();
        request.setAccountId(1L);
        request.setTransactionType(TransactionType.EXPENSE);
        request.setAmount(new BigDecimal("12.50"));
        request.setTransactionDate(transactionDate);
        return request;
    }
}
