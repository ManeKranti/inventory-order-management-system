package com.inventory.management.dto;

import com.inventory.management.entity.TransactionType;

/**
 * The number of stock changes of one type, and how many units they changed in total
 * (positive adds stock, negative removes stock).
 */
public class TypeSummaryRow {

    private final TransactionType type;
    private final long count;
    private final long units;

    public TypeSummaryRow(TransactionType type, long count, long units) {
        this.type = type;
        this.count = count;
        this.units = units;
    }

    public TransactionType getType() {
        return type;
    }

    public long getCount() {
        return count;
    }

    public long getUnits() {
        return units;
    }
}