package com.fintrack.apiservice.auth.security;

import com.fintrack.apiservice.auth.dto.AuthenticatedUserPrincipal;
import com.fintrack.apiservice.user.entity.Role;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final long EXPIRATION_MS = 900_000L;

    @Test
    void constructorRejectsMissingOrBlankSecret() {
        assertThatThrownBy(() -> new JwtService(null, EXPIRATION_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jwt.secret must be configured");

        assertThatThrownBy(() -> new JwtService("   ", EXPIRATION_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jwt.secret must be configured");
    }

    @Test
    void constructorRejectsSecretUnder32Bytes() {
        assertThatThrownBy(() -> new JwtService("too-short-secret", EXPIRATION_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 UTF-8 bytes");
    }

    @Test
    void constructorRejectsKnownPlaceholderSecrets() {
        assertThatThrownBy(() -> new JwtService("your-super-secret-key-that-is-at-least-32-characters-long", EXPIRATION_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("known placeholder");

        assertThatThrownBy(() -> new JwtService("replace-with-a-random-local-development-secret", EXPIRATION_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("known placeholder");
    }

    @Test
    void constructorAcceptsValidSecretAndIssuesVerifiableToken() {
        JwtService jwtService = new JwtService("valid-test-signing-key-with-at-least-32-bytes", EXPIRATION_MS);

        String token = jwtService.generateToken(7L, "alice", Role.USER);
        AuthenticatedUserPrincipal principal = jwtService.extractPrincipal(token);

        assertThat(principal.getUserId()).isEqualTo(7L);
        assertThat(principal.getUsername()).isEqualTo("alice");
        assertThat(principal.getRole()).isEqualTo(Role.USER);
    }
}
