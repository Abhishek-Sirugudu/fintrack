package com.fintrack.apiservice.common.retention;

import com.fintrack.apiservice.auth.refresh.repository.RefreshTokenRepository;
import com.fintrack.apiservice.auth.security.token.AccountSecurityTokenRepository;
import com.fintrack.apiservice.outbox.repository.OutboxEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
public class ApiRetentionCleanupService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final AccountSecurityTokenRepository securityTokenRepository;
    private final Duration refreshTokenRetention;
    private final Duration publishedOutboxRetention;
    private final Duration securityTokenRetention;
    private final int batchSize;

    public ApiRetentionCleanupService(
            RefreshTokenRepository refreshTokenRepository,
            OutboxEventRepository outboxEventRepository,
            AccountSecurityTokenRepository securityTokenRepository,
            @Value("${fintrack.retention.refresh-token:P7D}") Duration refreshTokenRetention,
            @Value("${fintrack.retention.published-outbox:P14D}") Duration publishedOutboxRetention,
            @Value("${fintrack.retention.security-token:P7D}") Duration securityTokenRetention,
            @Value("${fintrack.retention.batch-size:500}") int batchSize
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.securityTokenRepository = securityTokenRepository;
        this.refreshTokenRetention = refreshTokenRetention;
        this.publishedOutboxRetention = publishedOutboxRetention;
        this.securityTokenRetention = securityTokenRetention;
        this.batchSize = batchSize;
    }

    @Scheduled(
            fixedDelayString = "${fintrack.retention.cleanup-delay:PT6H}",
            initialDelayString = "${fintrack.retention.cleanup-initial-delay:PT5M}"
    )
    @Transactional
    public RetentionCleanupResult cleanup() {
        Instant now = Instant.now();
        int deletedRefreshTokens = refreshTokenRepository.deleteExpiredOrRevokedBatch(
                now.minus(refreshTokenRetention),
                batchSize
        );
        int deletedOutboxEvents = outboxEventRepository.deletePublishedOlderThanBatch(
                now.minus(publishedOutboxRetention),
                batchSize
        );
        int deletedSecurityTokens = securityTokenRepository.deleteExpiredOrUsedBatch(
                now.minus(securityTokenRetention),
                batchSize
        );
        if (deletedRefreshTokens > 0 || deletedOutboxEvents > 0 || deletedSecurityTokens > 0) {
            log.info(
                    "API retention cleanup: deletedRefreshTokens={}, deletedOutboxEvents={}, deletedSecurityTokens={}",
                    deletedRefreshTokens,
                    deletedOutboxEvents,
                    deletedSecurityTokens
            );
        }
        return new RetentionCleanupResult(deletedRefreshTokens, deletedOutboxEvents, deletedSecurityTokens);
    }

    public record RetentionCleanupResult(
            int deletedRefreshTokens,
            int deletedOutboxEvents,
            int deletedSecurityTokens
    ) {
    }
}
