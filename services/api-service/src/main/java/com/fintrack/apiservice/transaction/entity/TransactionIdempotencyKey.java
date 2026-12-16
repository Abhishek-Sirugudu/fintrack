package com.fintrack.apiservice.transaction.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

@Entity
@Table(name = "transaction_idempotency_key")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransactionIdempotencyKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Column(name = "response_status", nullable = false)
    private Integer responseStatus;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "response_body", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> responseBody;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static TransactionIdempotencyKey create(
            Long userId,
            String idempotencyKey,
            String requestHash,
            int responseStatus,
            Map<String, Object> responseBody
    ) {
        TransactionIdempotencyKey record = new TransactionIdempotencyKey();
        record.userId = userId;
        record.idempotencyKey = idempotencyKey;
        record.requestHash = requestHash;
        record.responseStatus = responseStatus;
        record.responseBody = responseBody;
        return record;
    }
}
