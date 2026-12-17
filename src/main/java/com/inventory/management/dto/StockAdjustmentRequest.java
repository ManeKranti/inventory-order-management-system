package com.inventory.management.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Data typed into the Stock Adjustment form: the counted quantity and why it differs.
 */
public class StockAdjustmentRequest {

    @NotNull(message = "Please select a product")
    private Long productId;

    @NotNull(message = "The counted quantity is required")
    @Min(value = 0, message = "Quantity cannot be negative")
    @Max(value = 10000000, message = "Quantity is too large")
    private Integer newQuantity;

    @NotBlank(message = "Please enter a reason for the adjustment")
    @Size(max = 255, message = "Reason must be at most 255 characters")
    private String reason;

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public Integer getNewQuantity() {
        return newQuantity;
    }

    public void setNewQuantity(Integer newQuantity) {
        this.newQuantity = newQuantity;
    }

    public String getReason() {
        return reason;
    }

    /** A blank reason becomes null. */
    public void setReason(String reason) {
        this.reason = (reason == null || reason.isBlank()) ? null : reason.trim();
    }
}