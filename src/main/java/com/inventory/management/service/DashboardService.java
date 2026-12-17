package com.inventory.management.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.AdminDashboardResponse;
import com.inventory.management.dto.LowStockProductResponse;
import com.inventory.management.dto.OrderSummaryResponse;
import com.inventory.management.dto.StaffDashboardResponse;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.repository.CategoryRepository;
import com.inventory.management.repository.CustomerOrderRepository;
import com.inventory.management.repository.CustomerRepository;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.repository.SupplierRepository;

/**
 * Collects the numbers for the dashboards. The ADMIN dashboard needs the ADMIN role.
 * The STAFF dashboard is open to ADMIN and STAFF and contains less data.
 */
@Service
@PreAuthorize("hasAnyRole('ADMIN','STAFF')")
public class DashboardService {

    /** How many days the sales chart shows (today and the 29 days before). */
    static final int SALES_DAYS = 30;

    /** How many rows the "recent orders" and "low stock" lists show. */
    private static final int LIST_SIZE = 5;

    private static final DateTimeFormatter LABEL_FORMAT = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final CustomerRepository customerRepository;
    private final CustomerOrderRepository customerOrderRepository;
    private final OrderService orderService;
    private final StockService stockService;

    public DashboardService(ProductRepository productRepository,
                            CategoryRepository categoryRepository,
                            SupplierRepository supplierRepository,
                            CustomerRepository customerRepository,
                            CustomerOrderRepository customerOrderRepository,
                            OrderService orderService,
                            StockService stockService) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
        this.customerRepository = customerRepository;
        this.customerOrderRepository = customerOrderRepository;
        this.orderService = orderService;
        this.stockService = stockService;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public AdminDashboardResponse getAdminDashboard() {
        AdminDashboardResponse dashboard = new AdminDashboardResponse();
        dashboard.setTotalProducts(productRepository.countByActiveTrue());
        dashboard.setTotalCategories(categoryRepository.count());
        dashboard.setTotalSuppliers(supplierRepository.count());
        dashboard.setTotalCustomers(customerRepository.count());
        dashboard.setTotalOrders(customerOrderRepository.count());
        dashboard.setTotalSales(totalSales());
        dashboard.setLowStockCount(productRepository.countLowStock());
        dashboard.setOutOfStockCount(productRepository.countByActiveTrueAndQuantity(0));
        dashboard.setPendingOrders(customerOrderRepository.countByStatus(OrderStatus.PENDING));
        dashboard.setRecentOrders(recentOrders());
        dashboard.setLowStockProducts(lowStockProducts());

        // Chart 1: sales per day for the last 30 days
        LocalDate today = LocalDate.now();
        LocalDate firstDay = today.minusDays(SALES_DAYS - 1L);
        Map<LocalDate, BigDecimal> salesPerDay = salesPerDay(firstDay, today);
        List<String> salesLabels = new ArrayList<>();
        List<BigDecimal> salesValues = new ArrayList<>();
        for (int i = 0; i < SALES_DAYS; i++) {
            LocalDate day = firstDay.plusDays(i);
            salesLabels.add(day.format(LABEL_FORMAT));
            salesValues.add(salesPerDay.getOrDefault(day, BigDecimal.ZERO));
        }
        dashboard.setSalesLabels(salesLabels);
        dashboard.setSalesValues(salesValues);

        // Chart 2: number of orders per status
        List<String> statusLabels = new ArrayList<>();
        List<Long> statusValues = new ArrayList<>();
        for (OrderStatus status : OrderStatus.values()) {
            statusLabels.add(status.name());
            statusValues.add(customerOrderRepository.countByStatus(status));
        }
        dashboard.setStatusLabels(statusLabels);
        dashboard.setStatusValues(statusValues);

        return dashboard;
    }

    @Transactional(readOnly = true)
    public StaffDashboardResponse getStaffDashboard() {
        StaffDashboardResponse dashboard = new StaffDashboardResponse();
        dashboard.setTotalProducts(productRepository.countByActiveTrue());
        dashboard.setTotalCustomers(customerRepository.count());
        dashboard.setTotalOrders(customerOrderRepository.count());
        dashboard.setPendingOrders(customerOrderRepository.countByStatus(OrderStatus.PENDING));
        dashboard.setLowStockCount(productRepository.countLowStock());
        dashboard.setRecentOrders(recentOrders());
        dashboard.setLowStockProducts(lowStockProducts());
        return dashboard;
    }

    // ---------- private helpers ----------

    /** Total sales: every order except the cancelled ones. */
    private BigDecimal totalSales() {
        BigDecimal sales = customerOrderRepository.sumTotalAmountByStatusNot(OrderStatus.CANCELLED);
        return sales == null ? BigDecimal.ZERO : sales;
    }

    private List<OrderSummaryResponse> recentOrders() {
        return orderService.search(null, null, null, null, 0, LIST_SIZE).getContent();
    }

    private List<LowStockProductResponse> lowStockProducts() {
        return stockService.getLowStockProducts().stream().limit(LIST_SIZE).toList();
    }

    /** Adds up the totals of the non-cancelled orders for each day from firstDay to lastDay (both included). */
    private Map<LocalDate, BigDecimal> salesPerDay(LocalDate firstDay, LocalDate lastDay) {
        List<Object[]> rows = customerOrderRepository.findOrderDatesAndTotals(
                firstDay.atStartOfDay(), lastDay.plusDays(1).atStartOfDay(), OrderStatus.CANCELLED);

        Map<LocalDate, BigDecimal> perDay = new HashMap<>();
        for (Object[] row : rows) {
            LocalDate day = ((LocalDateTime) row[0]).toLocalDate();
            BigDecimal amount = (BigDecimal) row[1];
            perDay.merge(day, amount, BigDecimal::add);
        }
        return perDay;
    }
}