package com.inventory.management.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Everything the ADMIN dashboard shows: summary numbers, two lists and the data of two charts.
 * salesLabels and salesValues have one entry per day (oldest first).
 * statusLabels and statusValues have one entry per order status.
 */
public class AdminDashboardResponse {

    private long totalProducts;
    private long totalCategories;
    private long totalSuppliers;
    private long totalCustomers;
    private long totalOrders;
    private BigDecimal totalSales = BigDecimal.ZERO;
    private long lowStockCount;
    private long outOfStockCount;
    private long pendingOrders;
    private List<OrderSummaryResponse> recentOrders;
    private List<LowStockProductResponse> lowStockProducts;
    private List<String> salesLabels;
    private List<BigDecimal> salesValues;
    private List<String> statusLabels;
    private List<Long> statusValues;

    public long getTotalProducts() {
        return totalProducts;
    }

    public void setTotalProducts(long totalProducts) {
        this.totalProducts = totalProducts;
    }

    public long getTotalCategories() {
        return totalCategories;
    }

    public void setTotalCategories(long totalCategories) {
        this.totalCategories = totalCategories;
    }

    public long getTotalSuppliers() {
        return totalSuppliers;
    }

    public void setTotalSuppliers(long totalSuppliers) {
        this.totalSuppliers = totalSuppliers;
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

    public BigDecimal getTotalSales() {
        return totalSales;
    }

    public void setTotalSales(BigDecimal totalSales) {
        this.totalSales = totalSales;
    }

    public long getLowStockCount() {
        return lowStockCount;
    }

    public void setLowStockCount(long lowStockCount) {
        this.lowStockCount = lowStockCount;
    }

    public long getOutOfStockCount() {
        return outOfStockCount;
    }

    public void setOutOfStockCount(long outOfStockCount) {
        this.outOfStockCount = outOfStockCount;
    }

    public long getPendingOrders() {
        return pendingOrders;
    }

    public void setPendingOrders(long pendingOrders) {
        this.pendingOrders = pendingOrders;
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

    public List<String> getSalesLabels() {
        return salesLabels;
    }

    public void setSalesLabels(List<String> salesLabels) {
        this.salesLabels = salesLabels;
    }

    public List<BigDecimal> getSalesValues() {
        return salesValues;
    }

    public void setSalesValues(List<BigDecimal> salesValues) {
        this.salesValues = salesValues;
    }

    public List<String> getStatusLabels() {
        return statusLabels;
    }

    public void setStatusLabels(List<String> statusLabels) {
        this.statusLabels = statusLabels;
    }

    public List<Long> getStatusValues() {
        return statusValues;
    }

    public void setStatusValues(List<Long> statusValues) {
        this.statusValues = statusValues;
    }
}