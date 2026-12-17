package com.inventory.management.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.inventory.management.entity.OrderStatus;

/**
 * One order in a customer's history.
 */
public class CustomerOrderResponse {

    private final Long id;
    private final String orderNumber;
    private final LocalDateTime orderDate;
    private final OrderStatus status;
    private final BigDecimal totalAmount;
    private final String createdByName;

    public CustomerOrderResponse(Long id, String orderNumber, LocalDateTime orderDate,
                                 OrderStatus status, BigDecimal totalAmount, String createdByName) {
        this.id = id;
        this.orderNumber = orderNumber;
        this.orderDate = orderDate;
        this.status = status;
        this.totalAmount = totalAmount;
        this.createdByName = createdByName;
    }

    public Long getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public LocalDateTime getOrderDate() {
        return orderDate;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getCreatedByName() {
        return createdByName;
    }
}