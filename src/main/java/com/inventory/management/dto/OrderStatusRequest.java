package com.inventory.management.dto;

import com.inventory.management.entity.OrderStatus;

import jakarta.validation.constraints.NotNull;

/**
 * The body of PATCH /api/orders/{id}/status.
 */
public class OrderStatusRequest {

    @NotNull(message = "The status is required")
    private OrderStatus status;

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }
}