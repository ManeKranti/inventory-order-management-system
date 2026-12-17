package com.inventory.management.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.inventory.management.entity.OrderStatus;

/**
 * The order history report: totals for the filter, a count per status, and one page of orders.
 * countedOrders, subtotal, discount and netSales do not include cancelled orders.
 */
public class OrderReportResponse {

    private final LocalDate from;
    private final LocalDate to;
    private final OrderStatus status;
    private final List<StatusSummaryRow> statusRows;
    private final long totalOrders;
    private final long countedOrders;
    private final long cancelledOrders;
    private final BigDecimal subtotal;
    private final BigDecimal discount;
    private final BigDecimal netSales;
    private final PageResponse<OrderSummaryResponse> orders;

    public OrderReportResponse(LocalDate from, LocalDate to, OrderStatus status,
                               List<StatusSummaryRow> statusRows, long totalOrders, long countedOrders,
                               long cancelledOrders, BigDecimal subtotal, BigDecimal discount,
                               BigDecimal netSales, PageResponse<OrderSummaryResponse> orders) {
        this.from = from;
        this.to = to;
        this.status = status;
        this.statusRows = statusRows;
        this.totalOrders = totalOrders;
        this.countedOrders = countedOrders;
        this.cancelledOrders = cancelledOrders;
        this.subtotal = subtotal;
        this.discount = discount;
        this.netSales = netSales;
        this.orders = orders;
    }

    public LocalDate getFrom() {
        return from;
    }

    public LocalDate getTo() {
        return to;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public List<StatusSummaryRow> getStatusRows() {
        return statusRows;
    }

    public long getTotalOrders() {
        return totalOrders;
    }

    public long getCountedOrders() {
        return countedOrders;
    }

    public long getCancelledOrders() {
        return cancelledOrders;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public BigDecimal getNetSales() {
        return netSales;
    }

    public PageResponse<OrderSummaryResponse> getOrders() {
        return orders;
    }
}