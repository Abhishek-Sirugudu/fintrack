package com.fintrack.apiservice.auth.dto;

public record TotpSetupResponse(String secret, String otpauthUri) {
}
