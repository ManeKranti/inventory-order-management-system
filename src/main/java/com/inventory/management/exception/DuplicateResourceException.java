package com.inventory.management.exception;

/**
 * Thrown when a value that must be unique (such as a SKU, phone number or email) already exists.
 * The field name tells the controller where to show the message on the form. It can be null.
 */
public class DuplicateResourceException extends RuntimeException {

    private final String field;

    public DuplicateResourceException(String message) {
        this(null, message);
    }

    public DuplicateResourceException(String field, String message) {
        super(message);
        this.field = field;
    }

    /** The form field that holds the duplicate value, or null when not known. */
    public String getField() {
        return field;
    }
}