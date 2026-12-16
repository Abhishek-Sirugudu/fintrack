package com.fintrack.apiservice.common.retention;

import com.fintrack.apiservice.auth.refresh.repository.RefreshTokenRepository;
import com.fintrack.apiservice.auth.security.token.AccountSecurityTokenRepository;
import com.fintrack.apiservice.outbox.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiRetentionCleanupServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private AccountSecurityTokenRepository securityTokenRepository;

    @Test
    void cleanupDeletesBoundedBatchesAcrossTables() {
        when(refreshTokenRepository.deleteExpiredOrRevokedBatch(any(), eq(500))).thenReturn(12);
        when(outboxEventRepository.deletePublishedOlderThanBatch(any(), eq(500))).thenReturn(25);
        when(securityTokenRepository.deleteExpiredOrUsedBatch(any(), eq(500))).thenReturn(4);

        ApiRetentionCleanupService service = new ApiRetentionCleanupService(
                refreshTokenRepository,
                outboxEventRepository,
                securityTokenRepository,
                Duration.ofDays(7),
                Duration.ofDays(14),
                Duration.ofDays(7),
                500
        );

        ApiRetentionCleanupService.RetentionCleanupResult result = service.cleanup();

        assertThat(result.deletedRefreshTokens()).isEqualTo(12);
        assertThat(result.deletedOutboxEvents()).isEqualTo(25);
        assertThat(result.deletedSecurityTokens()).isEqualTo(4);
    }
}
