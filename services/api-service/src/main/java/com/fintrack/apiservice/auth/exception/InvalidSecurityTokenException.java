package com.fintrack.apiservice.auth.exception;

public class InvalidSecurityTokenException extends RuntimeException {
    public InvalidSecurityTokenException(String message) {
        super(message);
    }
}
