package com.fintrack.apiservice.auth.dto;

import com.fintrack.apiservice.user.entity.SupportedCurrency;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RegisterRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectsUsernameOver100Characters() {
        RegisterRequest request = validRequest();
        request.setUsername("a".repeat(101));

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(violations)
                .anyMatch(v -> v.getPropertyPath().toString().equals("username"));
    }

    @Test
    void rejectsEmailOver255Characters() {
        RegisterRequest request = validRequest();
        request.setEmail("a".repeat(244) + "@example.com");

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(violations)
                .anyMatch(v -> v.getPropertyPath().toString().equals("email"));
    }

    @Test
    void rejectsPasswordOver72Utf8BytesEvenWhenUnder64Characters() {
        RegisterRequest request = validRequest();
        // 25 3-byte UTF-8 characters = 75 bytes (> 72 bytes), length = 25 (<= 64 chars)
        request.setPassword("\u20AC".repeat(25));

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(violations)
                .anyMatch(v -> v.getPropertyPath().toString().equals("password")
                        && v.getMessage().contains("72 UTF-8 bytes"));
    }

    @Test
    void acceptsValidRequest() {
        RegisterRequest request = validRequest();

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    private RegisterRequest validRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("alice");
        request.setEmail("alice@example.com");
        request.setPassword("StrongPass123!");
        request.setCurrency(SupportedCurrency.USD);
        return request;
    }
}
