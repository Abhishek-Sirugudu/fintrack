package com.fintrack.apiservice.category.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "category")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "user_id")
    private Long userId;

    public static Category createForUser(Long userId, String name) {
        Category category = new Category();
        category.userId = userId;
        category.name = name;
        return category;
    }

    public boolean isSystem() {
        return userId == null;
    }
}