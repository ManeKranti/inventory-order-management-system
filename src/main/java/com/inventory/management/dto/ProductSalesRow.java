package com.inventory.management.dto;

import java.math.BigDecimal;

/**
 * Sales of one product in a date range.
 */
public class ProductSalesRow {

    private final Long productId;
    private final String sku;
    private final String name;
    private final String categoryName;
    private final long quantitySold;
    private final long orderCount;
    private final BigDecimal revenue;

    public ProductSalesRow(Long productId, String sku, String name, String categoryName,
                           long quantitySold, long orderCount, BigDecimal revenue) {
        this.productId = productId;
        this.sku = sku;
        this.name = name;
        this.categoryName = categoryName;
        this.quantitySold = quantitySold;
        this.orderCount = orderCount;
        this.revenue = revenue;
    }

    public Long getProductId() {
        return productId;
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

    public long getQuantitySold() {
        return quantitySold;
    }

    public long getOrderCount() {
        return orderCount;
    }

    public BigDecimal getRevenue() {
        return revenue;
    }
}