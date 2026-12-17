package com.inventory.management.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.LowStockProductResponse;
import com.inventory.management.dto.OptionResponse;
import com.inventory.management.dto.StockAdjustmentRequest;
import com.inventory.management.dto.StockMovementRequest;
import com.inventory.management.dto.StockSummaryResponse;
import com.inventory.management.dto.StockTransactionResponse;
import com.inventory.management.entity.CustomerOrder;
import com.inventory.management.entity.InventoryTransaction;
import com.inventory.management.entity.Product;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.entity.User;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.InsufficientStockException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.InventoryTransactionRepository;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.repository.UserRepository;

/**
 * Business logic for stock. Every stock change goes through applyChange, which keeps the
 * product quantity and the stock history in step and never allows negative stock.
 * ADMIN and STAFF can see low-stock products. Everything else needs the ADMIN role,
 * except the two helper methods lockProduct/lockAnyProduct and applyChange, which
 * OrderService uses (they are for services only, never for controllers).
 */
@Service
@PreAuthorize("hasAnyRole('ADMIN','STAFF')")
public class StockService {

    /** The largest quantity one product may hold. This only protects against typing mistakes. */
    static final int MAX_STOCK = 10_000_000;

    private final ProductRepository productRepository;
    private final InventoryTransactionRepository inventoryTransactionRepository;
    private final UserRepository userRepository;

    public StockService(ProductRepository productRepository,
                        InventoryTransactionRepository inventoryTransactionRepository,
                        UserRepository userRepository) {
        this.productRepository = productRepository;
        this.inventoryTransactionRepository = inventoryTransactionRepository;
        this.userRepository = userRepository;
    }

    // ---------- stock operations (ADMIN) ----------

    /** Stock in: new goods arrive. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public StockTransactionResponse stockIn(StockMovementRequest request, Long performedByUserId) {
        User performedBy = getUser(performedByUserId);
        Product product = lockProduct(request.getProductId());
        InventoryTransaction transaction = applyChange(product, TransactionType.STOCK_IN,
                request.getQuantity(), request.getReason(), performedBy, null);
        return toResponse(transaction);
    }

    /** Stock out: goods leave without a sale (damage, loss, internal use). A reason is required. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public StockTransactionResponse stockOut(StockMovementRequest request, Long performedByUserId) {
        requireReason(request.getReason(), "Please enter a reason for removing stock");
        User performedBy = getUser(performedByUserId);
        Product product = lockProduct(request.getProductId());
        InventoryTransaction transaction = applyChange(product, TransactionType.STOCK_OUT,
                -request.getQuantity(), request.getReason(), performedBy, null);
        return toResponse(transaction);
    }

    /** Adjustment: set the quantity to a counted value. A reason is required. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public StockTransactionResponse adjust(StockAdjustmentRequest request, Long performedByUserId) {
        requireReason(request.getReason(), "Please enter a reason for the adjustment");
        User performedBy = getUser(performedByUserId);
        Product product = lockProduct(request.getProductId());

        int change = request.getNewQuantity() - product.getQuantity();
        if (change == 0) {
            throw new BusinessRuleException("newQuantity",
                    "The new quantity is the same as the current quantity (" + product.getQuantity() + ")");
        }
        InventoryTransaction transaction = applyChange(product, TransactionType.ADJUSTMENT,
                change, request.getReason(), performedBy, null);
        return toResponse(transaction);
    }

    // ---------- reading ----------

    /** Active products at or below their minimum stock level, lowest stock first. */
    @Transactional(readOnly = true)
    public List<LowStockProductResponse> getLowStockProducts() {
        return productRepository.findLowStockProducts().stream()
                .map(product -> new LowStockProductResponse(
                        product.getId(),
                        product.getSku(),
                        product.getName(),
                        product.getCategory().getName(),
                        product.getSupplier() != null ? product.getSupplier().getName() : null,
                        product.getQuantity(),
                        product.getMinStockLevel(),
                        Math.max(0, product.getMinStockLevel() - product.getQuantity())))
                .toList();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public StockSummaryResponse getSummary() {
        Long totalUnits = productRepository.sumActiveQuantity();
        return new StockSummaryResponse(
                productRepository.countByActiveTrue(),
                productRepository.countLowStock(),
                productRepository.countByActiveTrueAndQuantity(0),
                totalUnits == null ? 0L : totalUnits);
    }

    /**
     * Searches the stock history, newest first, one page at a time.
     * Any filter can be null. The last day (toDate) is included.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<StockTransactionResponse> searchHistory(String keyword, TransactionType type,
                                                        LocalDate fromDate, LocalDate toDate,
                                                        int page, int size) {
        String cleanKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        LocalDateTime from = (fromDate == null) ? null : fromDate.atStartOfDay();
        LocalDateTime to = (toDate == null) ? null : toDate.plusDays(1).atStartOfDay();
        Pageable pageable = PageRequest.of(Math.max(page, 0), size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return inventoryTransactionRepository.search(cleanKeyword, type, from, to, pageable)
                .map(this::toResponse);
    }

    /** Active products for the drop-down list in the stock forms. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<OptionResponse> getProductOptions() {
        return productRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(product -> new OptionResponse(product.getId(), product.getSku() + " - "
                        + product.getName() + " (in stock: " + product.getQuantity() + ")"))
                .toList();
    }

    // ---------- shared core (also used by OrderService) ----------

    /**
     * Loads an ACTIVE product and locks its row until the transaction ends.
     * Used when stock is taken (stock operations and new orders).
     * Must be called inside a transaction, and before the product is loaded in any other way,
     * so that the quantity read here is the current one.
     */
    public Product lockProduct(Long productId) {
        return productRepository.findByIdForUpdate(productId)
                .filter(Product::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id " + productId));
    }

    /**
     * Loads a product (even a hidden one) and locks its row until the transaction ends.
     * Used when stock is put back after an order is cancelled: the goods must return to the
     * product even if the product was deleted (hidden) after the order was placed.
     * Must be called inside a transaction.
     */
    public Product lockAnyProduct(Long productId) {
        return productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id " + productId));
    }

    /**
     * Changes the quantity of a locked product and writes the stock history row.
     * quantityChange is positive to add stock and negative to remove stock.
     * Throws InsufficientStockException if the stock would become negative.
     * Must be called inside a transaction.
     */
    public InventoryTransaction applyChange(Product lockedProduct, TransactionType type, int quantityChange,
                                            String reason, User performedBy, CustomerOrder order) {
        int before = lockedProduct.getQuantity();
        long after = (long) before + quantityChange;

        if (after < 0) {
            throw new InsufficientStockException(lockedProduct.getName(), before, -quantityChange);
        }
        if (after > MAX_STOCK) {
            throw new BusinessRuleException("quantity", "Stock cannot be more than " + MAX_STOCK
                    + " units. Current stock: " + before);
        }

        lockedProduct.setQuantity((int) after);
        productRepository.save(lockedProduct);

        InventoryTransaction transaction = new InventoryTransaction();
        transaction.setProduct(lockedProduct);
        transaction.setCustomerOrder(order);
        transaction.setPerformedBy(performedBy);
        transaction.setTransactionType(type);
        transaction.setQuantityChange(quantityChange);
        transaction.setQuantityBefore(before);
        transaction.setQuantityAfter((int) after);
        transaction.setReason(reason);
        return inventoryTransactionRepository.save(transaction);
    }

    // ---------- private helpers ----------

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + userId));
    }

    private void requireReason(String reason, String message) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("reason", message);
        }
    }

    private StockTransactionResponse toResponse(InventoryTransaction transaction) {
        Product product = transaction.getProduct();
        String orderNumber = transaction.getCustomerOrder() != null
                ? transaction.getCustomerOrder().getOrderNumber() : null;
        return new StockTransactionResponse(
                transaction.getId(),
                product.getId(),
                product.getSku(),
                product.getName(),
                product.isActive(),
                transaction.getTransactionType(),
                transaction.getQuantityChange(),
                transaction.getQuantityBefore(),
                transaction.getQuantityAfter(),
                transaction.getReason(),
                transaction.getPerformedBy().getFullName(),
                orderNumber,
                transaction.getCreatedAt());
    }
}