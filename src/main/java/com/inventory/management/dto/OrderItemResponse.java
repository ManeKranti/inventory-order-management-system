package com.inventory.management.dto;

import java.math.BigDecimal;

/**
 * One product line of an order, as shown on the order details page.
 */
public class OrderItemResponse {

    private final Long id;
    private final Long productId;
    private final String productSku;
    private final String productName;
    private final boolean productActive;
    private final int quantity;
    private final BigDecimal unitPrice;
    private final BigDecimal lineTotal;

    public OrderItemResponse(Long id, Long productId, String productSku, String productName,
                             boolean productActive, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
        this.id = id;
        this.productId = productId;
        this.productSku = productSku;
        this.productName = productName;
        this.productActive = productActive;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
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

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }
}