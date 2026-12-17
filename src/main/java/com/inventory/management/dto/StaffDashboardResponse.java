package com.inventory.management.dto;

import java.util.List;

/**
 * What the STAFF dashboard shows. It has no sales totals, supplier or category numbers, and no charts.
 */
public class StaffDashboardResponse {

    private long totalProducts;
    private long totalCustomers;
    private long totalOrders;
    private long pendingOrders;
    private long lowStockCount;
    private List<OrderSummaryResponse> recentOrders;
    private List<LowStockProductResponse> lowStockProducts;

    public long getTotalProducts() {
        return totalProducts;
    }

    public void setTotalProducts(long totalProducts) {
        this.totalProducts = totalProducts;
    }

    public long getTotalCustomers() {
        return totalCustomers;
    }

    public void setTotalCustomers(long totalCustomers) {
        this.totalCustomers = totalCustomers;
    }

    public long getTotalOrders() {
        return totalOrders;
    }

    public void setTotalOrders(long totalOrders) {
        this.totalOrders = totalOrders;
    }

    public long getPendingOrders() {
        return pendingOrders;
    }

    public void setPendingOrders(long pendingOrders) {
        this.pendingOrders = pendingOrders;
    }

    public long getLowStockCount() {
        return lowStockCount;
    }

    public void setLowStockCount(long lowStockCount) {
        this.lowStockCount = lowStockCount;
    }

    public List<OrderSummaryResponse> getRecentOrders() {
        return recentOrders;
    }

    public void setRecentOrders(List<OrderSummaryResponse> recentOrders) {
        this.recentOrders = recentOrders;
    }

    public List<LowStockProductResponse> getLowStockProducts() {
        return lowStockProducts;
    }

    public void setLowStockProducts(List<LowStockProductResponse> lowStockProducts) {
        this.lowStockProducts = lowStockProducts;
    }
}