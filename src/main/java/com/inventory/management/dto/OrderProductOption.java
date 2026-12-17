package com.inventory.management.dto;

import java.math.BigDecimal;

/**
 * A product the order form can offer: only active products that are in stock.
 */
public class OrderProductOption {

    private final Long id;
    private final String label;
    private final BigDecimal sellingPrice;
    private final int quantity;

    public OrderProductOption(Long id, String label, BigDecimal sellingPrice, int quantity) {
        this.id = id;
        this.label = label;
        this.sellingPrice = sellingPrice;
        this.quantity = quantity;
    }

    public Long getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public BigDecimal getSellingPrice() {
        return sellingPrice;
    }

    public int getQuantity() {
        return quantity;
    }
}