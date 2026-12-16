package com.fintrack.apiservice.category.controller;

import com.fintrack.apiservice.category.dto.CategoryCreateRequest;
import com.fintrack.apiservice.category.dto.CategoryResponse;
import com.fintrack.apiservice.category.service.CategoryService;
import com.fintrack.apiservice.auth.dto.AuthenticatedUserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
@Tag(
        name = "Categories",
        description = "Read and manage system and per-user transaction categories"
)
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @Operation(summary = "List visible categories")
    @ApiResponse(responseCode = "200", description = "Categories returned successfully")
    public ResponseEntity<List<CategoryResponse>> getCategories(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        return ResponseEntity.ok(categoryService.getCategories(principal.getUserId()));
    }

    @PostMapping
    @Operation(summary = "Create a custom user category")
    @ApiResponse(responseCode = "201", description = "Category created successfully")
    public ResponseEntity<CategoryResponse> createCategory(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @Valid @RequestBody CategoryCreateRequest request
    ) {
        CategoryResponse created = categoryService.createCategory(principal.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{categoryId}")
    @Operation(summary = "Delete a custom user category")
    @ApiResponse(responseCode = "204", description = "Category deleted successfully")
    public ResponseEntity<Void> deleteCategory(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable Long categoryId
    ) {
        categoryService.deleteCategory(principal.getUserId(), categoryId);
        return ResponseEntity.noContent().build();
    }
}
