package com.inventory.management.controller;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.function.Supplier;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.inventory.management.dto.InventoryReportResponse;
import com.inventory.management.dto.OrderReportResponse;
import com.inventory.management.dto.ProductSalesReportResponse;
import com.inventory.management.dto.SalesReportResponse;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.service.CategoryService;
import com.inventory.management.service.ReportService;

/**
 * Web pages and CSV downloads of the reports (ADMIN only, see SecurityConfig).
 * A wrong date range shows a red message and the report of the default range.
 */
@Controller
@RequestMapping("/reports")
public class ReportController {

    private static final int PAGE_SIZE = 15;

    private final ReportService reportService;
    private final CategoryService categoryService;

    public ReportController(ReportService reportService, CategoryService categoryService) {
        this.reportService = reportService;
        this.categoryService = categoryService;
    }

    @GetMapping
    public String index() {
        return "reports/index";
    }

    // ---------- sales ----------

    @GetMapping("/sales/daily")
    public String dailySales(@RequestParam(name = "from", required = false)
                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                             @RequestParam(name = "to", required = false)
                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                             Model model) {
        SalesReportResponse report;
        try {
            report = reportService.getDailySales(from, to);
        } catch (BusinessRuleException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            report = reportService.getDailySales(null, null);
        }
        model.addAttribute("report", report);
        return "reports/daily-sales";
    }

    @GetMapping("/sales/daily/csv")
    public ResponseEntity<byte[]> dailySalesCsv(@RequestParam(name = "from", required = false)
                                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                @RequestParam(name = "to", required = false)
                                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return csv("daily-sales", () -> reportService.exportDailySalesCsv(from, to));
    }

    @GetMapping("/sales/monthly")
    public String monthlySales(@RequestParam(name = "year", required = false) Integer year, Model model) {
        SalesReportResponse report;
        try {
            report = reportService.getMonthlySales(year);
        } catch (BusinessRuleException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            report = reportService.getMonthlySales(null);
        }
        model.addAttribute("report", report);
        return "reports/monthly-sales";
    }

    @GetMapping("/sales/monthly/csv")
    public ResponseEntity<byte[]> monthlySalesCsv(@RequestParam(name = "year", required = false) Integer year) {
        return csv("monthly-sales", () -> reportService.exportMonthlySalesCsv(year));
    }

    @GetMapping("/sales/products")
    public String productSales(@RequestParam(name = "from", required = false)
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam(name = "to", required = false)
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                               Model model) {
        ProductSalesReportResponse report;
        try {
            report = reportService.getProductSales(from, to);
        } catch (BusinessRuleException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            report = reportService.getProductSales(null, null);
        }
        model.addAttribute("report", report);
        return "reports/product-sales";
    }

    @GetMapping("/sales/products/csv")
    public ResponseEntity<byte[]> productSalesCsv(@RequestParam(name = "from", required = false)
                                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                  @RequestParam(name = "to", required = false)
                                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return csv("product-sales", () -> reportService.exportProductSalesCsv(from, to));
    }

    // ---------- stock ----------

    @GetMapping("/stock")
    public String stock(@RequestParam(name = "categoryId", required = false) Long categoryId, Model model) {
        model.addAttribute("report", reportService.getStockReport(categoryId));
        model.addAttribute("categories", categoryService.findAll());
        model.addAttribute("categoryId", categoryId);
        return "reports/stock";
    }

    @GetMapping("/stock/csv")
    public ResponseEntity<byte[]> stockCsv(@RequestParam(name = "categoryId", required = false) Long categoryId) {
        return csv("available-stock", () -> reportService.exportStockCsv(categoryId));
    }

    @GetMapping("/stock/low")
    public String lowStock(Model model) {
        model.addAttribute("report", reportService.getLowStockReport());
        return "reports/low-stock";
    }

    @GetMapping("/stock/low/csv")
    public ResponseEntity<byte[]> lowStockCsv() {
        return csv("low-stock", reportService::exportLowStockCsv);
    }

    // ---------- orders and inventory ----------

    @GetMapping("/orders")
    public String orders(@RequestParam(name = "from", required = false)
                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam(name = "to", required = false)
                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                         @RequestParam(name = "status", required = false) OrderStatus status,
                         @RequestParam(name = "page", defaultValue = "0") int page,
                         Model model) {
        OrderReportResponse report;
        try {
            report = reportService.getOrderReport(from, to, status, page, PAGE_SIZE);
        } catch (BusinessRuleException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            report = reportService.getOrderReport(null, null, status, page, PAGE_SIZE);
        }
        model.addAttribute("report", report);
        model.addAttribute("statuses", OrderStatus.values());
        return "reports/orders";
    }

    @GetMapping("/orders/csv")
    public ResponseEntity<byte[]> ordersCsv(@RequestParam(name = "from", required = false)
                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam(name = "to", required = false)
                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                            @RequestParam(name = "status", required = false) OrderStatus status) {
        return csv("order-history", () -> reportService.exportOrdersCsv(from, to, status));
    }

    @GetMapping("/inventory")
    public String inventory(@RequestParam(name = "keyword", required = false) String keyword,
                            @RequestParam(name = "type", required = false) TransactionType type,
                            @RequestParam(name = "from", required = false)
                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                            @RequestParam(name = "to", required = false)
                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                            @RequestParam(name = "page", defaultValue = "0") int page,
                            Model model) {
        InventoryReportResponse report;
        try {
            report = reportService.getInventoryReport(keyword, type, from, to, page, PAGE_SIZE);
        } catch (BusinessRuleException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            report = reportService.getInventoryReport(keyword, type, null, null, page, PAGE_SIZE);
        }
        model.addAttribute("report", report);
        model.addAttribute("transactionTypes", TransactionType.values());
        return "reports/inventory";
    }

    @GetMapping("/inventory/csv")
    public ResponseEntity<byte[]> inventoryCsv(@RequestParam(name = "keyword", required = false) String keyword,
                                               @RequestParam(name = "type", required = false) TransactionType type,
                                               @RequestParam(name = "from", required = false)
                                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                               @RequestParam(name = "to", required = false)
                                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return csv("inventory-transactions", () -> reportService.exportInventoryCsv(keyword, type, from, to));
    }

    // ---------- private helpers ----------

    /** Sends a CSV file as a download. A wrong date range gives a plain-text 400 answer. */
    private ResponseEntity<byte[]> csv(String name, Supplier<String> content) {
        try {
            byte[] body = content.get().getBytes(StandardCharsets.UTF_8);
            String fileName = name + "-" + LocalDate.now() + ".csv";
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.attachment().filename(fileName).build().toString())
                    .body(body);
        } catch (BusinessRuleException ex) {
            return ResponseEntity.badRequest()
                    .header(HttpHeaders.CONTENT_TYPE, "text/plain; charset=UTF-8")
                    .body(ex.getMessage().getBytes(StandardCharsets.UTF_8));
        }
    }
}