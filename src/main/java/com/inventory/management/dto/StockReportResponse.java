package com.inventory.management.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * The available-stock report and the low-stock report (both use this shape).
 * categoryNames and categoryValues hold the stock value (at cost) per category, for a chart.
 * They are empty in the low-stock report.
 */
public class StockReportResponse {

    private final List<StockReportRow> rows;
    private final long totalProducts;
    private final long totalUnits;
    private final BigDecimal totalCostValue;
    private final BigDecimal totalRetailValue;
    private final long lowStockCount;
    private final long outOfStockCount;
    private final BigDecimal totalReorderCost;
    private final List<String> categoryNames;
    private final List<BigDecimal> categoryValues;

    public StockReportResponse(List<StockReportRow> rows, long totalProducts, long totalUnits,
                               BigDecimal totalCostValue, BigDecimal totalRetailValue, long lowStockCount,
                               long outOfStockCount, BigDecimal totalReorderCost, List<String> categoryNames,
                               List<BigDecimal> categoryValues) {
        this.rows = rows;
        this.totalProducts = totalProducts;
        this.totalUnits = totalUnits;
        this.totalCostValue = totalCostValue;
        this.totalRetailValue = totalRetailValue;
        this.lowStockCount = lowStockCount;
        this.outOfStockCount = outOfStockCount;
        this.totalReorderCost = totalReorderCost;
        this.categoryNames = categoryNames;
        this.categoryValues = categoryValues;
    }

    public List<StockReportRow> getRows() {
        return rows;
    }

    public long getTotalProducts() {
        return totalProducts;
    }

    public long getTotalUnits() {
        return totalUnits;
    }

    public BigDecimal getTotalCostValue() {
        return totalCostValue;
    }

    public BigDecimal getTotalRetailValue() {
        return totalRetailValue;
    }

    public long getLowStockCount() {
        return lowStockCount;
    }

    public long getOutOfStockCount() {
        return outOfStockCount;
    }

    public BigDecimal getTotalReorderCost() {
        return totalReorderCost;
    }

    public List<String> getCategoryNames() {
        return categoryNames;
    }

    public List<BigDecimal> getCategoryValues() {
        return categoryValues;
    }
}