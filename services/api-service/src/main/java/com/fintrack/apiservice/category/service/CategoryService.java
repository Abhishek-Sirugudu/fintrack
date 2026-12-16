package com.fintrack.apiservice.category.service;

import com.fintrack.apiservice.category.dto.CategoryCreateRequest;
import com.fintrack.apiservice.category.dto.CategoryResponse;
import com.fintrack.apiservice.category.entity.Category;
import com.fintrack.apiservice.category.exception.CategoryConflictException;
import com.fintrack.apiservice.category.exception.CategoryNotFoundException;
import com.fintrack.apiservice.category.mapper.CategoryMapper;
import com.fintrack.apiservice.category.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;

    public CategoryService(CategoryRepository categoryRepository, CategoryMapper categoryMapper) {
        this.categoryRepository = categoryRepository;
        this.categoryMapper = categoryMapper;
    }

    public List<CategoryResponse> getCategories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(categoryMapper::toResponse)
                .toList();
    }

    public List<CategoryResponse> getCategories(Long userId) {
        return categoryRepository.findAllVisibleToUser(userId).stream()
                .map(categoryMapper::toResponse)
                .toList();
    }

    @Transactional
    public CategoryResponse createCategory(Long userId, CategoryCreateRequest request) {
        String trimmedName = request.getName().trim();
        if (categoryRepository.existsVisibleToUserByNameIgnoreCase(userId, trimmedName)) {
            throw new CategoryConflictException("Category already exists");
        }
        Category saved = categoryRepository.save(Category.createForUser(userId, trimmedName));
        return categoryMapper.toResponse(saved);
    }

    @Transactional
    public void deleteCategory(Long userId, Long categoryId) {
        Category category = categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(CategoryNotFoundException::new);
        categoryRepository.delete(category);
    }
}
