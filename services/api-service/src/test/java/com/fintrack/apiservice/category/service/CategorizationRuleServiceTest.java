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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategorizationRuleServiceTest {

    @Mock
    private CategorizationRuleRepository ruleRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @InjectMocks
    private CategorizationRuleService service;

    @Test
    void createRuleSavesPerUserRuleAndEvictsUserCache() {
        Category category = Category.createForUser(7L, "Pets");
        ReflectionTestUtils.setField(category, "id", 15L);

        CategorizationRuleCreateRequest request = new CategorizationRuleCreateRequest();
        ReflectionTestUtils.setField(request, "merchantPattern", "chewy");
        ReflectionTestUtils.setField(request, "categoryId", 15L);
        ReflectionTestUtils.setField(request, "priority", 25);

        when(ruleRepository.existsByUserIdAndMerchantPatternIgnoreCase(7L, "CHEWY")).thenReturn(false);
        when(categoryRepository.findById(15L)).thenReturn(Optional.of(category));
        when(ruleRepository.save(any(CategorizationRule.class))).thenAnswer(inv -> {
            CategorizationRule saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 99L);
            return saved;
        });

        CategorizationRuleResponse response = service.createRule(7L, request);

        assertThat(response.id()).isEqualTo(99L);
        assertThat(response.merchantPattern()).isEqualTo("CHEWY");
        assertThat(response.categoryId()).isEqualTo(15L);
        assertThat(response.systemRule()).isFalse();
        verify(redisTemplate).delete("fintrack:categorization-rules:v1:user:7");
    }

    @Test
    void createRuleRejectsAnotherUsersCategory() {
        Category otherUsersCategory = Category.createForUser(999L, "Private");
        ReflectionTestUtils.setField(otherUsersCategory, "id", 15L);

        CategorizationRuleCreateRequest request = new CategorizationRuleCreateRequest();
        ReflectionTestUtils.setField(request, "merchantPattern", "chewy");
        ReflectionTestUtils.setField(request, "categoryId", 15L);

        when(ruleRepository.existsByUserIdAndMerchantPatternIgnoreCase(7L, "CHEWY")).thenReturn(false);
        when(categoryRepository.findById(15L)).thenReturn(Optional.of(otherUsersCategory));

        assertThatThrownBy(() -> service.createRule(7L, request))
                .isInstanceOf(CategoryNotFoundException.class);
    }

    @Test
    void createRuleRejectsDuplicatePatternForUser() {
        CategorizationRuleCreateRequest request = new CategorizationRuleCreateRequest();
        ReflectionTestUtils.setField(request, "merchantPattern", "chewy");
        ReflectionTestUtils.setField(request, "categoryId", 15L);

        when(ruleRepository.existsByUserIdAndMerchantPatternIgnoreCase(7L, "CHEWY")).thenReturn(true);

        assertThatThrownBy(() -> service.createRule(7L, request))
                .isInstanceOf(CategoryConflictException.class);
    }

    @Test
    void deleteRuleDeletesOwnedRuleAndEvictsCache() {
        Category category = Category.createForUser(7L, "Pets");
        CategorizationRule rule = CategorizationRule.createForUser(7L, "CHEWY", category, 50);
        ReflectionTestUtils.setField(rule, "id", 99L);

        when(ruleRepository.findByIdAndUserId(99L, 7L)).thenReturn(Optional.of(rule));

        service.deleteRule(7L, 99L);

        verify(ruleRepository).delete(rule);
        verify(redisTemplate).delete("fintrack:categorization-rules:v1:user:7");
    }

    @Test
    void deleteRuleThrowsWhenNotOwnedByUser() {
        when(ruleRepository.findByIdAndUserId(99L, 7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteRule(7L, 99L))
                .isInstanceOf(CategorizationRuleNotFoundException.class);
    }
}
