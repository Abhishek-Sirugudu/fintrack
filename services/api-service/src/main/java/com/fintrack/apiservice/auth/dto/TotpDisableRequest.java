package com.fintrack.apiservice.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class TotpDisableRequest {

    @NotBlank(message = "Password is required")
    private String password;

    @Pattern(regexp = "\\d{6}", message = "TOTP code must be 6 digits")
    private String code;
}
