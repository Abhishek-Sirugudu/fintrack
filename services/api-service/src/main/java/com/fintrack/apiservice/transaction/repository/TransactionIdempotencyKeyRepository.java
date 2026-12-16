package com.fintrack.apiservice.transaction.repository;

import com.fintrack.apiservice.transaction.entity.TransactionIdempotencyKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TransactionIdempotencyKeyRepository extends JpaRepository<TransactionIdempotencyKey, Long> {

    Optional<TransactionIdempotencyKey> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
}
