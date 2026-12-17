package com.inventory.management.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.AdminDashboardResponse;
import com.inventory.management.dto.OrderDetailResponse;
import com.inventory.management.dto.OrderItemRequest;
import com.inventory.management.dto.OrderRequest;
import com.inventory.management.dto.StaffDashboardResponse;
import com.inventory.management.repository.CustomerRepository;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.repository.UserRepository;

/**
 * Checks DashboardService against the sample data. Every test is rolled back.
 * All tests run as ADMIN unless a test says otherwise.
 */
@SpringBootTest
@Transactional
@WithMockUser(roles = "ADMIN")
class DashboardServiceTests {

    private static final DateTimeFormatter LABEL_FORMAT = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);

    @Autowired
    private DashboardService dashboardService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private UserRepository userRepository;

    @Test
    void adminDashboardNumbersMatchTheSampleData() {
        AdminDashboardResponse dashboard = dashboardService.getAdminDashboard();

        assertEquals(15, dashboard.getTotalProducts());
        assertEquals(6, dashboard.getTotalCategories());
        assertEquals(5, dashboard.getTotalSuppliers());
        assertEquals(8, dashboard.getTotalCustomers());
        assertEquals(6, dashboard.getTotalOrders());
        assertEquals(0, new BigDecimal("69396").compareTo(dashboard.getTotalSales()));
        assertEquals(2, dashboard.getLowStockCount());
        assertEquals(0, dashboard.getOutOfStockCount());
        assertEquals(1, dashboard.getPendingOrders());

        assertEquals(5, dashboard.getRecentOrders().size());
        assertEquals("ORD-20261201-002", dashboard.getRecentOrders().get(0).getOrderNumber());

        assertEquals(2, dashboard.getLowStockProducts().size());
        assertEquals("OFF-003", dashboard.getLowStockProducts().get(0).getSku());

        assertEquals(List.of("PENDING", "CONFIRMED", "SHIPPED", "DELIVERED", "CANCELLED"),
                dashboard.getStatusLabels());
        assertEquals(List.of(1L, 1L, 1L, 2L, 1L), dashboard.getStatusValues());
    }

    @Test
    void salesChartHasOneEntryPerDayAndLeavesOutCancelledOrders() {
        AdminDashboardResponse before = dashboardService.getAdminDashboard();
        LocalDate today = LocalDate.now();

        assertEquals(30, before.getSalesLabels().size());
        assertEquals(30, before.getSalesValues().size());
        assertEquals(today.minusDays(29).format(LABEL_FORMAT), before.getSalesLabels().get(0));
        assertEquals(today.format(LABEL_FORMAT), before.getSalesLabels().get(29));
        assertEquals(0, BigDecimal.ZERO.compareTo(before.getSalesValues().get(29)));

        // A new order today (1 speaker costs 1599.00) shows up in today's bar
        OrderItemRequest line = new OrderItemRequest();
        line.setProductId(productRepository.findBySku("ELC-002").orElseThrow().getId());
        line.setQuantity(1);
        OrderRequest request = new OrderRequest();
        request.setCustomerId(customerRepository.findByPhone("9876500011").orElseThrow().getId());
        request.setItems(new ArrayList<>(List.of(line)));
        OrderDetailResponse order = orderService.create(request,
                userRepository.findByUsername("admin").orElseThrow().getId());

        AdminDashboardResponse afterOrder = dashboardService.getAdminDashboard();
        assertEquals(0, new BigDecimal("1599").compareTo(afterOrder.getSalesValues().get(29)));
        assertEquals(0, new BigDecimal("70995").compareTo(afterOrder.getTotalSales()));

        // A cancelled order is not counted any more
        orderService.cancel(order.getId(), userRepository.findByUsername("admin").orElseThrow().getId());

        AdminDashboardResponse afterCancel = dashboardService.getAdminDashboard();
        assertEquals(0, BigDecimal.ZERO.compareTo(afterCancel.getSalesValues().get(29)));
        assertEquals(0, new BigDecimal("69396").compareTo(afterCancel.getTotalSales()));
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void staffDashboardHasOnlyTheAllowedData() {
        StaffDashboardResponse dashboard = dashboardService.getStaffDashboard();

        assertEquals(15, dashboard.getTotalProducts());
        assertEquals(8, dashboard.getTotalCustomers());
        assertEquals(6, dashboard.getTotalOrders());
        assertEquals(1, dashboard.getPendingOrders());
        assertEquals(2, dashboard.getLowStockCount());
        assertEquals(5, dashboard.getRecentOrders().size());
        assertEquals(2, dashboard.getLowStockProducts().size());

        assertThrows(AccessDeniedException.class, () -> dashboardService.getAdminDashboard());
    }

    @Test
    void adminCanAlsoOpenTheStaffDashboardData() {
        StaffDashboardResponse dashboard = dashboardService.getStaffDashboard();
        assertEquals(15, dashboard.getTotalProducts());
        assertTrue(dashboard.getRecentOrders().size() <= 5);
    }
}