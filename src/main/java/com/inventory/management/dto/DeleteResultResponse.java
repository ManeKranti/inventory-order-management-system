package com.inventory.management.dto;

/**
 * The answer to deleting a product. permanentlyDeleted is false when the product was only hidden
 * because it has stock history or order history.
 */
public class DeleteResultResponse {

    private final boolean permanentlyDeleted;
    private final String message;

    public DeleteResultResponse(boolean permanentlyDeleted, String message) {
        this.permanentlyDeleted = permanentlyDeleted;
        this.message = message;
    }

    public boolean isPermanentlyDeleted() {
        return permanentlyDeleted;
    }

    public String getMessage() {
        return message;
    }
}