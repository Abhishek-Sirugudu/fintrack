package com.fintrack.workerservice.category.service;

import com.fintrack.workerservice.category.cache.CategorizationRuleCache;
import com.fintrack.workerservice.category.cache.model.CachedCategorizationRule;
import com.fintrack.workerservice.category.cache.model.CategorizationRuleCacheSnapshot;
import com.fintrack.workerservice.category.util.MerchantNormalizer;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.regex.Pattern;

@Service
public class CategorizationService {

    private final CategorizationRuleCache categorizationRuleCache;

    public CategorizationService(CategorizationRuleCache categorizationRuleCache) {
        this.categorizationRuleCache = categorizationRuleCache;
    }

    public Long categorizeMerchant(String merchant) {
        return categorizeMerchant(merchant, categorizationRuleCache.getSnapshot());
    }

    public Long categorizeMerchant(String merchant, Long userId) {
        return categorizeMerchant(merchant, categorizationRuleCache.getSnapshot(userId));
    }

    public Long categorizeMerchant(String merchant, CategorizationRuleCacheSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "Categorization rule snapshot is required");

        String normalizedMerchant = MerchantNormalizer.normalize(merchant);

        return snapshot.getRules()
                .stream()
                .filter(rule -> matches(normalizedMerchant, rule))
                .map(CachedCategorizationRule::getCategoryId)
                .findFirst()
                .orElse(snapshot.getFallbackCategoryId());
    }

    private boolean matches(String normalizedMerchant, CachedCategorizationRule rule) {
        if (normalizedMerchant.isBlank()) {
            return false;
        }

        String normalizedPattern = rule.getNormalizedMerchantPattern();
        if (normalizedPattern.isBlank()) {
            return false;
        }

        Pattern wholeWordPattern = Pattern.compile("(?<![A-Z0-9])" + Pattern.quote(normalizedPattern) + "(?![A-Z0-9])");
        return wholeWordPattern.matcher(normalizedMerchant).find();
    }
}