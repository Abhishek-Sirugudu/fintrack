package com.fintrack.apiservice.user.dto;

import com.fintrack.apiservice.user.entity.Role;
import com.fintrack.apiservice.user.entity.SupportedCurrency;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class FintrackUserResponse {

    private Long id;

    private String username;

    private String email;

    private SupportedCurrency currency;

    private Role role;

    private LocalDateTime createdAt;

    private boolean active;

    private boolean emailVerified;

    private boolean totpEnabled;

    public FintrackUserResponse(
            Long id,
            String username,
            String email,
            SupportedCurrency currency,
            Role role,
            LocalDateTime createdAt
    ) {
        this(id, username, email, currency, role, createdAt, true, true, false);
    }

    public FintrackUserResponse(
            Long id,
            String username,
            String email,
            SupportedCurrency currency,
            Role role,
            LocalDateTime createdAt,
            boolean active
    ) {
        this(id, username, email, currency, role, createdAt, active, true, false);
    }
}
