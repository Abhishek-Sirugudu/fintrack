package com.fintrack.apiservice.auth.exception;

public class EmailNotVerifiedException extends RuntimeException {
    public EmailNotVerifiedException() {
        super("Email address must be verified before signing in.");
    }
}
