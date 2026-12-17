package com.inventory.management.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inventory.management.entity.OrderItem;
import com.inventory.management.entity.OrderStatus;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    /** The lines of one order, with each product loaded together. */
    @EntityGraph(attributePaths = { "product" })
    List<OrderItem> findByCustomerOrderId(Long orderId);

    /** Used to stop deleting a product that appears in an order. */
    boolean existsByProductId(Long productId);

    /**
     * Product-wise sales between two moments, best revenue first, without orders of the given status.
     * Each row is an array: [0] product id, [1] SKU, [2] product name, [3] category name,
     * [4] quantity sold, [5] revenue (sum of the line totals), [6] number of orders.
     * fromDate is included, toDate is NOT included.
     */
    @Query("""
            SELECT p.id, p.sku, p.name, c.name, SUM(i.quantity), SUM(i.lineTotal), COUNT(DISTINCT o.id)
            FROM OrderItem i
            JOIN i.product p
            JOIN p.category c
            JOIN i.customerOrder o
            WHERE o.orderDate >= :fromDate AND o.orderDate < :toDate AND o.status <> :status
            GROUP BY p.id, p.sku, p.name, c.name
            ORDER BY SUM(i.lineTotal) DESC, p.name ASC
            """)
    List<Object[]> findProductSales(@Param("fromDate") LocalDateTime fromDate,
                                    @Param("toDate") LocalDateTime toDate,
                                    @Param("status") OrderStatus status);
}