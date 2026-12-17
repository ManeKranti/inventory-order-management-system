package com.inventory.management.exception;

/**
 * Thrown when an action is not allowed by a business rule
 * (for example deleting a category that still has products, or removing too much stock).
 * The field name tells the controller where to show the message on a form. It can be null.
 */
public class BusinessRuleException extends RuntimeException {

    private final String field;

    public BusinessRuleException(String message) {
        this(null, message);
    }

    public BusinessRuleException(String field, String message) {
        super(message);
        this.field = field;
    }

    /** The form field the message belongs to, or null when it belongs to the whole form. */
    public String getField() {
        return field;
    }
}