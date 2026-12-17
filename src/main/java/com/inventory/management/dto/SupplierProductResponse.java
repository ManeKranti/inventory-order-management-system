package com.inventory.management.dto;

/**
 * A short product line shown on the supplier details page.
 */
public class SupplierProductResponse {

    private final Long id;
    private final String sku;
    private final String name;
    private final int quantity;
    private final int minStockLevel;
    private final boolean lowStock;

    public SupplierProductResponse(Long id, String sku, String name, int quantity,
                                   int minStockLevel, boolean lowStock) {
        this.id = id;
        this.sku = sku;
        this.name = name;
        this.quantity = quantity;
        this.minStockLevel = minStockLevel;
        this.lowStock = lowStock;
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

    public int getQuantity() {
        return quantity;
    }

    public int getMinStockLevel() {
        return minStockLevel;
    }

    public boolean isLowStock() {
        return lowStock;
    }
}