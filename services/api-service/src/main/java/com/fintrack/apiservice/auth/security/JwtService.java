package com.fintrack.apiservice.auth.security;

import com.fintrack.apiservice.auth.dto.AuthenticatedUserPrincipal;
import com.fintrack.apiservice.user.entity.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Locale;
import java.util.Set;

@Service
public class JwtService {

    private static final int MIN_SECRET_BYTES = 32;
    private static final Set<String> KNOWN_PLACEHOLDERS = Set.of(
            "your-super-secret-key-that-is-at-least-32-characters-long",
            "replace-with-a-random-local-development-secret",
            "change-me",
            "changeme",
            "secret",
            "jwt-secret",
            "placeholder"
    );

    private final SecretKey key;
    @Getter
    private final long expiration;

    public JwtService(@Value("${jwt.secret:}") String secret, @Value("${jwt.expiration}") long expiration) {
        validateSecret(secret);
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiration = expiration;
    }

    private static void validateSecret(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("jwt.secret must be configured");
        }

        String normalized = secret.trim().toLowerCase(Locale.ROOT);
        if (KNOWN_PLACEHOLDERS.contains(normalized)) {
            throw new IllegalStateException("jwt.secret must not use a known placeholder value");
        }

        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("jwt.secret must be at least 32 UTF-8 bytes");
        }
    }

    public String generateToken(Long userId, String username, Role role) {
        return generateToken(userId, username, role, 0);
    }

    public String generateToken(Long userId, String username, Role role, int tokenVersion) {
        Date issuedAt = new Date();
        Date expiresAt = new Date(issuedAt.getTime() + expiration);

        return Jwts.builder()
                .subject(username)
                .claim("userId", userId)
                .claim("role", role.name())
                .claim("tokenVersion", tokenVersion)
                .issuedAt(issuedAt)
                .expiration(expiresAt)
                .signWith(key)
                .compact();
    }

    public String extractUsername(String token) {
        return extractAllClaims(token).getSubject();
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public AuthenticatedUserPrincipal extractPrincipal(String token) {
        Claims claims = extractAllClaims(token);

        Number userIdValue = claims.get("userId", Number.class);

        String username = claims.getSubject();

        Role role = Role.valueOf(claims.get("role", String.class));
        Number tokenVersionValue = claims.get("tokenVersion", Number.class);
        int tokenVersion = tokenVersionValue != null ? tokenVersionValue.intValue() : 0;

        return new AuthenticatedUserPrincipal(userIdValue.longValue(), username, role, tokenVersion);
    }

}