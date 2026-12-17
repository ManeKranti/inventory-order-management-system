package com.inventory.management.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Data typed into the Stock In and Stock Out forms.
 * The reason is optional for Stock In, and required for Stock Out (checked in StockService).
 */
public class StockMovementRequest {

    @NotNull(message = "Please select a product")
    private Long productId;

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    @Max(value = 1000000, message = "Quantity is too large")
    private Integer quantity;

    @Size(max = 255, message = "Reason must be at most 255 characters")
    private String reason;

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public String getReason() {
        return reason;
    }

    /** A blank reason becomes null. */
    public void setReason(String reason) {
        this.reason = (reason == null || reason.isBlank()) ? null : reason.trim();
    }
}