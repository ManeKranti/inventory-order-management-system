package com.inventory.management.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.InventoryTransactionResponse;
import com.inventory.management.dto.OptionResponse;
import com.inventory.management.dto.ProductRequest;
import com.inventory.management.dto.ProductResponse;
import com.inventory.management.entity.Category;
import com.inventory.management.entity.InventoryTransaction;
import com.inventory.management.entity.Product;
import com.inventory.management.entity.Supplier;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.entity.User;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.CategoryRepository;
import com.inventory.management.repository.InventoryTransactionRepository;
import com.inventory.management.repository.OrderItemRepository;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.repository.SupplierRepository;
import com.inventory.management.repository.UserRepository;

/**
 * Business logic for products. Reading and searching is open to every logged-in user.
 * Creating, editing and deleting needs the ADMIN role.
 */
@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final UserRepository userRepository;
    private final OrderItemRepository orderItemRepository;
    private final InventoryTransactionRepository inventoryTransactionRepository;

    public ProductService(ProductRepository productRepository,
                          CategoryRepository categoryRepository,
                          SupplierRepository supplierRepository,
                          UserRepository userRepository,
                          OrderItemRepository orderItemRepository,
                          InventoryTransactionRepository inventoryTransactionRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
        this.userRepository = userRepository;
        this.orderItemRepository = orderItemRepository;
        this.inventoryTransactionRepository = inventoryTransactionRepository;
    }

    // ---------- reading ----------

    /** Searches active products by name or SKU and by category, one page at a time. */
    @Transactional(readOnly = true)
    public Page<ProductResponse> search(String keyword, Long categoryId, int page, int size) {
        String cleanKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Pageable pageable = PageRequest.of(Math.max(page, 0), size, Sort.by("name").ascending());
        return productRepository.search(cleanKeyword, categoryId, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return toResponse(getActiveProduct(id));
    }

    /** Fills the edit form with the current values. */
    @Transactional(readOnly = true)
    public ProductRequest getRequestForEdit(Long id) {
        Product product = getActiveProduct(id);
        ProductRequest request = new ProductRequest();
        request.setSku(product.getSku());
        request.setName(product.getName());
        request.setDescription(product.getDescription());
        request.setCategoryId(product.getCategory().getId());
        request.setSupplierId(product.getSupplier() != null ? product.getSupplier().getId() : null);
        request.setPurchasePrice(product.getPurchasePrice());
        request.setSellingPrice(product.getSellingPrice());
        request.setQuantity(product.getQuantity());
        request.setMinStockLevel(product.getMinStockLevel());
        return request;
    }

    /** The newest stock changes of one product (newest first). */
    @Transactional(readOnly = true)
    public List<InventoryTransactionResponse> getRecentHistory(Long productId, int limit) {
        getActiveProduct(productId);
        return inventoryTransactionRepository.findByProductIdOrderByCreatedAtDescIdDesc(productId).stream()
                .limit(limit)
                .map(this::toHistoryResponse)
                .toList();
    }

    /** Suppliers for the drop-down list in the product form. */
    @Transactional(readOnly = true)
    public List<OptionResponse> getSupplierOptions() {
        return supplierRepository.findAllByOrderByNameAsc().stream()
                .map(supplier -> new OptionResponse(supplier.getId(), supplier.getName()))
                .toList();
    }

    // ---------- changing ----------

    /**
     * Creates a product. The quantity becomes the opening stock, and a STOCK_IN row is
     * written to the stock history so the numbers always add up.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ProductResponse create(ProductRequest request, Long performedByUserId) {
        String sku = normalizeSku(request.getSku());
        if (productRepository.existsBySku(sku)) {
            throw new DuplicateResourceException("SKU \"" + sku + "\" already exists");
        }

        Product product = new Product();
        applyRequest(product, sku, request);
        int initialQuantity = request.getQuantity() == null ? 0 : request.getQuantity();
        product.setQuantity(initialQuantity);
        Product saved = saveProduct(product, sku);

        if (initialQuantity > 0) {
            User performedBy = userRepository.findById(performedByUserId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + performedByUserId));
            InventoryTransaction transaction = new InventoryTransaction();
            transaction.setProduct(saved);
            transaction.setPerformedBy(performedBy);
            transaction.setTransactionType(TransactionType.STOCK_IN);
            transaction.setQuantityChange(initialQuantity);
            transaction.setQuantityBefore(0);
            transaction.setQuantityAfter(initialQuantity);
            transaction.setReason("Opening stock");
            inventoryTransactionRepository.save(transaction);
        }
        return toResponse(saved);
    }

    /** Updates a product. The quantity is NOT changed here (use stock operations for that). */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = getActiveProduct(id);
        String sku = normalizeSku(request.getSku());
        if (productRepository.existsBySkuAndIdNot(sku, id)) {
            throw new DuplicateResourceException("SKU \"" + sku + "\" already exists");
        }
        applyRequest(product, sku, request);
        return toResponse(saveProduct(product, sku));
    }

    /**
     * Deletes a product safely.
     * If the product was never used in an order and has no stock history, it is erased
     * and true is returned. Otherwise it is only hidden (active = false) so that old
     * orders and history keep working, and false is returned.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public boolean delete(Long id) {
        Product product = getActiveProduct(id);
        boolean inUse = orderItemRepository.existsByProductId(id)
                || inventoryTransactionRepository.existsByProductId(id);
        if (inUse) {
            product.setActive(false);
            productRepository.save(product);
            return false;
        }
        productRepository.delete(product);
        return true;
    }

    // ---------- private helpers ----------

    /** A hidden (deleted) product behaves like a product that does not exist. */
    private Product getActiveProduct(Long id) {
        return productRepository.findById(id)
                .filter(Product::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id " + id));
    }

    private String normalizeSku(String sku) {
        return sku.trim().toUpperCase(Locale.ROOT);
    }

    /** Copies the form values to the entity (everything except quantity). */
    private void applyRequest(Product product, String sku, ProductRequest request) {
        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Category not found with id " + request.getCategoryId()));

        Supplier supplier = null;
        if (request.getSupplierId() != null) {
            supplier = supplierRepository.findById(request.getSupplierId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Supplier not found with id " + request.getSupplierId()));
        }

        product.setSku(sku);
        product.setName(request.getName().trim());
        product.setDescription(cleanText(request.getDescription()));
        product.setCategory(category);
        product.setSupplier(supplier);
        product.setPurchasePrice(money(request.getPurchasePrice()));
        product.setSellingPrice(money(request.getSellingPrice()));
        product.setMinStockLevel(request.getMinStockLevel());
    }

    /** The database also has a unique rule on SKU; this turns its error into our own message. */
    private Product saveProduct(Product product, String sku) {
        try {
            return productRepository.saveAndFlush(product);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("SKU \"" + sku + "\" already exists");
        }
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private String cleanText(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }

    private ProductResponse toResponse(Product product) {
        ProductResponse response = new ProductResponse();
        response.setId(product.getId());
        response.setSku(product.getSku());
        response.setName(product.getName());
        response.setDescription(product.getDescription());
        response.setCategoryId(product.getCategory().getId());
        response.setCategoryName(product.getCategory().getName());
        if (product.getSupplier() != null) {
            response.setSupplierId(product.getSupplier().getId());
            response.setSupplierName(product.getSupplier().getName());
        }
        response.setPurchasePrice(product.getPurchasePrice());
        response.setSellingPrice(product.getSellingPrice());
        response.setQuantity(product.getQuantity());
        response.setMinStockLevel(product.getMinStockLevel());
        response.setLowStock(product.isLowStock());
        response.setActive(product.isActive());
        response.setCreatedAt(product.getCreatedAt());
        response.setUpdatedAt(product.getUpdatedAt());
        return response;
    }

    private InventoryTransactionResponse toHistoryResponse(InventoryTransaction transaction) {
        String orderNumber = transaction.getCustomerOrder() != null
                ? transaction.getCustomerOrder().getOrderNumber() : null;
        return new InventoryTransactionResponse(
                transaction.getId(),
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