package com.inventory.management.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.InventoryReportResponse;
import com.inventory.management.dto.OrderReportResponse;
import com.inventory.management.dto.ProductSalesReportResponse;
import com.inventory.management.dto.SalesReportResponse;
import com.inventory.management.dto.SalesRow;
import com.inventory.management.dto.StockReportResponse;
import com.inventory.management.dto.TypeSummaryRow;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.repository.CategoryRepository;

/**
 * Checks ReportService against the sample data. Every test is rolled back.
 * All tests run as ADMIN unless a test says otherwise.
 */
@SpringBootTest
@Transactional
@WithMockUser(roles = "ADMIN")
class ReportServiceTests {

    private static final LocalDate NOV_1 = LocalDate.of(2026, 11, 1);
    private static final LocalDate DEC_31 = LocalDate.of(2026, 12, 31);

    @Autowired
    private ReportService reportService;
    @Autowired
    private CategoryRepository categoryRepository;

    private void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "expected " + expected + " but was " + actual);
    }

    private SalesRow row(SalesReportResponse report, String label) {
        return report.getRows().stream().filter(r -> r.getLabel().equals(label)).findFirst().orElseThrow();
    }

    private TypeSummaryRow typeRow(InventoryReportResponse report, TransactionType type) {
        return report.getTypeRows().stream().filter(r -> r.getType() == type).findFirst().orElseThrow();
    }

    // ---------- sales ----------

    @Test
    void dailySalesReportShowsEveryDayAndLeavesOutCancelledOrders() {
        SalesReportResponse report = reportService.getDailySales(NOV_1, DEC_31);

        assertEquals("DAILY", report.getPeriodType());
        assertEquals(61, report.getRows().size());
        assertEquals(5, report.getTotalOrders());
        assertMoney("71196", report.getTotalSubtotal());
        assertMoney("1800", report.getTotalDiscount());
        assertMoney("69396", report.getTotalSales());

        SalesRow november18 = row(report, "18 Nov 2026");
        assertEquals(1, november18.getOrderCount());
        assertMoney("18195", november18.getTotal());

        // 1 December has two orders in the sample data, but one of them is cancelled
        SalesRow december1 = row(report, "01 Dec 2026");
        assertEquals(1, december1.getOrderCount());
        assertMoney("200", december1.getDiscount());
        assertMoney("7871", december1.getTotal());

        // Days without orders are in the report with zeros
        SalesRow quietDay = row(report, "02 Nov 2026");
        assertEquals(0, quietDay.getOrderCount());
        assertMoney("0", quietDay.getTotal());
    }

    @Test
    void dailySalesRangeRules() {
        assertEquals(30, reportService.getDailySales(null, null).getRows().size());
        assertEquals(365, reportService.getDailySales(LocalDate.of(2026, 1, 1), DEC_31).getRows().size());

        BusinessRuleException backwards = assertThrows(BusinessRuleException.class,
                () -> reportService.getDailySales(DEC_31, NOV_1));
        assertEquals("from", backwards.getField());

        assertThrows(BusinessRuleException.class,
                () -> reportService.getDailySales(LocalDate.of(2025, 1, 1), DEC_31));
    }

    @Test
    void monthlySalesReportHasTwelveMonths() {
        SalesReportResponse report = reportService.getMonthlySales(2026);

        assertEquals("MONTHLY", report.getPeriodType());
        assertEquals(12, report.getRows().size());
        assertEquals(LocalDate.of(2026, 1, 1), report.getFrom());
        assertEquals(LocalDate.of(2026, 12, 31), report.getTo());

        SalesRow november = row(report, "November 2026");
        assertEquals(4, november.getOrderCount());
        assertMoney("63125", november.getSubtotal());
        assertMoney("1600", november.getDiscount());
        assertMoney("61525", november.getTotal());

        SalesRow december = row(report, "December 2026");
        assertEquals(1, december.getOrderCount());
        assertMoney("7871", december.getTotal());

        assertEquals(0, row(report, "January 2026").getOrderCount());
        assertEquals(5, report.getTotalOrders());
        assertMoney("69396", report.getTotalSales());

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> reportService.getMonthlySales(1999));
        assertEquals("year", error.getField());
    }

    @Test
    void productSalesReportListsBestSellersFirst() {
        ProductSalesReportResponse report = reportService.getProductSales(NOV_1, DEC_31);

        assertEquals(12, report.getRows().size());
        assertEquals(54, report.getTotalQuantity());
        assertMoney("71196", report.getTotalRevenue());

        assertEquals("FUR-001", report.getRows().get(0).getSku());
        assertEquals("Ergonomic Office Chair", report.getRows().get(0).getName());
        assertEquals("Furniture", report.getRows().get(0).getCategoryName());
        assertEquals(4, report.getRows().get(0).getQuantitySold());
        assertEquals(1, report.getRows().get(0).getOrderCount());
        assertMoney("23996", report.getRows().get(0).getRevenue());

        assertEquals("ELC-001", report.getRows().get(1).getSku());
        assertEquals("OFF-003", report.getRows().get(11).getSku());

        // The speaker and the phone cover were only in the cancelled order
        assertTrue(report.getRows().stream().noneMatch(r -> r.getSku().equals("ELC-002")));
        assertTrue(report.getRows().stream().noneMatch(r -> r.getSku().equals("MOB-003")));
    }

    // ---------- stock ----------

    @Test
    void stockReportTotalsAndCategoryFilter() {
        StockReportResponse report = reportService.getStockReport(null);

        assertEquals(15, report.getTotalProducts());
        assertEquals(15, report.getRows().size());
        assertEquals(1228, report.getTotalUnits());
        assertMoney("850280", report.getTotalCostValue());
        assertMoney("1206472", report.getTotalRetailValue());
        assertEquals(2, report.getLowStockCount());
        assertEquals(0, report.getOutOfStockCount());
        assertEquals(6, report.getCategoryNames().size());
        assertEquals(6, report.getCategoryValues().size());
        assertEquals("A4 Paper Ream 500 Sheets", report.getRows().get(0).getName());

        Long electronics = categoryRepository.findByNameIgnoreCase("Electronics").orElseThrow().getId();
        StockReportResponse filtered = reportService.getStockReport(electronics);
        assertEquals(3, filtered.getTotalProducts());
        assertMoney("369900", filtered.getTotalCostValue());
        assertEquals(List.of("Electronics"), filtered.getCategoryNames());
    }

    @Test
    void lowStockReportShowsTheShortfallAndTheReorderCost() {
        StockReportResponse report = reportService.getLowStockReport();

        assertEquals(2, report.getRows().size());
        assertEquals("OFF-003", report.getRows().get(0).getSku());
        assertEquals(5, report.getRows().get(0).getShortfall());
        assertMoney("600", report.getRows().get(0).getReorderCost());
        assertEquals("LOW", report.getRows().get(0).getStatus());

        assertEquals("MOB-003", report.getRows().get(1).getSku());
        assertEquals(1, report.getRows().get(1).getShortfall());
        assertMoney("60", report.getRows().get(1).getReorderCost());

        assertMoney("660", report.getTotalReorderCost());
        assertTrue(report.getCategoryNames().isEmpty());
    }

    // ---------- orders and inventory ----------

    @Test
    void orderReportSummaryAndFilters() {
        OrderReportResponse all = reportService.getOrderReport(null, null, null, 0, 10);
        assertEquals(6, all.getTotalOrders());
        assertEquals(5, all.getCountedOrders());
        assertEquals(1, all.getCancelledOrders());
        assertMoney("71196", all.getSubtotal());
        assertMoney("1800", all.getDiscount());
        assertMoney("69396", all.getNetSales());
        assertEquals(5, all.getStatusRows().size());
        assertEquals(6, all.getOrders().getTotalElements());
        assertEquals("ORD-20261201-002", all.getOrders().getContent().get(0).getOrderNumber());

        OrderReportResponse delivered = reportService.getOrderReport(null, null, OrderStatus.DELIVERED, 0, 10);
        assertEquals(2, delivered.getTotalOrders());
        assertMoney("22888", delivered.getNetSales());

        OrderReportResponse cancelled = reportService.getOrderReport(null, null, OrderStatus.CANCELLED, 0, 10);
        assertEquals(1, cancelled.getTotalOrders());
        assertEquals(0, cancelled.getCountedOrders());
        assertMoney("0", cancelled.getNetSales());

        OrderReportResponse dates = reportService.getOrderReport(
                LocalDate.of(2026, 11, 27), LocalDate.of(2026, 11, 30), null, 0, 10);
        assertEquals(2, dates.getTotalOrders());
        assertMoney("38637", dates.getNetSales());

        assertThrows(BusinessRuleException.class,
                () -> reportService.getOrderReport(DEC_31, NOV_1, null, 0, 10));
    }

    @Test
    void inventoryReportSummaryAndFilters() {
        InventoryReportResponse all = reportService.getInventoryReport(null, null, null, null, 0, 10);
        assertEquals(34, all.getTotalRecords());
        assertEquals(34, all.getTransactions().getTotalElements());
        assertEquals(5, all.getTypeRows().size());

        assertEquals(16, typeRow(all, TransactionType.STOCK_IN).getCount());
        assertEquals(1290, typeRow(all, TransactionType.STOCK_IN).getUnits());
        assertEquals(14, typeRow(all, TransactionType.ORDER_SALE).getCount());
        assertEquals(-60, typeRow(all, TransactionType.ORDER_SALE).getUnits());
        assertEquals(2, typeRow(all, TransactionType.ORDER_CANCEL).getCount());
        assertEquals(6, typeRow(all, TransactionType.ORDER_CANCEL).getUnits());
        assertEquals(-3, typeRow(all, TransactionType.ADJUSTMENT).getUnits());
        assertEquals(-5, typeRow(all, TransactionType.STOCK_OUT).getUnits());

        // All changes together equal the units in stock today (1228)
        long net = all.getTypeRows().stream().mapToLong(TypeSummaryRow::getUnits).sum();
        assertEquals(1228, net);

        InventoryReportResponse oneProduct = reportService.getInventoryReport("mob-003", null, null, null, 0, 10);
        assertEquals(4, oneProduct.getTotalRecords());

        InventoryReportResponse sales = reportService.getInventoryReport(
                null, TransactionType.ORDER_SALE, null, null, 0, 10);
        assertEquals(14, sales.getTotalRecords());
        assertEquals(1, sales.getTypeRows().size());

        assertThrows(BusinessRuleException.class,
                () -> reportService.getInventoryReport(null, null, DEC_31, NOV_1, 0, 10));
    }

    // ---------- CSV files ----------

    @Test
    void csvFilesContainTheReportData() {
        String daily = reportService.exportDailySalesCsv(NOV_1, DEC_31);
        assertTrue(daily.startsWith("\uFEFFDate,Orders,Subtotal,Discount,Total Sales\r\n"));
        assertTrue(daily.contains("18 Nov 2026,1,18195.00,0.00,18195.00\r\n"));
        assertTrue(daily.contains("TOTAL,5,71196.00,1800.00,69396.00\r\n"));

        String monthly = reportService.exportMonthlySalesCsv(2026);
        assertTrue(monthly.contains("November 2026,4,63125.00,1600.00,61525.00\r\n"));

        String products = reportService.exportProductSalesCsv(NOV_1, DEC_31);
        assertTrue(products.contains("FUR-001,Ergonomic Office Chair,Furniture,4,1,23996.00\r\n"));

        String stock = reportService.exportStockCsv(null);
        assertTrue(stock.contains("ELC-001,LED Monitor 22 inch,Electronics,TechSource Distributors,38,10,OK,"
                + "6800.00,8499.00,258400.00,322962.00\r\n"));

        String low = reportService.exportLowStockCsv();
        assertTrue(low.contains("OFF-003,Stapler Heavy Duty,Office Stationery,Office Mart Suppliers,5,10,5,"
                + "120.00,600.00\r\n"));

        String orders = reportService.exportOrdersCsv(null, null, null);
        assertTrue(orders.contains("ORD-20261201-002"));
        assertTrue(orders.contains("CANCELLED"));

        String inventory = reportService.exportInventoryCsv(null, null, null, null);
        assertTrue(inventory.contains("Opening stock"));

        assertThrows(BusinessRuleException.class, () -> reportService.exportDailySalesCsv(DEC_31, NOV_1));
    }

    // ---------- STAFF ----------

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCannotUseTheReports() {
        assertThrows(AccessDeniedException.class, () -> reportService.getDailySales(null, null));
        assertThrows(AccessDeniedException.class, () -> reportService.getMonthlySales(2026));
        assertThrows(AccessDeniedException.class, () -> reportService.getProductSales(null, null));
        assertThrows(AccessDeniedException.class, () -> reportService.getStockReport(null));
        assertThrows(AccessDeniedException.class, () -> reportService.getLowStockReport());
        assertThrows(AccessDeniedException.class, () -> reportService.getOrderReport(null, null, null, 0, 10));
        assertThrows(AccessDeniedException.class,
                () -> reportService.getInventoryReport(null, null, null, null, 0, 10));
        assertThrows(AccessDeniedException.class, () -> reportService.exportStockCsv(null));
    }
}