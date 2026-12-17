package com.inventory.management.dto;

/**
 * A product whose stock has reached its minimum level.
 * shortfall is how many units are missing to reach the minimum level.
 */
public class LowStockProductResponse {

    private final Long id;
    private final String sku;
    private final String name;
    private final String categoryName;
    private final String supplierName;
    private final int quantity;
    private final int minStockLevel;
    private final int shortfall;

    public LowStockProductResponse(Long id, String sku, String name, String categoryName, String supplierName,
                                   int quantity, int minStockLevel, int shortfall) {
        this.id = id;
        this.sku = sku;
        this.name = name;
        this.categoryName = categoryName;
        this.supplierName = supplierName;
        this.quantity = quantity;
        this.minStockLevel = minStockLevel;
        this.shortfall = shortfall;
    }

    public Long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getMinStockLevel() {
        return minStockLevel;
    }

    public int getShortfall() {
        return shortfall;
    }
}