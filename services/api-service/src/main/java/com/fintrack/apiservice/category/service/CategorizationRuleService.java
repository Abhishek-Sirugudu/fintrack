package com.fintrack.apiservice.category.service;

import com.fintrack.apiservice.category.dto.CategorizationRuleCreateRequest;
import com.fintrack.apiservice.category.dto.CategorizationRuleResponse;
import com.fintrack.apiservice.category.entity.CategorizationRule;
import com.fintrack.apiservice.category.entity.Category;
import com.fintrack.apiservice.category.exception.CategorizationRuleNotFoundException;
import com.fintrack.apiservice.category.exception.CategoryConflictException;
import com.fintrack.apiservice.category.exception.CategoryNotFoundException;
import com.fintrack.apiservice.category.repository.CategorizationRuleRepository;
import com.fintrack.apiservice.category.repository.CategoryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@Transactional(readOnly = true)
public class CategorizationRuleService {

    private static final String USER_CACHE_KEY_PREFIX = "fintrack:categorization-rules:v1:user:";
    private static final int DEFAULT_PRIORITY = 50;

    private final CategorizationRuleRepository ruleRepository;
    private final CategoryRepository categoryRepository;
    private final StringRedisTemplate redisTemplate;

    public CategorizationRuleService(
            CategorizationRuleRepository ruleRepository,
            CategoryRepository categoryRepository,
            StringRedisTemplate redisTemplate
    ) {
        this.ruleRepository = ruleRepository;
        this.categoryRepository = categoryRepository;
        this.redisTemplate = redisTemplate;
    }

    public List<CategorizationRuleResponse> getRules(Long userId) {
        return ruleRepository.findAllVisibleToUser(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public CategorizationRuleResponse createRule(Long userId, CategorizationRuleCreateRequest request) {
        String normalizedPattern = request.getMerchantPattern().trim().toUpperCase(Locale.ROOT);
        if (ruleRepository.existsByUserIdAndMerchantPatternIgnoreCase(userId, normalizedPattern)) {
            throw new CategoryConflictException("Categorization rule pattern already exists");
        }
        Category category = categoryRepository.findById(request.getCategoryId())
                .filter(candidate -> candidate.isSystem() || userId.equals(candidate.getUserId()))
                .orElseThrow(CategoryNotFoundException::new);

        int priority = request.getPriority() > 0 ? request.getPriority() : DEFAULT_PRIORITY;
        CategorizationRule saved = ruleRepository.save(
                CategorizationRule.createForUser(userId, normalizedPattern, category, priority)
        );
        evictUserCache(userId);
        return toResponse(saved);
    }

    @Transactional
    public void deleteRule(Long userId, Long ruleId) {
        CategorizationRule rule = ruleRepository.findByIdAndUserId(ruleId, userId)
                .orElseThrow(CategorizationRuleNotFoundException::new);
        ruleRepository.delete(rule);
        evictUserCache(userId);
    }

    private void evictUserCache(Long userId) {
        try {
            redisTemplate.delete(USER_CACHE_KEY_PREFIX + userId);
        } catch (DataAccessException exception) {
            log.warn("Failed to evict categorization rule cache for userId={}", userId, exception);
        }
    }

    private CategorizationRuleResponse toResponse(CategorizationRule rule) {
        return new CategorizationRuleResponse(
                rule.getId(),
                rule.getMerchantPattern(),
                rule.getCategory().getId(),
                rule.getCategory().getName(),
                rule.getPriority(),
                rule.isActive(),
                rule.getUserId() == null
        );
    }
}
