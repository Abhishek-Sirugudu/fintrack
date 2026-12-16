package com.fintrack.workerservice.category.cache;

import com.fintrack.workerservice.category.cache.model.CachedCategorizationRule;
import com.fintrack.workerservice.category.cache.model.CategorizationRuleCacheSnapshot;
import com.fintrack.workerservice.category.entity.Category;
import com.fintrack.workerservice.category.repository.CategoryRepository;
import com.fintrack.workerservice.category.repository.CategorizationRuleRepository;
import com.fintrack.workerservice.category.util.MerchantNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;

@Component
public class CategorizationRuleCache {

    private static final Logger LOGGER = LoggerFactory.getLogger(CategorizationRuleCache.class);
    private static final String CACHE_KEY = "fintrack:categorization-rules:v1";
    private static final String USER_CACHE_KEY_PREFIX = "fintrack:categorization-rules:v1:user:";
    private static final String FALLBACK_CATEGORY_NAME = "Other";

    private final StringRedisTemplate redisTemplate;
    private final JsonMapper jsonMapper;
    private final CategorizationRuleRepository categorizationRuleRepository;
    private final CategoryRepository categoryRepository;
    private final CategorizationRuleCacheMetrics metrics;
    private final Duration cacheTtl;

    public CategorizationRuleCache(
            StringRedisTemplate redisTemplate,
            JsonMapper jsonMapper,
            CategorizationRuleRepository categorizationRuleRepository,
            CategoryRepository categoryRepository,
            CategorizationRuleCacheMetrics metrics,
            @Value("${fintrack.redis.categorization-rules-ttl}") Duration cacheTtl
    ) {
        this.redisTemplate = redisTemplate;
        this.jsonMapper = jsonMapper;
        this.categorizationRuleRepository = categorizationRuleRepository;
        this.categoryRepository = categoryRepository;
        this.metrics = metrics;
        this.cacheTtl = cacheTtl;
    }

    public CategorizationRuleCacheSnapshot getSnapshot() {
        return getSnapshot(null);
    }

    public CategorizationRuleCacheSnapshot getSnapshot(Long userId) {
        String cacheKey = cacheKeyFor(userId);
        CategorizationRuleCacheSnapshot cachedSnapshot = readFromRedis(cacheKey);

        if (cachedSnapshot != null) {
            metrics.recordHit();
            LOGGER.debug("Categorization-rule cache hit: userId={}", userId);
            return cachedSnapshot;
        }

        metrics.recordMiss();
        LOGGER.debug("Categorization-rule cache miss: userId={}", userId);

        CategorizationRuleCacheSnapshot databaseSnapshot = loadFromDatabase(userId);
        writeToRedis(cacheKey, databaseSnapshot);

        return databaseSnapshot;
    }

    private String cacheKeyFor(Long userId) {
        return userId == null ? CACHE_KEY : USER_CACHE_KEY_PREFIX + userId;
    }

    private CategorizationRuleCacheSnapshot readFromRedis(String cacheKey) {
        try {
            String cachedJson = redisTemplate.opsForValue().get(cacheKey);

            if (cachedJson == null) {
                return null;
            }

            try {
                return jsonMapper.readValue(cachedJson, CategorizationRuleCacheSnapshot.class);
            } catch (JacksonException exception) {
                metrics.recordDeserializationError();
                LOGGER.warn("Cached categorization rules could not be deserialized; rebuilding the cache");
                evictKey(cacheKey);
                return null;
            }
        } catch (DataAccessException exception) {
            metrics.recordRedisReadError();
            LOGGER.warn("Redis read failed; using PostgreSQL categorization rules: {}", exception.getMessage());
            return null;
        }
    }

    private CategorizationRuleCacheSnapshot loadFromDatabase(Long userId) {
        Category fallbackCategory = categoryRepository
                .findByUserIdIsNullAndNameIgnoreCase(FALLBACK_CATEGORY_NAME)
                .or(() -> categoryRepository.findByNameIgnoreCase(FALLBACK_CATEGORY_NAME))
                .orElseThrow(() -> new IllegalStateException("Required fallback category 'Other' is missing"));

        List<CachedCategorizationRule> cachedRules = new java.util.ArrayList<>();

        if (userId != null) {
            categorizationRuleRepository
                    .findAllByUserIdAndActiveTrueOrderByPriorityAscIdAsc(userId)
                    .stream()
                    .map(this::toCachedRule)
                    .forEach(cachedRules::add);
        }

        categorizationRuleRepository
                .findAllByUserIdIsNullAndActiveTrueOrderByPriorityAscIdAsc()
                .stream()
                .map(this::toCachedRule)
                .forEach(cachedRules::add);

        return new CategorizationRuleCacheSnapshot(fallbackCategory.getId(), List.copyOf(cachedRules));
    }

    private CachedCategorizationRule toCachedRule(com.fintrack.workerservice.category.entity.CategorizationRule rule) {
        return new CachedCategorizationRule(
                rule.getId(),
                MerchantNormalizer.normalize(rule.getMerchantPattern()),
                rule.getCategoryId(),
                rule.getPriority()
        );
    }

    private void writeToRedis(String cacheKey, CategorizationRuleCacheSnapshot snapshot) {
        try {
            String serializedSnapshot = jsonMapper.writeValueAsString(snapshot);
            redisTemplate.opsForValue().set(cacheKey, serializedSnapshot, cacheTtl);
        } catch (JacksonException exception) {
            metrics.recordSerializationError();
            LOGGER.warn("Categorization-rule snapshot could not be serialized; continuing without caching");
        } catch (DataAccessException exception) {
            metrics.recordRedisWriteError();
            LOGGER.warn("Redis write failed; continuing with PostgreSQL categorization rules: {}", exception.getMessage());
        }
    }

    public boolean evict() {
        return evictKey(CACHE_KEY);
    }

    public boolean evict(Long userId) {
        return evictKey(cacheKeyFor(userId));
    }

    private boolean evictKey(String cacheKey) {
        try {
            boolean deleted = Boolean.TRUE.equals(redisTemplate.delete(cacheKey));

            if (deleted) {
                LOGGER.info("Categorization-rule cache evicted: key={}", cacheKey);
            } else {
                LOGGER.debug("Categorization-rule cache was already empty: key={}", cacheKey);
            }

            return deleted;
        } catch (DataAccessException exception) {
            metrics.recordEvictionError();
            LOGGER.warn("Categorization-rule cache could not be evicted: {}", exception.getMessage());
            return false;
        }
    }
}