package com.fintrack.apiservice.auth.security.token;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface AccountSecurityTokenRepository extends JpaRepository<AccountSecurityToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT token
        FROM AccountSecurityToken token
        JOIN FETCH token.user
        WHERE token.tokenHash = :tokenHash
          AND token.tokenType = :tokenType
        """)
    Optional<AccountSecurityToken> findByTokenHashAndTypeForUpdate(
            @Param("tokenHash") String tokenHash,
            @Param("tokenType") AccountSecurityTokenType tokenType
    );

    @Modifying
    @Query("""
        UPDATE AccountSecurityToken token
        SET token.usedAt = :now
        WHERE token.user.id = :userId
          AND token.tokenType = :tokenType
          AND token.usedAt IS NULL
        """)
    int invalidateUnusedByUserIdAndType(
            @Param("userId") Long userId,
            @Param("tokenType") AccountSecurityTokenType tokenType,
            @Param("now") Instant now
    );

    @Modifying
    @Query(value = """
        DELETE FROM account_security_token
        WHERE id IN (
            SELECT id
            FROM account_security_token
            WHERE expires_at < :cutoff
               OR (used_at IS NOT NULL AND used_at < :cutoff)
            ORDER BY id ASC
            LIMIT :batchSize
        )
        """, nativeQuery = true)
    int deleteExpiredOrUsedBatch(@Param("cutoff") Instant cutoff, @Param("batchSize") int batchSize);
}
