package com.fintrack.apiservice.auth.exception;

public class AccountLockedException extends RuntimeException {
    public AccountLockedException() {
        super("Too many failed login attempts. Please try again later.");
    }
}
