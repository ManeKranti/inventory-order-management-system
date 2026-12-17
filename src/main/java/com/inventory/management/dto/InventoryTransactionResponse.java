package com.inventory.management.dto;

import java.time.LocalDateTime;

import com.inventory.management.entity.TransactionType;

/**
 * One row of stock history sent to the pages.
 * orderNumber is empty when the stock change did not come from an order.
 */
public class InventoryTransactionResponse {

    private final Long id;
    private final TransactionType transactionType;
    private final int quantityChange;
    private final int quantityBefore;
    private final int quantityAfter;
    private final String reason;
    private final String performedByName;
    private final String orderNumber;
    private final LocalDateTime createdAt;

    public InventoryTransactionResponse(Long id, TransactionType transactionType, int quantityChange,
                                        int quantityBefore, int quantityAfter, String reason,
                                        String performedByName, String orderNumber, LocalDateTime createdAt) {
        this.id = id;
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