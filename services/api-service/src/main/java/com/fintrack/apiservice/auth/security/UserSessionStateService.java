package com.fintrack.apiservice.auth.security;

import com.fintrack.apiservice.auth.dto.AuthenticatedUserPrincipal;
import com.fintrack.apiservice.user.entity.FintrackUser;
import com.fintrack.apiservice.user.entity.Role;
import com.fintrack.apiservice.user.repository.FintrackUserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

@Slf4j
@Service
public class UserSessionStateService {

    private static final String KEY_PREFIX = "fintrack:user-session-state:v1:";
    private static final Duration CACHE_TTL = Duration.ofSeconds(30);

    private final FintrackUserRepository userRepository;
    private final StringRedisTemplate redisTemplate;

    public UserSessionStateService(
            FintrackUserRepository userRepository,
            StringRedisTemplate redisTemplate
    ) {
        this.userRepository = userRepository;
        this.redisTemplate = redisTemplate;
    }

    public boolean isSessionActiveAndCurrent(AuthenticatedUserPrincipal principal) {
        if (principal == null || principal.getUserId() == null) {
            return false;
        }
        Optional<SessionState> state = loadState(principal.getUserId());
        if (state.isEmpty()) {
            return false;
        }
        SessionState current = state.get();
        return current.active()
                && current.role() == principal.getRole()
                && current.tokenVersion() == principal.getTokenVersion();
    }

    public void evict(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            redisTemplate.delete(KEY_PREFIX + userId);
        } catch (DataAccessException exception) {
            log.warn("Failed to evict session state cache for userId={}", userId, exception);
        }
    }

    private Optional<SessionState> loadState(Long userId) {
        String key = KEY_PREFIX + userId;
        try {
            String cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                Optional<SessionState> parsed = parse(cached);
                if (parsed.isPresent()) {
                    return parsed;
                }
            }
        } catch (DataAccessException exception) {
            log.warn("Redis read failed for session state userId={}; falling back to DB", userId, exception);
        }

        Optional<FintrackUser> user = userRepository.findById(userId);
        if (user.isEmpty()) {
            return Optional.empty();
        }
        FintrackUser found = user.get();
        boolean active = found.isActive() && found.getErasedAt() == null;
        SessionState state = new SessionState(active, found.getRole(), found.getTokenVersion());
        try {
            redisTemplate.opsForValue().set(key, serialize(state), CACHE_TTL);
        } catch (DataAccessException exception) {
            log.warn("Redis write failed for session state userId={}", userId, exception);
        }
        return Optional.of(state);
    }

    private String serialize(SessionState state) {
        return state.active() + ":" + state.role().name() + ":" + state.tokenVersion();
    }

    private Optional<SessionState> parse(String raw) {
        String[] parts = raw.split(":");
        if (parts.length != 3) {
            return Optional.empty();
        }
        try {
            return Optional.of(new SessionState(
                    Boolean.parseBoolean(parts[0]),
                    Role.valueOf(parts[1]),
                    Integer.parseInt(parts[2])
            ));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private record SessionState(boolean active, Role role, int tokenVersion) {
    }
}
