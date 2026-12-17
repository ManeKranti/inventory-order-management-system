package com.inventory.management.exception;

/**
 * Thrown when more units are requested than are in stock.
 * Stock can never become negative.
 */
public class InsufficientStockException extends BusinessRuleException {

    private final int availableQuantity;
    private final int requestedQuantity;

    public InsufficientStockException(String productName, int availableQuantity, int requestedQuantity) {
        super("quantity", "Insufficient stock for \"" + productName + "\": available "
                + availableQuantity + ", requested " + requestedQuantity);
        this.availableQuantity = availableQuantity;
        this.requestedQuantity = requestedQuantity;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }

    public int getRequestedQuantity() {
        return requestedQuantity;
    }
}