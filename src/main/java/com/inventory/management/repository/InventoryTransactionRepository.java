package com.inventory.management.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inventory.management.entity.InventoryTransaction;
import com.inventory.management.entity.TransactionType;

public interface InventoryTransactionRepository extends JpaRepository<InventoryTransaction, Long> {

    /** Full stock history, newest first, page by page. */
    @EntityGraph(attributePaths = { "product", "performedBy" })
    Page<InventoryTransaction> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    /** Stock history of one product, newest first. */
    @EntityGraph(attributePaths = { "product", "performedBy" })
    List<InventoryTransaction> findByProductIdOrderByCreatedAtDescIdDesc(Long productId);

    boolean existsByProductId(Long productId);

    /**
     * Searches the stock history. Pass null for any filter you do not need.
     * keyword matches the product name or SKU. fromDate is included, toDate is NOT included
     * (the caller passes the start of the day after the last wanted day).
     */
    @EntityGraph(attributePaths = { "product", "performedBy", "customerOrder" })
    @Query("""
            SELECT t FROM InventoryTransaction t
            WHERE (:type IS NULL OR t.transactionType = :type)
              AND (:keyword IS NULL
                   OR LOWER(t.product.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(t.product.sku) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:fromDate IS NULL OR t.createdAt >= :fromDate)
              AND (:toDate IS NULL OR t.createdAt < :toDate)
            """)
    Page<InventoryTransaction> search(@Param("keyword") String keyword,
                                      @Param("type") TransactionType type,
                                      @Param("fromDate") LocalDateTime fromDate,
                                      @Param("toDate") LocalDateTime toDate,
                                      Pageable pageable);

    /**
     * Counts the stock changes and adds up the quantity change per transaction type,
     * with the same filters as search (null means no filter).
     * Each row is an array: [0] the type, [1] the number of records, [2] the sum of the quantity changes.
     */
    @Query("""
            SELECT t.transactionType, COUNT(t), SUM(t.quantityChange)
            FROM InventoryTransaction t
            WHERE (:type IS NULL OR t.transactionType = :type)
              AND (:keyword IS NULL
                   OR LOWER(t.product.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(t.product.sku) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:fromDate IS NULL OR t.createdAt >= :fromDate)
              AND (:toDate IS NULL OR t.createdAt < :toDate)
            GROUP BY t.transactionType
            """)
    List<Object[]> summarizeByType(@Param("keyword") String keyword,
                                   @Param("type") TransactionType type,
                                   @Param("fromDate") LocalDateTime fromDate,
                                   @Param("toDate") LocalDateTime toDate);
}