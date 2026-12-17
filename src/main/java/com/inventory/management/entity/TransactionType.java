package com.inventory.management.entity;

/**
 * The reasons why stock changes. These match the CHECK constraint in the inventory_transactions table.
 */
public enum TransactionType {
    STOCK_IN,
    STOCK_OUT,
    ADJUSTMENT,
    ORDER_SALE,
    ORDER_CANCEL
}