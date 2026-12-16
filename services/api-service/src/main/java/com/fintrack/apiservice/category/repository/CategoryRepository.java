package com.fintrack.apiservice.category.repository;

import com.fintrack.apiservice.category.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByOrderByNameAsc();

    Optional<Category> findByNameIgnoreCase(String name);

    @Query("""
            SELECT category
            FROM Category category
            WHERE category.userId IS NULL
               OR category.userId = :userId
            ORDER BY category.name ASC
            """)
    List<Category> findAllVisibleToUser(@Param("userId") Long userId);

    @Query("""
            SELECT CASE WHEN COUNT(category) > 0 THEN true ELSE false END
            FROM Category category
            WHERE (category.userId IS NULL OR category.userId = :userId)
              AND LOWER(category.name) = LOWER(:name)
            """)
    boolean existsVisibleToUserByNameIgnoreCase(@Param("userId") Long userId, @Param("name") String name);

    Optional<Category> findByIdAndUserId(Long categoryId, Long userId);
}