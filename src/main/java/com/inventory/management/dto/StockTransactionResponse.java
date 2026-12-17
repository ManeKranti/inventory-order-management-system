package com.inventory.management.dto;

import java.time.LocalDateTime;

import com.inventory.management.entity.TransactionType;

/**
 * One row of stock history, including the product's SKU and name.
 * orderNumber is null when the stock change did not come from an order.
 */
public class StockTransactionResponse {

    private final Long id;
    private final Long productId;
    private final String productSku;
    private final String productName;
    private final boolean productActive;
    private final TransactionType transactionType;
    private final int quantityChange;
    private final int quantityBefore;
    private final int quantityAfter;
    private final String reason;
    private final String performedByName;
    private final String orderNumber;
    private final LocalDateTime createdAt;

    public StockTransactionResponse(Long id, Long productId, String productSku, String productName,
                                    boolean productActive, TransactionType transactionType,
                                    int quantityChange, int quantityBefore, int quantityAfter,
                                    String reason, String performedByName, String orderNumber,
                                    LocalDateTime createdAt) {
        this.id = id;
        this.productId = productId;
        this.productSku = productSku;
        this.productName = productName;
        this.productActive = productActive;
        this.transactionType = transactionType;
        this.quantityChange = quantityChange;
        this.quantityBefore = quantityBefore;
        this.quantityAfter = quantityAfter;
        this.reason = reason;
        this.performedByName = performedByName;
        this.orderNumber = orderNumber;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public String getProductSku() {
        return productSku;
    }

    public String getProductName() {
        return productName;
    }

    public boolean isProductActive() {
        return productActive;
    }

    public TransactionType getTransactionType() {
        return transactionType;
    }

    public int getQuantityChange() {
        return quantityChange;
    }

    public int getQuantityBefore() {
        return quantityBefore;
    }

    public int getQuantityAfter() {
        return quantityAfter;
    }

    public String getReason() {
        return reason;
    }

    public String getPerformedByName() {
        return performedByName;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}