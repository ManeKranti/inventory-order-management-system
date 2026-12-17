package com.inventory.management.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.entity.Category;
import com.inventory.management.entity.CustomerOrder;
import com.inventory.management.entity.InventoryTransaction;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.entity.Product;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.entity.User;

/**
 * Checks the entities and repositories against the sample data from 02_sample_data.sql.
 * Every test runs inside a transaction that is rolled back, so no data is changed.
 */
@SpringBootTest
@Transactional
class RepositoryIntegrationTests {

    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private SupplierRepository supplierRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CustomerOrderRepository customerOrderRepository;
    @Autowired
    private OrderItemRepository orderItemRepository;
    @Autowired
    private InventoryTransactionRepository inventoryTransactionRepository;

    @Test
    void sampleDataRowCountsAreCorrect() {
        assertEquals(2, roleRepository.count());
        assertEquals(3, userRepository.count());
        assertEquals(6, categoryRepository.count());
        assertEquals(5, supplierRepository.count());
        assertEquals(8, customerRepository.count());
        assertEquals(15, productRepository.count());
        assertEquals(6, customerOrderRepository.count());
        assertEquals(14, orderItemRepository.count());
        assertEquals(34, inventoryTransactionRepository.count());
    }

    @Test
    void userIsLoadedTogetherWithRole() {
        User admin = userRepository.findByUsername("admin").orElseThrow();
        assertEquals("ADMIN", admin.getRole().getName());
        assertTrue(admin.isEnabled());
        assertEquals(60, admin.getPassword().length());

        User staff = userRepository.findByUsername("staff1").orElseThrow();
        assertEquals("STAFF", staff.getRole().getName());
    }

    @Test
    void productCanBeFoundBySku() {
        Product product = productRepository.findBySku("ELC-001").orElseThrow();
        assertEquals("LED Monitor 22 inch", product.getName());
        assertEquals("Electronics", product.getCategory().getName());
        assertEquals("TechSource Distributors", product.getSupplier().getName());
        assertEquals(38, product.getQuantity());
        assertTrue(productRepository.existsBySku("ELC-001"));
        assertFalse(productRepository.existsBySku("NOPE-999"));
    }

    @Test
    void productSearchFiltersByKeywordAndCategory() {
        Page<Product> byName = productRepository.search("mouse", null, PageRequest.of(0, 10));
        assertEquals(1, byName.getTotalElements());
        assertEquals("CMP-001", byName.getContent().get(0).getSku());

        Page<Product> byCategory = productRepository.search(null, 3L, PageRequest.of(0, 10));
        assertEquals(3, byCategory.getTotalElements());

        Page<Product> bySkuPart = productRepository.search("off-", null, PageRequest.of(0, 10));
        assertEquals(3, bySkuPart.getTotalElements());

        Page<Product> everything = productRepository.search(null, null, PageRequest.of(0, 5));
        assertEquals(15, everything.getTotalElements());
        assertEquals(5, everything.getContent().size());
    }

    @Test
    void lowStockProductsAreFound() {
        List<Product> lowStock = productRepository.findLowStockProducts();
        Set<String> skus = lowStock.stream().map(Product::getSku).collect(Collectors.toSet());
        assertEquals(Set.of("MOB-003", "OFF-003"), skus);
        assertEquals(2, productRepository.countLowStock());
        assertTrue(lowStock.get(0).isLowStock());
    }

    @Test
    void productCanBeLockedForUpdate() {
        Product locked = productRepository.findByIdForUpdate(1L).orElseThrow();
        assertEquals("ELC-001", locked.getSku());
    }

    @Test
    void orderWithItemsAndRelationsIsLoaded() {
        CustomerOrder order = customerOrderRepository.findByOrderNumber("ORD-20261118-001").orElseThrow();
        assertEquals(OrderStatus.DELIVERED, order.getStatus());
        assertEquals(0, new BigDecimal("18195").compareTo(order.getTotalAmount()));
        assertEquals("Amit Verma", order.getCustomer().getName());
        assertEquals("staff1", order.getCreatedBy().getUsername());
        assertEquals(2, order.getItems().size());
        assertEquals(2, orderItemRepository.findByCustomerOrderId(order.getId()).size());
    }

    @Test
    void recentOrdersAreNewestFirst() {
        List<CustomerOrder> recent = customerOrderRepository.findTop5ByOrderByOrderDateDesc();
        assertEquals(5, recent.size());
        assertEquals("ORD-20261201-002", recent.get(0).getOrderNumber());
    }

    @Test
    void totalSalesExcludeCancelledOrders() {
        BigDecimal sales = customerOrderRepository.sumTotalAmountByStatusNot(OrderStatus.CANCELLED);
        assertNotNull(sales);
        assertEquals(0, new BigDecimal("69396").compareTo(sales));
        assertEquals(1, customerOrderRepository.countByStatus(OrderStatus.CANCELLED));
    }

    @Test
    void highestOrderNumberForPrefixIsFound() {
        assertEquals("ORD-20261201-002",
                customerOrderRepository.findMaxOrderNumberWithPrefix("ORD-20261201-"));
        assertNull(customerOrderRepository.findMaxOrderNumberWithPrefix("ORD-20300101-"));
    }

    @Test
    void stockHistoryOfOneProductIsNewestFirst() {
        List<InventoryTransaction> history =
                inventoryTransactionRepository.findByProductIdOrderByCreatedAtDescIdDesc(9L);
        assertEquals(4, history.size());
        assertEquals(TransactionType.ORDER_CANCEL, history.get(0).getTransactionType());
        assertEquals(19, history.get(0).getQuantityAfter());
        assertEquals("MOB-003", history.get(0).getProduct().getSku());
    }

    @Test
    void newCategoryCanBeSavedAndIsRolledBack() {
        Category saved = categoryRepository.saveAndFlush(new Category("Test Category", "Created by a test"));
        assertNotNull(saved.getId());
        assertNotNull(saved.getCreatedAt());
        assertTrue(categoryRepository.existsByNameIgnoreCase("test category"));
        assertTrue(categoryRepository.existsByNameIgnoreCase("ELECTRONICS"));
    }
}