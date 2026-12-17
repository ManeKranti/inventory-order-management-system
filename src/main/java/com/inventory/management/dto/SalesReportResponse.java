package com.inventory.management.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A daily or monthly sales report. periodType is "DAILY" or "MONTHLY".
 * Cancelled orders are not counted.
 */
public class SalesReportResponse {

    private final String periodType;
    private final LocalDate from;
    private final LocalDate to;
    private final List<SalesRow> rows;
    private final long totalOrders;
    private final BigDecimal totalSubtotal;
    private final BigDecimal totalDiscount;
    private final BigDecimal totalSales;

    public SalesReportResponse(String periodType, LocalDate from, LocalDate to, List<SalesRow> rows,
                               long totalOrders, BigDecimal totalSubtotal, BigDecimal totalDiscount,
                               BigDecimal totalSales) {
        this.periodType = periodType;
        this.from = from;
        this.to = to;
        this.rows = rows;
        this.totalOrders = totalOrders;
        this.totalSubtotal = totalSubtotal;
        this.totalDiscount = totalDiscount;
        this.totalSales = totalSales;
    }

    public String getPeriodType() {
        return periodType;
    }

    public LocalDate getFrom() {
        return from;
    }

    public LocalDate getTo() {
        return to;
    }

    public List<SalesRow> getRows() {
        return rows;
    }

    public long getTotalOrders() {
        return totalOrders;
    }

    public BigDecimal getTotalSubtotal() {
        return totalSubtotal;
    }

    public BigDecimal getTotalDiscount() {
        return totalDiscount;
    }

    public BigDecimal getTotalSales() {
        return totalSales;
    }
}