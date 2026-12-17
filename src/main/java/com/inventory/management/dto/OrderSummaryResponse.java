package com.inventory.management.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.inventory.management.entity.OrderStatus;

/**
 * One row of the order list.
 */
public class OrderSummaryResponse {

    private final Long id;
    private final String orderNumber;
    private final LocalDateTime orderDate;
    private final Long customerId;
    private final String customerName;
    private final OrderStatus status;
    private final BigDecimal totalAmount;
    private final String createdByName;

    public OrderSummaryResponse(Long id, String orderNumber, LocalDateTime orderDate, Long customerId,
                                String customerName, OrderStatus status, BigDecimal totalAmount,
                                String createdByName) {
        this.id = id;
        this.orderNumber = orderNumber;
        this.orderDate = orderDate;
        this.customerId = customerId;
        this.customerName = customerName;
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

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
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