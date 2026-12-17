package com.inventory.management.entity;

/**
 * The possible states of an order. These match the CHECK constraint in the orders table.
 */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    SHIPPED,
    DELIVERED,
    CANCELLED
}