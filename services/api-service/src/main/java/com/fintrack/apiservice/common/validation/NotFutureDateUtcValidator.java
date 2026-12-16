package com.fintrack.apiservice.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;
import java.time.ZoneOffset;

public class NotFutureDateUtcValidator implements ConstraintValidator<NotFutureDateUtc, LocalDate> {

    @Override
    public boolean isValid(LocalDate value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }

        LocalDate maxAllowedDate = LocalDate.now(ZoneOffset.UTC).plusDays(1);
        return !value.isAfter(maxAllowedDate);
    }
}
