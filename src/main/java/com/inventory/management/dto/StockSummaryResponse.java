package com.inventory.management.dto;

/**
 * The summary numbers shown on the stock overview page.
 */
public class StockSummaryResponse {

    private final long activeProducts;
    private final long lowStockProducts;
    private final long outOfStockProducts;
    private final long totalUnits;

    public StockSummaryResponse(long activeProducts, long lowStockProducts,
                                long outOfStockProducts, long totalUnits) {
        this.activeProducts = activeProducts;
        this.lowStockProducts = lowStockProducts;
        this.outOfStockProducts = outOfStockProducts;
        this.totalUnits = totalUnits;
    }

    public long getActiveProducts() {
        return activeProducts;
    }

    public long getLowStockProducts() {
        return lowStockProducts;
    }

    public long getOutOfStockProducts() {
        return outOfStockProducts;
    }

    public long getTotalUnits() {
        return totalUnits;
    }
}