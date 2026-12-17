package com.inventory.management.exception;

/**
 * Thrown when something the user asked for does not exist (for example a wrong product id).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}