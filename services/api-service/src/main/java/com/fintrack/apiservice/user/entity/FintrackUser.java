package com.fintrack.apiservice.user.entity;

import com.fintrack.apiservice.account.entity.FinancialAccount;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "fintrack_user")
@Getter
@Setter
@NoArgsConstructor
public class FintrackUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String username;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash")
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "currency", nullable = false, length = 3)
    private SupportedCurrency currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_role", nullable = false, length = 20)
    private Role role;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "deactivated_at")
    private Instant deactivatedAt;

    @Column(name = "erased_at")
    private Instant erasedAt;

    @Column(name = "token_version", nullable = false)
    private int tokenVersion = 0;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = true;

    @Column(name = "totp_secret", length = 64)
    private String totpSecret;

    @Column(name = "totp_enabled", nullable = false)
    private boolean totpEnabled = false;

    @OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<FinancialAccount> accounts = new ArrayList<>();

    public void deactivate(Instant now) {
        this.active = false;
        if (this.deactivatedAt == null) {
            this.deactivatedAt = now;
        }
        this.tokenVersion++;
    }

    public void incrementTokenVersion() {
        this.tokenVersion++;
    }

    public void erase(Instant now) {
        deactivate(now);
        this.erasedAt = now;
        this.username = "deleted-user-" + this.id;
        this.email = "deleted-" + this.id + "@erased.local";
        this.passwordHash = "!ERASED!";
    }
}
