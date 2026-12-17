package com.inventory.management.dto;

import java.math.BigDecimal;

import com.inventory.management.entity.OrderStatus;

/**
 * The number and the total amount of the orders of one status (order history report).
 */
public class StatusSummaryRow {

    private final OrderStatus status;
    private final long count;
    private final BigDecimal total;

    public StatusSummaryRow(OrderStatus status, long count, BigDecimal total) {
        this.status = status;
        this.count = count;
        this.total = total;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public long getCount() {
        return count;
    }

    public BigDecimal getTotal() {
        return total;
    }
}