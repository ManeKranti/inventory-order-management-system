package com.inventory.management.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Data typed into the order form: the customer, the product lines, a discount amount and notes.
 */
public class OrderRequest {

    @NotNull(message = "Please select a customer")
    private Long customerId;

    @DecimalMin(value = "0.00", message = "Discount cannot be negative")
    @Digits(integer = 10, fraction = 2, message = "Enter a valid amount (up to 2 decimal places)")
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Size(max = 255, message = "Notes must be at most 255 characters")
    private String notes;

    @NotEmpty(message = "Add at least one product to the order")
    @Size(max = 50, message = "An order can have at most 50 product lines")
    @Valid
    private List<OrderItemRequest> items = new ArrayList<>();

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        this.discountAmount = discountAmount;
    }

    public String getNotes() {
        return notes;
    }

    /** Blank notes become null. */
    public void setNotes(String notes) {
        this.notes = (notes == null || notes.isBlank()) ? null : notes.trim();
    }

    public List<OrderItemRequest> getItems() {
        return items;
    }

    public void setItems(List<OrderItemRequest> items) {
        this.items = items;
    }
}