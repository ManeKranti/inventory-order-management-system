package com.inventory.management.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * The product-wise sales report: one row per product, best revenue first.
 * Cancelled orders are not counted.
 */
public class ProductSalesReportResponse {

    private final LocalDate from;
    private final LocalDate to;
    private final List<ProductSalesRow> rows;
    private final long totalQuantity;
    private final BigDecimal totalRevenue;

    public ProductSalesReportResponse(LocalDate from, LocalDate to, List<ProductSalesRow> rows,
                                      long totalQuantity, BigDecimal totalRevenue) {
        this.from = from;
        this.to = to;
        this.rows = rows;
        this.totalQuantity = totalQuantity;
        this.totalRevenue = totalRevenue;
    }

    public LocalDate getFrom() {
        return from;
    }

    public LocalDate getTo() {
        return to;
    }

    public List<ProductSalesRow> getRows() {
        return rows;
    }

    public long getTotalQuantity() {
        return totalQuantity;
    }

    public BigDecimal getTotalRevenue() {
        return totalRevenue;
    }
}