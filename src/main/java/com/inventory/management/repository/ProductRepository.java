package com.inventory.management.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inventory.management.entity.Product;

import jakarta.persistence.LockModeType;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findBySku(String sku);

    boolean existsBySku(String sku);

    /** Used when editing: the same SKU may belong to the product being edited. */
    boolean existsBySkuAndIdNot(String sku, Long id);

    /** Used to stop deleting a category or supplier that still has products. */
    boolean existsByCategoryId(Long categoryId);

    boolean existsBySupplierId(Long supplierId);

    long countByActiveTrue();

    /** Number of active products with exactly this quantity (0 means out of stock). */
    long countByActiveTrueAndQuantity(int quantity);

    /** Number of active products in one category. */
    long countByCategoryIdAndActiveTrue(Long categoryId);

    /** Number of active products of one supplier. */
    long countBySupplierIdAndActiveTrue(Long supplierId);

    /** Every product (active or hidden) of one supplier. */
    List<Product> findBySupplierId(Long supplierId);

    /** Active products of one supplier, sorted by name. */
    List<Product> findBySupplierIdAndActiveTrueOrderByNameAsc(Long supplierId);

    /**
     * Search active products by name or SKU, and optionally by category.
     * Pass null for keyword or categoryId to ignore that filter.
     */
    @EntityGraph(attributePaths = { "category", "supplier" })
    @Query("""
            SELECT p FROM Product p
            WHERE p.active = true
              AND (:categoryId IS NULL OR p.category.id = :categoryId)
              AND (:keyword IS NULL
                   OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(p.sku) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<Product> search(@Param("keyword") String keyword,
                         @Param("categoryId") Long categoryId,
                         Pageable pageable);

    /** All active products of one category (category-wise product view). */
    @EntityGraph(attributePaths = { "category", "supplier" })
    List<Product> findByCategoryIdAndActiveTrueOrderByNameAsc(Long categoryId);

    /** All active products, sorted by name (used for drop-down lists). */
    List<Product> findByActiveTrueOrderByNameAsc();

    /** Active products whose quantity has reached the minimum stock level. */
    @EntityGraph(attributePaths = { "category", "supplier" })
    @Query("""
            SELECT p FROM Product p
            WHERE p.active = true AND p.quantity <= p.minStockLevel
            ORDER BY p.quantity ASC, p.name ASC
            """)
    List<Product> findLowStockProducts();

    @Query("SELECT COUNT(p) FROM Product p WHERE p.active = true AND p.quantity <= p.minStockLevel")
    long countLowStock();

    /** Total units of all active products. Returns null when there are no active products. */
    @Query("SELECT SUM(p.quantity) FROM Product p WHERE p.active = true")
    Long sumActiveQuantity();

    /**
     * Loads a product and locks its row until the transaction ends, so two people
     * cannot change the same stock at the same moment. Used in Phase 7 and Phase 8.
     * Must be called inside a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);
}