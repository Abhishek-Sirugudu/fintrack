package com.fintrack.apiservice.auth.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
public class LoginAttemptService {

    private static final String KEY_PREFIX = "fintrack:login-attempts:v1:";
    private static final int MAX_FALLBACK_ENTRIES = 10_000;

    private final StringRedisTemplate redisTemplate;
    private final int maxAttempts;
    private final Duration lockWindow;
    private final Map<String, FallbackBucket> fallbackBuckets = new ConcurrentHashMap<>();

    public LoginAttemptService(
            StringRedisTemplate redisTemplate,
            @Value("${fintrack.auth.login-throttle.max-attempts:5}") int maxAttempts,
            @Value("${fintrack.auth.login-throttle.lock-window:15m}") Duration lockWindow
    ) {
        this.redisTemplate = redisTemplate;
        this.maxAttempts = maxAttempts;
        this.lockWindow = lockWindow;
    }

    public boolean isBlocked(String username) {
        String key = normalizeKey(username);
        try {
            String value = redisTemplate.opsForValue().get(key);
            if (value != null && Integer.parseInt(value) >= maxAttempts) {
                return true;
            }
        } catch (DataAccessException | NumberFormatException exception) {
            log.warn("Redis unavailable checking login attempts for key={}; checking fallback", key);
        }
        FallbackBucket bucket = fallbackBuckets.get(key);
        if (bucket == null || bucket.expiresAt().isBefore(Instant.now())) {
            fallbackBuckets.remove(key);
            return false;
        }
        return bucket.count().get() >= maxAttempts;
    }

    public void recordFailure(String username) {
        String key = normalizeKey(username);
        try {
            Long attempts = redisTemplate.opsForValue().increment(key);
            if (attempts != null && attempts == 1L) {
                redisTemplate.expire(key, lockWindow);
            }
        } catch (DataAccessException exception) {
            log.warn("Redis unavailable recording login failure for key={}; using fallback", key);
        }

        if (fallbackBuckets.size() >= MAX_FALLBACK_ENTRIES) {
            Instant now = Instant.now();
            fallbackBuckets.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));
        }
        Instant now = Instant.now();
        fallbackBuckets.compute(key, (k, existing) -> {
            if (existing == null || existing.expiresAt().isBefore(now)) {
                return new FallbackBucket(new AtomicInteger(1), now.plus(lockWindow));
            }
            existing.count().incrementAndGet();
            return existing;
        });
    }

    public void clearFailures(String username) {
        String key = normalizeKey(username);
        fallbackBuckets.remove(key);
        try {
            redisTemplate.delete(key);
        } catch (DataAccessException exception) {
            log.warn("Redis unavailable clearing login attempts for key={}", key);
        }
    }

    private String normalizeKey(String username) {
        String normalized = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        return KEY_PREFIX + normalized;
    }

    private record FallbackBucket(AtomicInteger count, Instant expiresAt) {
    }
}
