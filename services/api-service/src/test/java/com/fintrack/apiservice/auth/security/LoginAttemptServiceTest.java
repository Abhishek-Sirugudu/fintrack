package com.fintrack.apiservice.auth.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginAttemptServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Test
    void recordFailureBlocksAfterMaxAttemptsEvenWhenRedisIsUnavailable() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString()))
                .thenThrow(new DataAccessResourceFailureException("Redis down"));
        when(valueOperations.get(anyString()))
                .thenThrow(new DataAccessResourceFailureException("Redis down"));

        LoginAttemptService service = new LoginAttemptService(redisTemplate, 3, Duration.ofMinutes(15));

        assertThat(service.isBlocked("alice")).isFalse();
        service.recordFailure("alice");
        service.recordFailure("alice");
        assertThat(service.isBlocked("alice")).isFalse();
        service.recordFailure("alice");
        assertThat(service.isBlocked("alice")).isTrue();

        service.clearFailures("alice");
        assertThat(service.isBlocked("alice")).isFalse();
    }
}
