package com.inventory.management.dto;

import java.math.BigDecimal;

/**
 * One row of a sales report: one day (daily report) or one month (monthly report).
 */
public class SalesRow {

    private final String label;
    private final long orderCount;
    private final BigDecimal subtotal;
    private final BigDecimal discount;
    private final BigDecimal total;

    public SalesRow(String label, long orderCount, BigDecimal subtotal, BigDecimal discount, BigDecimal total) {
        this.label = label;
        this.orderCount = orderCount;
        this.subtotal = subtotal;
        this.discount = discount;
        this.total = total;
    }

    public String getLabel() {
        return label;
    }

    public long getOrderCount() {
        return orderCount;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public BigDecimal getTotal() {
        return total;
    }
}