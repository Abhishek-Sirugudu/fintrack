package com.fintrack.apiservice.auth.exception;

public class InvalidTotpCodeException extends RuntimeException {
    public InvalidTotpCodeException() {
        super("Valid two-factor authentication code is required.");
    }
}
