package com.inventory.management.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.InventoryTransactionResponse;
import com.inventory.management.dto.ProductRequest;
import com.inventory.management.dto.ProductResponse;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.CategoryRepository;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.repository.UserRepository;

/**
 * Checks ProductService against the sample data. Every test is rolled back.
 */
@SpringBootTest
@Transactional
class ProductServiceTests {

    @Autowired
    private ProductService productService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private UserRepository userRepository;

    private Long adminId() {
        return userRepository.findByUsername("admin").orElseThrow().getId();
    }

    private Long categoryId(String name) {
        return categoryRepository.findByNameIgnoreCase(name).orElseThrow().getId();
    }

    private Long productId(String sku) {
        return productRepository.findBySku(sku).orElseThrow().getId();
    }

    private ProductRequest validRequest(String sku) {
        ProductRequest request = new ProductRequest();
        request.setSku(sku);
        request.setName("Test Product");
        request.setDescription("Created by a test");
        request.setCategoryId(categoryId("Electronics"));
        request.setSupplierId(null);
        request.setPurchasePrice(new BigDecimal("100.00"));
        request.setSellingPrice(new BigDecimal("150.00"));
        request.setQuantity(5);
        request.setMinStockLevel(2);
        return request;
    }

    // ---------- reading and searching ----------

    @Test
    void searchFindsProductsByKeywordAndCategory() {
        Page<ProductResponse> byName = productService.search("mouse", null, 0, 10);
        assertEquals(1, byName.getTotalElements());
        assertEquals("CMP-001", byName.getContent().get(0).getSku());
        assertEquals("Computer Accessories", byName.getContent().get(0).getCategoryName());

        Page<ProductResponse> byCategory = productService.search(null, categoryId("Electronics"), 0, 10);
        assertEquals(3, byCategory.getTotalElements());

        Page<ProductResponse> firstPage = productService.search("  ", null, 0, 5);
        assertEquals(15, firstPage.getTotalElements());
        assertEquals(5, firstPage.getContent().size());
        assertEquals("A4 Paper Ream 500 Sheets", firstPage.getContent().get(0).getName());
    }

    @Test
    void findByIdThrowsWhenProductDoesNotExist() {
        assertThrows(ResourceNotFoundException.class, () -> productService.findById(999999L));
    }

    @Test
    void historyOfOneProductIsNewestFirst() {
        Long id = productId("MOB-003");

        List<InventoryTransactionResponse> history = productService.getRecentHistory(id, 10);

        assertEquals(4, history.size());
        assertEquals(TransactionType.ORDER_CANCEL, history.get(0).getTransactionType());
        assertEquals("ORD-20261201-002", history.get(0).getOrderNumber());
        assertEquals(19, history.get(0).getQuantityAfter());
        assertEquals(2, productService.getRecentHistory(id, 2).size());
    }

    // ---------- creating ----------

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanCreateProductWithOpeningStockHistory() {
        ProductResponse created = productService.create(validRequest("test-001"), adminId());

        assertNotNull(created.getId());
        assertEquals("TEST-001", created.getSku());
        assertEquals(5, created.getQuantity());
        assertEquals(0, new BigDecimal("150.00").compareTo(created.getSellingPrice()));

        List<InventoryTransactionResponse> history = productService.getRecentHistory(created.getId(), 10);
        assertEquals(1, history.size());
        assertEquals(TransactionType.STOCK_IN, history.get(0).getTransactionType());
        assertEquals(0, history.get(0).getQuantityBefore());
        assertEquals(5, history.get(0).getQuantityAfter());
        assertEquals("Opening stock", history.get(0).getReason());
        assertEquals("System Administrator", history.get(0).getPerformedByName());

        assertEquals(1, productService.search("test-001", null, 0, 10).getTotalElements());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void duplicateSkuIsRejectedIgnoringCase() {
        productService.create(validRequest("TEST-002"), adminId());

        assertThrows(DuplicateResourceException.class,
                () -> productService.create(validRequest("test-002"), adminId()));
        assertThrows(DuplicateResourceException.class,
                () -> productService.create(validRequest("elc-001"), adminId()));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void unknownCategoryOrSupplierIsRejected() {
        ProductRequest wrongCategory = validRequest("TEST-003");
        wrongCategory.setCategoryId(999999L);
        assertThrows(ResourceNotFoundException.class, () -> productService.create(wrongCategory, adminId()));

        ProductRequest wrongSupplier = validRequest("TEST-004");
        wrongSupplier.setSupplierId(999999L);
        assertThrows(ResourceNotFoundException.class, () -> productService.create(wrongSupplier, adminId()));
    }

    // ---------- updating ----------

    @Test
    @WithMockUser(roles = "ADMIN")
    void updateChangesFieldsButNeverTheQuantity() {
        ProductResponse created = productService.create(validRequest("TEST-005"), adminId());

        ProductRequest change = validRequest("TEST-005");
        change.setName("Renamed Product");
        change.setMinStockLevel(9);
        change.setSellingPrice(new BigDecimal("199.99"));
        change.setQuantity(999);
        ProductResponse updated = productService.update(created.getId(), change);

        assertEquals("Renamed Product", updated.getName());
        assertEquals(9, updated.getMinStockLevel());
        assertEquals(0, new BigDecimal("199.99").compareTo(updated.getSellingPrice()));
        assertEquals(5, updated.getQuantity());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void updateRejectsSkuOfAnotherProduct() {
        ProductResponse created = productService.create(validRequest("TEST-006"), adminId());

        ProductRequest change = validRequest("elc-001");
        assertThrows(DuplicateResourceException.class, () -> productService.update(created.getId(), change));
    }

    // ---------- deleting ----------

    @Test
    @WithMockUser(roles = "ADMIN")
    void productWithoutAnyHistoryIsErased() {
        ProductRequest request = validRequest("TEST-007");
        request.setQuantity(0);
        ProductResponse created = productService.create(request, adminId());

        boolean erased = productService.delete(created.getId());

        assertTrue(erased);
        assertThrows(ResourceNotFoundException.class, () -> productService.findById(created.getId()));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void productWithHistoryIsOnlyHidden() {
        Long id = productId("ELC-001");

        boolean erased = productService.delete(id);

        assertFalse(erased);
        assertFalse(productRepository.findById(id).orElseThrow().isActive());
        assertThrows(ResourceNotFoundException.class, () -> productService.findById(id));
        assertEquals(0, productService.search("ELC-001", null, 0, 10).getTotalElements());
    }

    // ---------- STAFF ----------

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCanSearchButCannotChangeProducts() {
        assertEquals(1, productService.search("mouse", null, 0, 10).getTotalElements());

        ProductRequest request = validRequest("TEST-008");
        assertThrows(AccessDeniedException.class, () -> productService.create(request, adminId()));
        assertThrows(AccessDeniedException.class, () -> productService.update(productId("ELC-001"), request));
        assertThrows(AccessDeniedException.class, () -> productService.delete(productId("ELC-001")));
    }
}