package com.inventory.management.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * A customer's orders (newest first) with two totals.
 * totalSpent does not include cancelled orders.
 */
public class CustomerOrderHistoryResponse {

    private final List<CustomerOrderResponse> orders;
    private final int totalOrders;
    private final BigDecimal totalSpent;

    public CustomerOrderHistoryResponse(List<CustomerOrderResponse> orders, int totalOrders, BigDecimal totalSpent) {
        this.orders = orders;
        this.totalOrders = totalOrders;
        this.totalSpent = totalSpent;
    }

    public List<CustomerOrderResponse> getOrders() {
        return orders;
    }

    public int getTotalOrders() {
        return totalOrders;
    }

    public BigDecimal getTotalSpent() {
        return totalSpent;
    }
}