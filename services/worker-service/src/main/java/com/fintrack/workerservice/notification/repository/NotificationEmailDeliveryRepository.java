package com.fintrack.workerservice.notification.repository;

import com.fintrack.workerservice.notification.entity.NotificationEmailDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface NotificationEmailDeliveryRepository extends JpaRepository<NotificationEmailDelivery, Long> {

    @Modifying
    @Query(value = """
        INSERT INTO notification_email_delivery (notification_id, user_id, status, attempt_count, next_attempt_at)
        VALUES (:notificationId, :userId, 'PENDING', 0, NOW())
        ON CONFLICT (notification_id) DO NOTHING
        """, nativeQuery = true)
    int insertPendingIfAbsent(@Param("notificationId") Long notificationId, @Param("userId") Long userId);

    @Query(value = """
        SELECT *
        FROM notification_email_delivery
        WHERE status = 'PENDING'
          AND next_attempt_at <= :now
        ORDER BY next_attempt_at ASC, id ASC
        LIMIT :batchSize
        FOR UPDATE SKIP LOCKED
        """, nativeQuery = true)
    List<NotificationEmailDelivery> findDuePendingForUpdate(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize
    );
}
