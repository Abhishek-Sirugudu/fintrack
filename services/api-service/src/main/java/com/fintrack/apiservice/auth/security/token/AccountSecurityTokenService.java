package com.fintrack.apiservice.auth.security.token;

import com.fintrack.apiservice.auth.exception.InvalidSecurityTokenException;
import com.fintrack.apiservice.user.entity.FintrackUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AccountSecurityTokenService {

    private static final int TOKEN_BYTES = 32;

    private final AccountSecurityTokenRepository tokenRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public AccountSecurityTokenService(AccountSecurityTokenRepository tokenRepository) {
        this.tokenRepository = tokenRepository;
    }

    @Transactional
    public String issueToken(FintrackUser user, AccountSecurityTokenType type, Duration ttl) {
        Instant now = Instant.now();
        tokenRepository.invalidateUnusedByUserIdAndType(user.getId(), type, now);

        byte[] rawBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(rawBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(rawBytes);

        AccountSecurityToken entity = new AccountSecurityToken();
        entity.setUser(user);
        entity.setTokenType(type);
        entity.setTokenHash(hashToken(rawToken));
        entity.setExpiresAt(now.plus(ttl));
        tokenRepository.save(entity);

        return rawToken;
    }

    @Transactional
    public FintrackUser consumeToken(String rawToken, AccountSecurityTokenType expectedType) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidSecurityTokenException("Security token is invalid or expired");
        }
        String hash = hashToken(rawToken.trim());
        AccountSecurityToken token = tokenRepository.findByTokenHashAndTypeForUpdate(hash, expectedType)
                .orElseThrow(() -> new InvalidSecurityTokenException("Security token is invalid or expired"));

        Instant now = Instant.now();
        if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(now)) {
            throw new InvalidSecurityTokenException("Security token is invalid or expired");
        }

        token.setUsedAt(now);
        return token.getUser();
    }

    public String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
