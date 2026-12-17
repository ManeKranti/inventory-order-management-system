package com.inventory.management.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.InventoryReportResponse;
import com.inventory.management.dto.OrderReportResponse;
import com.inventory.management.dto.OrderSummaryResponse;
import com.inventory.management.dto.PageResponse;
import com.inventory.management.dto.ProductSalesReportResponse;
import com.inventory.management.dto.ProductSalesRow;
import com.inventory.management.dto.SalesReportResponse;
import com.inventory.management.dto.SalesRow;
import com.inventory.management.dto.StatusSummaryRow;
import com.inventory.management.dto.StockReportResponse;
import com.inventory.management.dto.StockReportRow;
import com.inventory.management.dto.StockTransactionResponse;
import com.inventory.management.dto.TypeSummaryRow;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.entity.Product;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.repository.CustomerOrderRepository;
import com.inventory.management.repository.InventoryTransactionRepository;
import com.inventory.management.repository.OrderItemRepository;
import com.inventory.management.repository.ProductRepository;

/**
 * Builds all reports and their CSV files. Every method needs the ADMIN role.
 * "Sales" always means every order except the cancelled ones.
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class ReportService {

    /** The longest date range of the daily sales report. */
    static final int MAX_DAILY_RANGE_DAYS = 366;

    /** The longest date range of the product-wise sales report. */
    static final int MAX_PRODUCT_RANGE_DAYS = 1096;

    /** The most rows a CSV file of the order or inventory report may have. */
    static final int MAX_EXPORT_ROWS = 10000;

    /** Money starts from 0.00, so every sum keeps two decimals. */
    private static final BigDecimal ZERO_MONEY = new BigDecimal("0.00");

    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ENGLISH);

    private final CustomerOrderRepository customerOrderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final InventoryTransactionRepository inventoryTransactionRepository;
    private final OrderService orderService;
    private final StockService stockService;

    public ReportService(CustomerOrderRepository customerOrderRepository,
                         OrderItemRepository orderItemRepository,
                         ProductRepository productRepository,
                         InventoryTransactionRepository inventoryTransactionRepository,
                         OrderService orderService,
                         StockService stockService) {
        this.customerOrderRepository = customerOrderRepository;
        this.orderItemRepository = orderItemRepository;
        this.productRepository = productRepository;
        this.inventoryTransactionRepository = inventoryTransactionRepository;
        this.orderService = orderService;
        this.stockService = stockService;
    }

    // =====================================================================
    // Sales reports
    // =====================================================================

    /** Sales per day. Default range: the 30 days up to today. Days without sales show zeros. */
    @Transactional(readOnly = true)
    public SalesReportResponse getDailySales(LocalDate fromDate, LocalDate toDate) {
        LocalDate to = (toDate != null) ? toDate : LocalDate.now();
        LocalDate from = (fromDate != null) ? fromDate : to.minusDays(29);
        checkRange(from, to, MAX_DAILY_RANGE_DAYS);

        Map<LocalDate, Totals> perDay = new LinkedHashMap<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            perDay.put(day, new Totals());
        }
        for (Object[] row : customerOrderRepository.findSalesRows(
                from.atStartOfDay(), to.plusDays(1).atStartOfDay(), OrderStatus.CANCELLED)) {
            LocalDate day = ((LocalDateTime) row[0]).toLocalDate();
            perDay.get(day).add((BigDecimal) row[1], (BigDecimal) row[2], (BigDecimal) row[3]);
        }

        List<SalesRow> rows = new ArrayList<>();
        for (Map.Entry<LocalDate, Totals> entry : perDay.entrySet()) {
            rows.add(toSalesRow(entry.getKey().format(DAY_LABEL), entry.getValue()));
        }
        return buildSalesResponse("DAILY", from, to, rows);
    }

    /** Sales per month for one year (default: the current year). Always 12 rows. */
    @Transactional(readOnly = true)
    public SalesReportResponse getMonthlySales(Integer yearValue) {
        int year = (yearValue != null) ? yearValue : LocalDate.now().getYear();
        if (year < 2000 || year > 2100) {
            throw new BusinessRuleException("year", "The year must be between 2000 and 2100");
        }
        LocalDate from = LocalDate.of(year, 1, 1);
        LocalDate to = LocalDate.of(year, 12, 31);

        Totals[] months = new Totals[12];
        for (int i = 0; i < 12; i++) {
            months[i] = new Totals();
        }
        for (Object[] row : customerOrderRepository.findSalesRows(
                from.atStartOfDay(), to.plusDays(1).atStartOfDay(), OrderStatus.CANCELLED)) {
            int month = ((LocalDateTime) row[0]).getMonthValue() - 1;
            months[month].add((BigDecimal) row[1], (BigDecimal) row[2], (BigDecimal) row[3]);
        }

        List<SalesRow> rows = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            String label = Month.of(i + 1).getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + year;
            rows.add(toSalesRow(label, months[i]));
        }
        return buildSalesResponse("MONTHLY", from, to, rows);
    }

    /** Sales per product, best revenue first. Default range: the 30 days up to today. */
    @Transactional(readOnly = true)
    public ProductSalesReportResponse getProductSales(LocalDate fromDate, LocalDate toDate) {
        LocalDate to = (toDate != null) ? toDate : LocalDate.now();
        LocalDate from = (fromDate != null) ? fromDate : to.minusDays(29);
        checkRange(from, to, MAX_PRODUCT_RANGE_DAYS);

        List<ProductSalesRow> rows = new ArrayList<>();
        long totalQuantity = 0;
        BigDecimal totalRevenue = ZERO_MONEY;
        for (Object[] row : orderItemRepository.findProductSales(
                from.atStartOfDay(), to.plusDays(1).atStartOfDay(), OrderStatus.CANCELLED)) {
            long quantity = ((Number) row[4]).longValue();
            BigDecimal revenue = (BigDecimal) row[5];
            rows.add(new ProductSalesRow(((Number) row[0]).longValue(), (String) row[1], (String) row[2],
                    (String) row[3], quantity, ((Number) row[6]).longValue(), revenue));
            totalQuantity += quantity;
            totalRevenue = totalRevenue.add(revenue);
        }
        return new ProductSalesReportResponse(from, to, rows, totalQuantity, totalRevenue);
    }

    // =====================================================================
    // Stock reports
    // =====================================================================

    /** Every active product with its stock value. categoryId can be null for all categories. */
    @Transactional(readOnly = true)
    public StockReportResponse getStockReport(Long categoryId) {
        List<StockReportRow> rows = activeProducts(categoryId).stream()
                .sorted(Comparator.comparing(Product::getName))
                .map(this::toStockRow)
                .toList();
        return buildStockResponse(rows, true);
    }

    /** Only the products at or below their minimum level, lowest stock first. */
    @Transactional(readOnly = true)
    public StockReportResponse getLowStockReport() {
        List<StockReportRow> rows = activeProducts(null).stream()
                .filter(product -> product.getQuantity() <= product.getMinStockLevel())
                .sorted(Comparator.comparingInt(Product::getQuantity).thenComparing(Product::getName))
                .map(this::toStockRow)
                .toList();
        return buildStockResponse(rows, false);
    }

    // =====================================================================
    // Order history and inventory transaction reports
    // =====================================================================

    /** Order history with totals. Every filter can be null. The last day (toDate) is included. */
    @Transactional(readOnly = true)
    public OrderReportResponse getOrderReport(LocalDate fromDate, LocalDate toDate, OrderStatus status,
                                              int page, int size) {
        checkOptionalRange(fromDate, toDate);
        LocalDateTime from = (fromDate == null) ? null : fromDate.atStartOfDay();
        LocalDateTime to = (toDate == null) ? null : toDate.plusDays(1).atStartOfDay();

        List<StatusSummaryRow> statusRows = new ArrayList<>();
        long totalOrders = 0;
        long countedOrders = 0;
        long cancelledOrders = 0;
        BigDecimal subtotal = ZERO_MONEY;
        BigDecimal discount = ZERO_MONEY;
        BigDecimal netSales = ZERO_MONEY;

        for (Object[] row : customerOrderRepository.summarizeByStatus(status, from, to)) {
            OrderStatus rowStatus = (OrderStatus) row[0];
            long count = ((Number) row[1]).longValue();
            statusRows.add(new StatusSummaryRow(rowStatus, count, (BigDecimal) row[4]));
            totalOrders += count;
            if (rowStatus == OrderStatus.CANCELLED) {
                cancelledOrders += count;
            } else {
                countedOrders += count;
                subtotal = subtotal.add((BigDecimal) row[2]);
                discount = discount.add((BigDecimal) row[3]);
                netSales = netSales.add((BigDecimal) row[4]);
            }
        }
        statusRows.sort(Comparator.comparing(StatusSummaryRow::getStatus));

        PageResponse<OrderSummaryResponse> orders =
                PageResponse.from(orderService.search(null, status, fromDate, toDate, page, size));
        return new OrderReportResponse(fromDate, toDate, status, statusRows, totalOrders, countedOrders,
                cancelledOrders, subtotal, discount, netSales, orders);
    }

    /** Stock history with a summary per type. Every filter can be null. The last day (toDate) is included. */
    @Transactional(readOnly = true)
    public InventoryReportResponse getInventoryReport(String keyword, TransactionType type,
                                                      LocalDate fromDate, LocalDate toDate,
                                                      int page, int size) {
        checkOptionalRange(fromDate, toDate);
        String cleanKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        LocalDateTime from = (fromDate == null) ? null : fromDate.atStartOfDay();
        LocalDateTime to = (toDate == null) ? null : toDate.plusDays(1).atStartOfDay();

        List<TypeSummaryRow> typeRows = new ArrayList<>();
        long totalRecords = 0;
        for (Object[] row : inventoryTransactionRepository.summarizeByType(cleanKeyword, type, from, to)) {
            long count = ((Number) row[1]).longValue();
            typeRows.add(new TypeSummaryRow((TransactionType) row[0], count, ((Number) row[2]).longValue()));
            totalRecords += count;
        }
        typeRows.sort(Comparator.comparing(TypeSummaryRow::getType));

        PageResponse<StockTransactionResponse> transactions = PageResponse.from(
                stockService.searchHistory(cleanKeyword, type, fromDate, toDate, page, size));
        return new InventoryReportResponse(cleanKeyword, type, fromDate, toDate, typeRows, totalRecords,
                transactions);
    }

    // =====================================================================
    // CSV files
    // =====================================================================

    @Transactional(readOnly = true)
    public String exportDailySalesCsv(LocalDate from, LocalDate to) {
        return salesCsv("Date", getDailySales(from, to));
    }

    @Transactional(readOnly = true)
    public String exportMonthlySalesCsv(Integer year) {
        return salesCsv("Month", getMonthlySales(year));
    }

    @Transactional(readOnly = true)
    public String exportProductSalesCsv(LocalDate from, LocalDate to) {
        ProductSalesReportResponse report = getProductSales(from, to);
        CsvBuilder csv = new CsvBuilder()
                .row("SKU", "Product", "Category", "Quantity Sold", "Orders", "Revenue");
        for (ProductSalesRow row : report.getRows()) {
            csv.row(row.getSku(), row.getName(), row.getCategoryName(), row.getQuantitySold(),
                    row.getOrderCount(), row.getRevenue());
        }
        return csv.row("TOTAL", "", "", report.getTotalQuantity(), "", report.getTotalRevenue()).build();
    }

    @Transactional(readOnly = true)
    public String exportStockCsv(Long categoryId) {
        StockReportResponse report = getStockReport(categoryId);
        CsvBuilder csv = new CsvBuilder().row("SKU", "Product", "Category", "Supplier", "Quantity",
                "Min Level", "Status", "Purchase Price", "Selling Price", "Stock Value (Cost)",
                "Stock Value (Retail)");
        for (StockReportRow row : report.getRows()) {
            csv.row(row.getSku(), row.getName(), row.getCategoryName(), row.getSupplierName(),
                    row.getQuantity(), row.getMinStockLevel(), row.getStatus(), row.getPurchasePrice(),
                    row.getSellingPrice(), row.getStockValue(), row.getRetailValue());
        }
        return csv.row("TOTAL", "", "", "", report.getTotalUnits(), "", "", "", "",
                report.getTotalCostValue(), report.getTotalRetailValue()).build();
    }

    @Transactional(readOnly = true)
    public String exportLowStockCsv() {
        StockReportResponse report = getLowStockReport();
        CsvBuilder csv = new CsvBuilder().row("SKU", "Product", "Category", "Supplier", "Quantity",
                "Min Level", "Shortfall", "Purchase Price", "Reorder Cost");
        for (StockReportRow row : report.getRows()) {
            csv.row(row.getSku(), row.getName(), row.getCategoryName(), row.getSupplierName(),
                    row.getQuantity(), row.getMinStockLevel(), row.getShortfall(), row.getPurchasePrice(),
                    row.getReorderCost());
        }
        return csv.row("TOTAL", "", "", "", "", "", "", "", report.getTotalReorderCost()).build();
    }

    @Transactional(readOnly = true)
    public String exportOrdersCsv(LocalDate from, LocalDate to, OrderStatus status) {
        checkOptionalRange(from, to);
        CsvBuilder csv = new CsvBuilder()
                .row("Order Number", "Date", "Customer", "Status", "Created By", "Total");
        for (OrderSummaryResponse order : orderService.search(null, status, from, to, 0, MAX_EXPORT_ROWS)
                .getContent()) {
            csv.row(order.getOrderNumber(), order.getOrderDate().format(DATE_TIME), order.getCustomerName(),
                    order.getStatus(), order.getCreatedByName(), order.getTotalAmount());
        }
        return csv.build();
    }

    @Transactional(readOnly = true)
    public String exportInventoryCsv(String keyword, TransactionType type, LocalDate from, LocalDate to) {
        checkOptionalRange(from, to);
        CsvBuilder csv = new CsvBuilder().row("Date", "SKU", "Product", "Type", "Change", "Before", "After",
                "Reason", "By", "Order");
        for (StockTransactionResponse row : stockService.searchHistory(keyword, type, from, to, 0, MAX_EXPORT_ROWS)
                .getContent()) {
            csv.row(row.getCreatedAt().format(DATE_TIME), row.getProductSku(), row.getProductName(),
                    row.getTransactionType(), row.getQuantityChange(), row.getQuantityBefore(),
                    row.getQuantityAfter(), row.getReason(), row.getPerformedByName(), row.getOrderNumber());
        }
        return csv.build();
    }

    // =====================================================================
    // Private helpers
    // =====================================================================

    /** The numbers of one day or one month while the orders are added up. */
    private static final class Totals {

        private long count;
        private BigDecimal subtotal = ZERO_MONEY;
        private BigDecimal discount = ZERO_MONEY;
        private BigDecimal total = ZERO_MONEY;

        void add(BigDecimal orderSubtotal, BigDecimal orderDiscount, BigDecimal orderTotal) {
            count++;
            subtotal = subtotal.add(orderSubtotal);
            discount = discount.add(orderDiscount);
            total = total.add(orderTotal);
        }
    }

    private SalesRow toSalesRow(String label, Totals totals) {
        return new SalesRow(label, totals.count, totals.subtotal, totals.discount, totals.total);
    }

    private SalesReportResponse buildSalesResponse(String periodType, LocalDate from, LocalDate to,
                                                   List<SalesRow> rows) {
        long orders = 0;
        BigDecimal subtotal = ZERO_MONEY;
        BigDecimal discount = ZERO_MONEY;
        BigDecimal total = ZERO_MONEY;
        for (SalesRow row : rows) {
            orders += row.getOrderCount();
            subtotal = subtotal.add(row.getSubtotal());
            discount = discount.add(row.getDiscount());
            total = total.add(row.getTotal());
        }
        return new SalesReportResponse(periodType, from, to, rows, orders, subtotal, discount, total);
    }

    /** All active products (with category and supplier loaded), optionally of one category. */
    private List<Product> activeProducts(Long categoryId) {
        return productRepository.search(null, categoryId, Pageable.unpaged()).getContent();
    }

    private StockReportRow toStockRow(Product product) {
        int shortfall = Math.max(0, product.getMinStockLevel() - product.getQuantity());
        String status = (product.getQuantity() == 0) ? "OUT" : (product.isLowStock() ? "LOW" : "OK");
        BigDecimal quantity = BigDecimal.valueOf(product.getQuantity());
        return new StockReportRow(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getCategory().getName(),
                product.getSupplier() != null ? product.getSupplier().getName() : null,
                product.getQuantity(),
                product.getMinStockLevel(),
                product.getPurchasePrice(),
                product.getSellingPrice(),
                product.getPurchasePrice().multiply(quantity),
                product.getSellingPrice().multiply(quantity),
                shortfall,
                product.getPurchasePrice().multiply(BigDecimal.valueOf(shortfall)),
                status);
    }

    private StockReportResponse buildStockResponse(List<StockReportRow> rows, boolean withCategories) {
        long units = 0;
        long low = 0;
        long out = 0;
        BigDecimal cost = ZERO_MONEY;
        BigDecimal retail = ZERO_MONEY;
        BigDecimal reorder = ZERO_MONEY;
        Map<String, BigDecimal> perCategory = new TreeMap<>();

        for (StockReportRow row : rows) {
            units += row.getQuantity();
            cost = cost.add(row.getStockValue());
            retail = retail.add(row.getRetailValue());
            reorder = reorder.add(row.getReorderCost());
            if (!"OK".equals(row.getStatus())) {
                low++;
            }
            if ("OUT".equals(row.getStatus())) {
                out++;
            }
            perCategory.merge(row.getCategoryName(), row.getStockValue(), BigDecimal::add);
        }

        List<String> categoryNames = withCategories ? new ArrayList<>(perCategory.keySet()) : List.of();
        List<BigDecimal> categoryValues = withCategories ? new ArrayList<>(perCategory.values()) : List.of();
        return new StockReportResponse(rows, rows.size(), units, cost, retail, low, out, reorder,
                categoryNames, categoryValues);
    }

    private String salesCsv(String firstHeader, SalesReportResponse report) {
        CsvBuilder csv = new CsvBuilder().row(firstHeader, "Orders", "Subtotal", "Discount", "Total Sales");
        for (SalesRow row : report.getRows()) {
            csv.row(row.getLabel(), row.getOrderCount(), row.getSubtotal(), row.getDiscount(), row.getTotal());
        }
        return csv.row("TOTAL", report.getTotalOrders(), report.getTotalSubtotal(),
                report.getTotalDiscount(), report.getTotalSales()).build();
    }

    /** Both dates are set: the start must not be after the end, and the range must not be too long. */
    private void checkRange(LocalDate from, LocalDate to, int maxDays) {
        if (from.isAfter(to)) {
            throw new BusinessRuleException("from", "The start date must not be after the end date");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > maxDays) {
            throw new BusinessRuleException("to", "The date range can be at most " + maxDays + " days");
        }
    }

    /** The dates are optional. When both are given, the start must not be after the end. */
    private void checkOptionalRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessRuleException("from", "The start date must not be after the end date");
        }
    }
}