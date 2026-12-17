package com.inventory.management.dto;

import java.time.LocalDateTime;

/**
 * Category data sent to the pages. productCount is the number of active products.
 */
public class CategoryResponse {

    private final Long id;
    private final String name;
    private final String description;
    private final long productCount;
    private final LocalDateTime createdAt;

    public CategoryResponse(Long id, String name, String description, long productCount, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.productCount = productCount;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public long getProductCount() {
        return productCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}