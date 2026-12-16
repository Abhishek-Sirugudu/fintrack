package com.fintrack.apiservice.auth.refresh.repository;

import com.fintrack.apiservice.auth.refresh.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT refreshToken
        FROM RefreshToken refreshToken
        WHERE refreshToken.tokenHash = :tokenHash
        """)
    Optional<RefreshToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("""
        UPDATE RefreshToken refreshToken
        SET refreshToken.revokedAt = :now
        WHERE refreshToken.user.id = :userId
          AND refreshToken.revokedAt IS NULL
        """)
    int revokeAllActiveByUserId(@Param("userId") Long userId, @Param("now") Instant now);

    @Modifying
    @Query("""
        UPDATE RefreshToken refreshToken
        SET refreshToken.revokedAt = :now
        WHERE refreshToken.familyId = :familyId
          AND refreshToken.revokedAt IS NULL
        """)
    int revokeFamily(@Param("familyId") UUID familyId, @Param("now") Instant now);
}