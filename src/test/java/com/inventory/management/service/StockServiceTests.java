package com.inventory.management.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.LowStockProductResponse;
import com.inventory.management.dto.StockAdjustmentRequest;
import com.inventory.management.dto.StockMovementRequest;
import com.inventory.management.dto.StockSummaryResponse;
import com.inventory.management.dto.StockTransactionResponse;
import com.inventory.management.entity.InventoryTransaction;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.InsufficientStockException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.InventoryTransactionRepository;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.repository.UserRepository;

/**
 * Checks StockService against the sample data. Every test is rolled back.
 * All tests run as ADMIN unless a test says otherwise.
 */
@SpringBootTest
@Transactional
@WithMockUser(roles = "ADMIN")
class StockServiceTests {

    @Autowired
    private StockService stockService;
    @Autowired
    private ProductService productService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private InventoryTransactionRepository inventoryTransactionRepository;
    @Autowired
    private UserRepository userRepository;

    // ---------- helpers ----------

    private Long adminId() {
        return userRepository.findByUsername("admin").orElseThrow().getId();
    }

    private Long productId(String sku) {
        return productRepository.findBySku(sku).orElseThrow().getId();
    }

    private int quantityOf(String sku) {
        return productRepository.findBySku(sku).orElseThrow().getQuantity();
    }

    private StockMovementRequest movement(Long productId, int quantity, String reason) {
        StockMovementRequest request = new StockMovementRequest();
        request.setProductId(productId);
        request.setQuantity(quantity);
        request.setReason(reason);
        return request;
    }

    private StockAdjustmentRequest adjustment(Long productId, int newQuantity, String reason) {
        StockAdjustmentRequest request = new StockAdjustmentRequest();
        request.setProductId(productId);
        request.setNewQuantity(newQuantity);
        request.setReason(reason);
        return request;
    }

    // ---------- stock in / out / adjustment ----------

    @Test
    void stockInAddsQuantityAndWritesHistory() {
        Long id = productId("ELC-001");

        StockTransactionResponse result = stockService.stockIn(movement(id, 12, "Purchase from supplier"), adminId());

        assertNotNull(result.getId());
        assertEquals(TransactionType.STOCK_IN, result.getTransactionType());
        assertEquals(12, result.getQuantityChange());
        assertEquals(38, result.getQuantityBefore());
        assertEquals(50, result.getQuantityAfter());
        assertEquals("System Administrator", result.getPerformedByName());
        assertEquals(50, quantityOf("ELC-001"));
    }

    @Test
    void stockOutRemovesQuantityAndNeedsReason() {
        Long id = productId("ELC-001");

        StockTransactionResponse result = stockService.stockOut(movement(id, 5, "Damaged in storage"), adminId());
        assertEquals(TransactionType.STOCK_OUT, result.getTransactionType());
        assertEquals(-5, result.getQuantityChange());
        assertEquals(33, result.getQuantityAfter());
        assertEquals(33, quantityOf("ELC-001"));

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> stockService.stockOut(movement(id, 1, null), adminId()));
        assertEquals("reason", error.getField());
        assertEquals(33, quantityOf("ELC-001"));
    }

    @Test
    void stockOutCannotMakeStockNegative() {
        Long id = productId("ELC-001");

        InsufficientStockException error = assertThrows(InsufficientStockException.class,
                () -> stockService.stockOut(movement(id, 39, "Too many"), adminId()));
        assertEquals(38, error.getAvailableQuantity());
        assertEquals(39, error.getRequestedQuantity());
        assertEquals("quantity", error.getField());
        assertEquals(38, quantityOf("ELC-001"));

        // Taking exactly what is available is allowed and leaves zero
        StockTransactionResponse result = stockService.stockOut(movement(id, 38, "Clear the shelf"), adminId());
        assertEquals(0, result.getQuantityAfter());

        assertThrows(InsufficientStockException.class,
                () -> stockService.stockOut(movement(id, 1, "One more"), adminId()));
        assertEquals(0, quantityOf("ELC-001"));
    }

    @Test
    void adjustmentSetsTheCountedQuantity() {
        Long id = productId("ELC-001");

        StockTransactionResponse down = stockService.adjust(adjustment(id, 30, "Physical count"), adminId());
        assertEquals(TransactionType.ADJUSTMENT, down.getTransactionType());
        assertEquals(-8, down.getQuantityChange());
        assertEquals(38, down.getQuantityBefore());
        assertEquals(30, down.getQuantityAfter());

        StockTransactionResponse up = stockService.adjust(adjustment(id, 45, "Found more stock"), adminId());
        assertEquals(15, up.getQuantityChange());
        assertEquals(45, quantityOf("ELC-001"));

        BusinessRuleException same = assertThrows(BusinessRuleException.class,
                () -> stockService.adjust(adjustment(id, 45, "No change"), adminId()));
        assertEquals("newQuantity", same.getField());

        BusinessRuleException noReason = assertThrows(BusinessRuleException.class,
                () -> stockService.adjust(adjustment(id, 10, null), adminId()));
        assertEquals("reason", noReason.getField());

        StockTransactionResponse zero = stockService.adjust(adjustment(id, 0, "Nothing left"), adminId());
        assertEquals(-45, zero.getQuantityChange());
        assertEquals(0, quantityOf("ELC-001"));
    }

    @Test
    void hiddenOrUnknownProductCannotBeChanged() {
        Long id = productId("ELC-001");
        assertFalse(productService.delete(id));

        assertThrows(ResourceNotFoundException.class,
                () -> stockService.stockIn(movement(id, 1, "Hidden product"), adminId()));
        assertThrows(ResourceNotFoundException.class,
                () -> stockService.stockIn(movement(999999L, 1, "Unknown product"), adminId()));
    }

    @Test
    void quantitiesAndHistoryStayConsistent() {
        Long id = productId("CMP-001");

        stockService.stockIn(movement(id, 3, "In"), adminId());
        stockService.stockOut(movement(id, 20, "Out"), adminId());
        stockService.adjust(adjustment(id, 160, "Count"), adminId());

        List<InventoryTransaction> history =
                inventoryTransactionRepository.findByProductIdOrderByCreatedAtDescIdDesc(id);

        // Walk from the oldest to the newest row: each row must start where the one before ended
        int expectedBefore = 0;
        int sumOfChanges = 0;
        for (int i = history.size() - 1; i >= 0; i--) {
            InventoryTransaction transaction = history.get(i);
            assertEquals(expectedBefore, transaction.getQuantityBefore());
            assertEquals(transaction.getQuantityBefore() + transaction.getQuantityChange(),
                    transaction.getQuantityAfter());
            expectedBefore = transaction.getQuantityAfter();
            sumOfChanges += transaction.getQuantityChange();
        }

        assertEquals(160, expectedBefore);
        assertEquals(160, sumOfChanges);
        assertEquals(160, quantityOf("CMP-001"));
    }

    // ---------- low stock and summary ----------

    @Test
    void lowStockProductsAreListedAndUpdated() {
        List<LowStockProductResponse> low = stockService.getLowStockProducts();

        assertEquals(2, low.size());
        assertEquals("OFF-003", low.get(0).getSku());
        assertEquals(5, low.get(0).getShortfall());
        assertEquals("MOB-003", low.get(1).getSku());
        assertEquals(1, low.get(1).getShortfall());

        stockService.stockIn(movement(productId("OFF-003"), 20, "Restock"), adminId());

        List<LowStockProductResponse> after = stockService.getLowStockProducts();
        assertEquals(1, after.size());
        assertEquals("MOB-003", after.get(0).getSku());
    }

    @Test
    void summaryCountsAreCorrect() {
        StockSummaryResponse summary = stockService.getSummary();
        assertEquals(15, summary.getActiveProducts());
        assertEquals(2, summary.getLowStockProducts());
        assertEquals(0, summary.getOutOfStockProducts());
        assertEquals(1228, summary.getTotalUnits());

        stockService.stockOut(movement(productId("FUR-002"), 13, "Sold outside the system"), adminId());

        StockSummaryResponse after = stockService.getSummary();
        assertEquals(1, after.getOutOfStockProducts());
        assertEquals(1215, after.getTotalUnits());
    }

    // ---------- history search ----------

    @Test
    void historySearchFiltersByTypeKeywordAndDates() {
        assertEquals(34, stockService.searchHistory(null, null, null, null, 0, 50).getTotalElements());
        assertEquals(14, stockService.searchHistory(null, TransactionType.ORDER_SALE, null, null, 0, 50).getTotalElements());
        assertEquals(16, stockService.searchHistory(null, TransactionType.STOCK_IN, null, null, 0, 50).getTotalElements());
        assertEquals(2, stockService.searchHistory(null, TransactionType.ORDER_CANCEL, null, null, 0, 50).getTotalElements());

        assertEquals(4, stockService.searchHistory("mob-003", null, null, null, 0, 50).getTotalElements());
        assertEquals(2, stockService.searchHistory("cmp-001", TransactionType.STOCK_IN, null, null, 0, 50).getTotalElements());

        LocalDate december1 = LocalDate.of(2026, 12, 1);
        assertEquals(7, stockService.searchHistory(null, null, december1, december1, 0, 50).getTotalElements());
        assertEquals(15, stockService.searchHistory(null, null, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 1), 0, 50).getTotalElements());
        assertEquals(1, stockService.searchHistory(null, null, LocalDate.of(2026, 11, 15), LocalDate.of(2026, 11, 15), 0, 50).getTotalElements());

        List<StockTransactionResponse> firstPage = stockService.searchHistory(null, null, null, null, 0, 5).getContent();
        assertEquals(5, firstPage.size());
        assertEquals("ORD-20261201-002", firstPage.get(0).getOrderNumber());
    }

    // ---------- STAFF ----------

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCanSeeLowStockButNothingElse() {
        assertEquals(2, stockService.getLowStockProducts().size());

        StockMovementRequest request = movement(productId("ELC-001"), 1, "Staff try");
        assertThrows(AccessDeniedException.class, () -> stockService.stockIn(request, adminId()));
        assertThrows(AccessDeniedException.class, () -> stockService.stockOut(request, adminId()));
        assertThrows(AccessDeniedException.class,
                () -> stockService.adjust(adjustment(productId("ELC-001"), 10, "Staff try"), adminId()));
        assertThrows(AccessDeniedException.class, () -> stockService.getSummary());
        assertThrows(AccessDeniedException.class,
                () -> stockService.searchHistory(null, null, null, null, 0, 10));
        assertThrows(AccessDeniedException.class, () -> stockService.getProductOptions());
    }
}