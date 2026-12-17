package com.inventory.management.dto;

import java.math.BigDecimal;

/**
 * One product in the stock report. status is "OK", "LOW" or "OUT".
 * stockValue is the quantity at the purchase price, retailValue at the selling price.
 * shortfall and reorderCost tell how much is missing to reach the minimum level and what it costs.
 */
public class StockReportRow {

    private final Long productId;
    private final String sku;
    private final String name;
    private final String categoryName;
    private final String supplierName;
    private final int quantity;
    private final int minStockLevel;
    private final BigDecimal purchasePrice;
    private final BigDecimal sellingPrice;
    private final BigDecimal stockValue;
    private final BigDecimal retailValue;
    private final int shortfall;
    private final BigDecimal reorderCost;
    private final String status;

    public StockReportRow(Long productId, String sku, String name, String categoryName, String supplierName,
                          int quantity, int minStockLevel, BigDecimal purchasePrice, BigDecimal sellingPrice,
                          BigDecimal stockValue, BigDecimal retailValue, int shortfall, BigDecimal reorderCost,
                          String status) {
        this.productId = productId;
        this.sku = sku;
        this.name = name;
        this.categoryName = categoryName;
        this.supplierName = supplierName;
        this.quantity = quantity;
        this.minStockLevel = minStockLevel;
        this.purchasePrice = purchasePrice;
        this.sellingPrice = sellingPrice;
        this.stockValue = stockValue;
        this.retailValue = retailValue;
        this.shortfall = shortfall;
        this.reorderCost = reorderCost;
        this.status = status;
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

    public String getSupplierName() {
        return supplierName;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getMinStockLevel() {
        return minStockLevel;
    }

    public BigDecimal getPurchasePrice() {
        return purchasePrice;
    }

    public BigDecimal getSellingPrice() {
        return sellingPrice;
    }

    public BigDecimal getStockValue() {
        return stockValue;
    }

    public BigDecimal getRetailValue() {
        return retailValue;
    }

    public int getShortfall() {
        return shortfall;
    }

    public BigDecimal getReorderCost() {
        return reorderCost;
    }

    public String getStatus() {
        return status;
    }
}