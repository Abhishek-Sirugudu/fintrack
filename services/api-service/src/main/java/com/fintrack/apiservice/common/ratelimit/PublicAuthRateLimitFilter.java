package com.fintrack.apiservice.common.ratelimit;

import com.fintrack.apiservice.common.dto.ErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class PublicAuthRateLimitFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(PublicAuthRateLimitFilter.class);

    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String REGISTER_PATH = "/api/v1/auth/register";
    private static final String REFRESH_PATH = "/api/v1/auth/refresh";
    private static final String FORGOT_PASSWORD_PATH = "/api/v1/auth/forgot-password";
    private static final String RESET_PASSWORD_PATH = "/api/v1/auth/reset-password";
    private static final String VERIFY_EMAIL_PATH = "/api/v1/auth/verify-email";
    private static final String RESEND_VERIFICATION_PATH = "/api/v1/auth/resend-verification";
    private static final String KEY_PREFIX = "fintrack:rate-limit:";
    private static final int MAX_FALLBACK_ENTRIES = 10_000;

    private final RedisFixedWindowRateLimiter rateLimiter;
    private final JsonMapper jsonMapper;
    private final ClientIpAddressResolver clientIpAddressResolver;
    private final int loginLimit;
    private final Duration loginWindow;
    private final int registrationLimit;
    private final Duration registrationWindow;
    private final int refreshLimit;
    private final Duration refreshWindow;
    private final int passwordResetLimit;
    private final Duration passwordResetWindow;

    private final Map<String, FallbackWindow> fallbackWindows = new ConcurrentHashMap<>();

    public PublicAuthRateLimitFilter(RedisFixedWindowRateLimiter rateLimiter,
                                     JsonMapper jsonMapper,
                                     ClientIpAddressResolver clientIpAddressResolver,
                                     int loginLimit,
                                     Duration loginWindow,
                                     int registrationLimit,
                                     Duration registrationWindow) {
        this(
                rateLimiter,
                jsonMapper,
                clientIpAddressResolver,
                loginLimit,
                loginWindow,
                registrationLimit,
                registrationWindow,
                30,
                Duration.ofMinutes(1),
                5,
                Duration.ofMinutes(15)
        );
    }

    public PublicAuthRateLimitFilter(RedisFixedWindowRateLimiter rateLimiter,
                                     JsonMapper jsonMapper,
                                     ClientIpAddressResolver clientIpAddressResolver,
                                     int loginLimit,
                                     Duration loginWindow,
                                     int registrationLimit,
                                     Duration registrationWindow,
                                     int refreshLimit,
                                     Duration refreshWindow,
                                     int passwordResetLimit,
                                     Duration passwordResetWindow) {
        this.rateLimiter = rateLimiter;
        this.jsonMapper = jsonMapper;
        this.clientIpAddressResolver = clientIpAddressResolver;
        this.loginLimit = loginLimit;
        this.loginWindow = loginWindow;
        this.registrationLimit = registrationLimit;
        this.registrationWindow = registrationWindow;
        this.refreshLimit = refreshLimit;
        this.refreshWindow = refreshWindow;
        this.passwordResetLimit = passwordResetLimit;
        this.passwordResetWindow = passwordResetWindow;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }
        return resolveRule(request.getRequestURI()) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        RateRule rule = resolveRule(request.getRequestURI());
        if (rule == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String key = KEY_PREFIX + rule.operation() + ":" + clientIpAddressResolver.resolve(request);

        RateLimitDecision decision;
        try {
            decision = rateLimiter.evaluate(key, rule.limit(), rule.window());
        } catch (DataAccessException exception) {
            LOGGER.warn("Redis was unavailable while evaluating the {} rate limit; enforcing in-memory fallback", rule.operation());
            decision = evaluateFallback(key, rule.limit(), rule.window());
        }

        addRateLimitHeaders(response, rule.limit(), decision);

        if (decision.isAllowed()) {
            filterChain.doFilter(request, response);
            return;
        }

        writeTooManyRequestsResponse(response, decision);
    }

    private RateRule resolveRule(String requestPath) {
        if (LOGIN_PATH.equals(requestPath)) {
            return new RateRule("login", loginLimit, loginWindow);
        }
        if (REGISTER_PATH.equals(requestPath)) {
            return new RateRule("registration", registrationLimit, registrationWindow);
        }
        if (REFRESH_PATH.equals(requestPath)) {
            return new RateRule("refresh", refreshLimit, refreshWindow);
        }
        if (FORGOT_PASSWORD_PATH.equals(requestPath)
                || RESET_PASSWORD_PATH.equals(requestPath)
                || VERIFY_EMAIL_PATH.equals(requestPath)
                || RESEND_VERIFICATION_PATH.equals(requestPath)) {
            return new RateRule("account-recovery", passwordResetLimit, passwordResetWindow);
        }
        return null;
    }

    private RateLimitDecision evaluateFallback(String key, int limit, Duration window) {
        Instant now = Instant.now();
        if (fallbackWindows.size() >= MAX_FALLBACK_ENTRIES) {
            fallbackWindows.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        }

        FallbackWindow bucket = fallbackWindows.compute(key, (k, existing) -> {
            if (existing == null || !existing.expiresAt().isAfter(now)) {
                return new FallbackWindow(new AtomicLong(1), now.plus(window));
            }
            existing.count().incrementAndGet();
            return existing;
        });

        long count = bucket.count().get();
        boolean allowed = count <= limit;
        long remaining = Math.max(0, limit - count);
        long resetAfterSeconds = Math.max(1, Duration.between(now, bucket.expiresAt()).toSeconds());
        return new RateLimitDecision(allowed, count, remaining, resetAfterSeconds);
    }

    private void addRateLimitHeaders(HttpServletResponse response, int limit, RateLimitDecision decision) {
        response.setHeader("X-RateLimit-Limit", Integer.toString(limit));
        response.setHeader("X-RateLimit-Remaining", Long.toString(decision.getRemaining()));
        response.setHeader("X-RateLimit-Reset", Long.toString(decision.getResetAfterSeconds()));
    }

    private void writeTooManyRequestsResponse(HttpServletResponse response, RateLimitDecision decision) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(decision.getResetAfterSeconds()));

        ErrorResponse error = new ErrorResponse(
                HttpStatus.TOO_MANY_REQUESTS.value(),
                "Too many requests. Try again later.",
                Map.of()
        );
        response.getWriter().write(jsonMapper.writeValueAsString(error));
    }

    private record RateRule(String operation, int limit, Duration window) {
    }

    private record FallbackWindow(AtomicLong count, Instant expiresAt) {
    }
}
