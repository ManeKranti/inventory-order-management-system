package com.inventory.management.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.OrderDetailResponse;
import com.inventory.management.dto.OrderItemRequest;
import com.inventory.management.dto.OrderRequest;
import com.inventory.management.dto.OrderSummaryResponse;
import com.inventory.management.dto.StockMovementRequest;
import com.inventory.management.entity.InventoryTransaction;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.InsufficientStockException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.CustomerOrderRepository;
import com.inventory.management.repository.CustomerRepository;
import com.inventory.management.repository.InventoryTransactionRepository;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.repository.UserRepository;

/**
 * Checks OrderService against the sample data. Every test is rolled back.
 * All tests run as ADMIN unless a test says otherwise.
 */
@SpringBootTest
@Transactional
@WithMockUser(roles = "ADMIN")
class OrderServiceTests {

    @Autowired
    private OrderService orderService;
    @Autowired
    private StockService stockService;
    @Autowired
    private ProductService productService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private CustomerOrderRepository customerOrderRepository;
    @Autowired
    private InventoryTransactionRepository inventoryTransactionRepository;
    @Autowired
    private UserRepository userRepository;

    // ---------- helpers ----------

    private Long userId(String username) {
        return userRepository.findByUsername(username).orElseThrow().getId();
    }

    private Long customerId() {
        return customerRepository.findByPhone("9876500011").orElseThrow().getId();
    }

    private Long productId(String sku) {
        return productRepository.findBySku(sku).orElseThrow().getId();
    }

    private int quantityOf(String sku) {
        return productRepository.findBySku(sku).orElseThrow().getQuantity();
    }

    private Long orderId(String orderNumber) {
        return customerOrderRepository.findByOrderNumber(orderNumber).orElseThrow().getId();
    }

    private OrderItemRequest line(String sku, int quantity) {
        OrderItemRequest line = new OrderItemRequest();
        line.setProductId(productId(sku));
        line.setQuantity(quantity);
        return line;
    }

    private OrderRequest request(String discount, OrderItemRequest... lines) {
        OrderRequest request = new OrderRequest();
        request.setCustomerId(customerId());
        request.setDiscountAmount(new BigDecimal(discount));
        request.setItems(new ArrayList<>(List.of(lines)));
        return request;
    }

    // ---------- creating ----------

    @Test
    void createOrderCalculatesTotalsAndReducesStock() {
        OrderDetailResponse order = orderService.create(
                request("195.00", line("ELC-001", 2), line("CMP-001", 3)), userId("staff1"));

        assertNotNull(order.getId());
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertTrue(order.getOrderNumber().matches("ORD-\\d{8}-\\d{3,}"));
        assertEquals(2, order.getItems().size());
        assertEquals(0, new BigDecimal("18195.00").compareTo(order.getSubtotal()));
        assertEquals(0, new BigDecimal("195.00").compareTo(order.getDiscountAmount()));
        assertEquals(0, new BigDecimal("18000.00").compareTo(order.getTotalAmount()));
        assertEquals("Amit Verma", order.getCustomerName());
        assertEquals("Rahul Sharma", order.getCreatedByName());

        assertEquals(36, quantityOf("ELC-001"));
        assertEquals(164, quantityOf("CMP-001"));

        InventoryTransaction latest = inventoryTransactionRepository
                .findByProductIdOrderByCreatedAtDescIdDesc(productId("ELC-001")).get(0);
        assertEquals(TransactionType.ORDER_SALE, latest.getTransactionType());
        assertEquals(-2, latest.getQuantityChange());
        assertEquals(38, latest.getQuantityBefore());
        assertEquals(36, latest.getQuantityAfter());
        assertEquals(order.getOrderNumber(), latest.getCustomerOrder().getOrderNumber());
    }

    @Test
    void sameProductTwiceIsMergedIntoOneLine() {
        OrderDetailResponse order = orderService.create(
                request("0", line("ELC-001", 2), line("ELC-001", 3)), userId("staff1"));

        assertEquals(1, order.getItems().size());
        assertEquals(5, order.getItems().get(0).getQuantity());
        assertEquals(33, quantityOf("ELC-001"));
    }

    @Test
    void insufficientStockRejectsTheWholeOrder() {
        // OFF-003 has only 5 units, so the order must fail and ELC-001 must stay untouched
        OrderRequest request = request("0", line("ELC-001", 2), line("OFF-003", 6));

        InsufficientStockException error = assertThrows(InsufficientStockException.class,
                () -> orderService.create(request, userId("staff1")));

        assertEquals(5, error.getAvailableQuantity());
        assertEquals(6, error.getRequestedQuantity());
        assertEquals(38, quantityOf("ELC-001"));
        assertEquals(5, quantityOf("OFF-003"));
        assertEquals(6, customerOrderRepository.count());
    }

    @Test
    void hiddenProductCannotBeOrdered() {
        assertFalse(productService.delete(productId("ELC-001")));

        OrderRequest request = request("0", line("ELC-001", 1));
        assertThrows(ResourceNotFoundException.class, () -> orderService.create(request, userId("staff1")));
    }

    @Test
    void discountMustNotBeNegativeOrMoreThanSubtotal() {
        // One speaker costs 1599.00
        BusinessRuleException tooHigh = assertThrows(BusinessRuleException.class,
                () -> orderService.create(request("1600.00", line("ELC-002", 1)), userId("staff1")));
        assertEquals("discountAmount", tooHigh.getField());

        BusinessRuleException negative = assertThrows(BusinessRuleException.class,
                () -> orderService.create(request("-1", line("ELC-002", 1)), userId("staff1")));
        assertEquals("discountAmount", negative.getField());
        assertEquals(60, quantityOf("ELC-002"));

        // A discount equal to the subtotal is allowed and gives a total of zero
        OrderDetailResponse free = orderService.create(request("1599.00", line("ELC-002", 1)), userId("staff1"));
        assertEquals(0, BigDecimal.ZERO.compareTo(free.getTotalAmount()));
    }

    @Test
    void orderNumbersCountUp() {
        OrderDetailResponse first = orderService.create(request("0", line("ELC-002", 1)), userId("staff1"));
        OrderDetailResponse second = orderService.create(request("0", line("ELC-002", 1)), userId("staff1"));

        String prefix = "ORD-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        assertTrue(first.getOrderNumber().startsWith(prefix));
        assertTrue(second.getOrderNumber().startsWith(prefix));

        int firstNumber = Integer.parseInt(first.getOrderNumber().substring(prefix.length()));
        int secondNumber = Integer.parseInt(second.getOrderNumber().substring(prefix.length()));
        assertEquals(firstNumber + 1, secondNumber);
    }

    // ---------- status ----------

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCanCreateOrdersAndMoveStatusForwardStepByStep() {
        OrderDetailResponse order = orderService.create(request("0", line("ELC-002", 1)), userId("staff1"));
        Long id = order.getId();

        // Steps cannot be skipped, and cancelling has its own action
        assertThrows(BusinessRuleException.class, () -> orderService.updateStatus(id, OrderStatus.SHIPPED));
        assertThrows(BusinessRuleException.class, () -> orderService.updateStatus(id, OrderStatus.CANCELLED));

        assertEquals(OrderStatus.CONFIRMED, orderService.updateStatus(id, OrderStatus.CONFIRMED).getStatus());
        assertEquals(OrderStatus.SHIPPED, orderService.updateStatus(id, OrderStatus.SHIPPED).getStatus());
        assertEquals(OrderStatus.DELIVERED, orderService.updateStatus(id, OrderStatus.DELIVERED).getStatus());

        // A delivered order is final
        assertThrows(BusinessRuleException.class, () -> orderService.updateStatus(id, OrderStatus.SHIPPED));
        assertThrows(BusinessRuleException.class, () -> orderService.updateStatus(id, OrderStatus.CONFIRMED));
    }

    // ---------- cancelling ----------

    @Test
    void cancelRestoresStockAndWritesHistory() {
        OrderDetailResponse order = orderService.create(
                request("0", line("ELC-001", 2), line("MOB-003", 3)), userId("admin"));
        assertEquals(36, quantityOf("ELC-001"));
        assertEquals(16, quantityOf("MOB-003"));

        OrderDetailResponse cancelled = orderService.cancel(order.getId(), userId("admin"));

        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
        assertEquals(38, quantityOf("ELC-001"));
        assertEquals(19, quantityOf("MOB-003"));

        InventoryTransaction latest = inventoryTransactionRepository
                .findByProductIdOrderByCreatedAtDescIdDesc(productId("ELC-001")).get(0);
        assertEquals(TransactionType.ORDER_CANCEL, latest.getTransactionType());
        assertEquals(2, latest.getQuantityChange());
        assertEquals(36, latest.getQuantityBefore());
        assertEquals(38, latest.getQuantityAfter());
        assertTrue(latest.getReason().contains(order.getOrderNumber()));

        // A cancelled order cannot be cancelled again or moved on
        assertThrows(BusinessRuleException.class, () -> orderService.cancel(order.getId(), userId("admin")));
        assertThrows(BusinessRuleException.class,
                () -> orderService.updateStatus(order.getId(), OrderStatus.CONFIRMED));
        assertEquals(38, quantityOf("ELC-001"));
    }

    @Test
    void cancelWorksEvenWhenProductWasHidden() {
        OrderDetailResponse order = orderService.create(request("0", line("ELC-001", 2)), userId("admin"));
        assertEquals(36, quantityOf("ELC-001"));

        // The product has history, so deleting it only hides it
        assertFalse(productService.delete(productId("ELC-001")));

        orderService.cancel(order.getId(), userId("admin"));

        assertEquals(38, quantityOf("ELC-001"));
        assertFalse(productRepository.findBySku("ELC-001").orElseThrow().isActive());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCanCancelOnlyPendingOrders() {
        OrderDetailResponse pending = orderService.create(request("0", line("ELC-002", 1)), userId("staff1"));
        assertEquals(OrderStatus.CANCELLED, orderService.cancel(pending.getId(), userId("staff1")).getStatus());
        assertEquals(60, quantityOf("ELC-002"));

        OrderDetailResponse confirmed = orderService.create(request("0", line("ELC-002", 1)), userId("staff1"));
        orderService.updateStatus(confirmed.getId(), OrderStatus.CONFIRMED);

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> orderService.cancel(confirmed.getId(), userId("staff1")));
        assertTrue(error.getMessage().contains("administrator"));
        assertEquals(OrderStatus.CONFIRMED,
                customerOrderRepository.findById(confirmed.getId()).orElseThrow().getStatus());
        assertEquals(59, quantityOf("ELC-002"));
    }

    @Test
    void adminCanCancelConfirmedOrder() {
        // Sample order ORD-20261130-001 is CONFIRMED: 2 x NET-001 and 5 x CMP-003
        Long id = orderId("ORD-20261130-001");
        assertEquals(28, quantityOf("NET-001"));
        assertEquals(145, quantityOf("CMP-003"));

        OrderDetailResponse cancelled = orderService.cancel(id, userId("admin"));

        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
        assertEquals(30, quantityOf("NET-001"));
        assertEquals(150, quantityOf("CMP-003"));
    }

    // ---------- reading ----------

    @Test
    void searchFiltersWork() {
        assertEquals(6, orderService.search(null, null, null, null, 0, 20).getTotalElements());
        assertEquals(1, orderService.search(null, OrderStatus.CANCELLED, null, null, 0, 20).getTotalElements());
        assertEquals(1, orderService.search(null, OrderStatus.PENDING, null, null, 0, 20).getTotalElements());
        assertEquals(2, orderService.search(null, OrderStatus.DELIVERED, null, null, 0, 20).getTotalElements());

        assertEquals(1, orderService.search("amit", null, null, null, 0, 20).getTotalElements());
        assertEquals(1, orderService.search("9876500012", null, null, null, 0, 20).getTotalElements());
        assertEquals(2, orderService.search("ORD-20261201", null, null, null, 0, 20).getTotalElements());

        assertEquals(2, orderService.search(null, null,
                LocalDate.of(2026, 11, 27), LocalDate.of(2026, 11, 30), 0, 20).getTotalElements());

        Page<OrderSummaryResponse> newestFirst = orderService.search(null, null, null, null, 0, 3);
        assertEquals(3, newestFirst.getContent().size());
        assertEquals("ORD-20261201-002", newestFirst.getContent().get(0).getOrderNumber());
    }

    @Test
    void detailShowsItemsAndAllowedActionsForAdmin() {
        OrderDetailResponse delivered = orderService.findById(orderId("ORD-20261118-001"));
        assertEquals(2, delivered.getItems().size());
        assertEquals("Amit Verma", delivered.getCustomerName());
        assertEquals("Rahul Sharma", delivered.getCreatedByName());
        assertTrue(delivered.getNextStatuses().isEmpty());
        assertFalse(delivered.isCanCancel());

        OrderDetailResponse confirmed = orderService.findById(orderId("ORD-20261130-001"));
        assertEquals(List.of(OrderStatus.SHIPPED), confirmed.getNextStatuses());
        assertTrue(confirmed.isCanCancel());

        OrderDetailResponse pending = orderService.findById(orderId("ORD-20261201-001"));
        assertEquals(List.of(OrderStatus.CONFIRMED), pending.getNextStatuses());
        assertTrue(pending.isCanCancel());

        OrderDetailResponse cancelled = orderService.findById(orderId("ORD-20261201-002"));
        assertTrue(cancelled.getNextStatuses().isEmpty());
        assertFalse(cancelled.isCanCancel());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void detailShowsAllowedActionsForStaff() {
        OrderDetailResponse confirmed = orderService.findById(orderId("ORD-20261130-001"));
        assertEquals(List.of(OrderStatus.SHIPPED), confirmed.getNextStatuses());
        assertFalse(confirmed.isCanCancel());

        OrderDetailResponse pending = orderService.findById(orderId("ORD-20261201-001"));
        assertTrue(pending.isCanCancel());
    }

    @Test
    void formOptionsShowOnlyProductsInStock() {
        assertEquals(15, orderService.getProductOptions().size());
        assertEquals(8, orderService.getCustomerOptions().size());

        StockMovementRequest remove = new StockMovementRequest();
        remove.setProductId(productId("FUR-002"));
        remove.setQuantity(13);
        remove.setReason("Sold outside the system");
        stockService.stockOut(remove, userId("admin"));

        assertEquals(14, orderService.getProductOptions().size());
    }
}