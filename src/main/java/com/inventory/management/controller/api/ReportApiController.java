package com.inventory.management.controller.api;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventory.management.dto.InventoryReportResponse;
import com.inventory.management.dto.OrderReportResponse;
import com.inventory.management.dto.ProductSalesReportResponse;
import com.inventory.management.dto.SalesReportResponse;
import com.inventory.management.dto.StockReportResponse;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.service.ReportService;

/**
 * REST API for the reports (ADMIN only, see SecurityConfig).
 * A wrong date range gives a 422 answer with a message.
 */
@RestController
@RequestMapping("/api/reports")
public class ReportApiController {

    private final ReportService reportService;

    public ReportApiController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/sales/daily")
    public SalesReportResponse dailySales(
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.getDailySales(from, to);
    }

    @GetMapping("/sales/monthly")
    public SalesReportResponse monthlySales(@RequestParam(name = "year", required = false) Integer year) {
        return reportService.getMonthlySales(year);
    }

    @GetMapping("/sales/products")
    public ProductSalesReportResponse productSales(
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.getProductSales(from, to);
    }

    @GetMapping("/stock")
    public StockReportResponse stock(@RequestParam(name = "categoryId", required = false) Long categoryId) {
        return reportService.getStockReport(categoryId);
    }

    @GetMapping("/stock/low")
    public StockReportResponse lowStock() {
        return reportService.getLowStockReport();
    }

    @GetMapping("/orders")
    public OrderReportResponse orders(
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "status", required = false) OrderStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return reportService.getOrderReport(from, to, status, ApiSupport.page(page), ApiSupport.size(size));
    }

    @GetMapping("/inventory")
    public InventoryReportResponse inventory(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "type", required = false) TransactionType type,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return reportService.getInventoryReport(keyword, type, from, to,
                ApiSupport.page(page), ApiSupport.size(size));
    }
}