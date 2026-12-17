package com.inventory.management.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inventory.management.entity.CustomerOrder;
import com.inventory.management.entity.OrderStatus;

import jakarta.persistence.LockModeType;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    Optional<CustomerOrder> findByOrderNumber(String orderNumber);

    /** One order with its customer, creator, lines and the product of each line (for the details page). */
    @EntityGraph(attributePaths = { "customer", "createdBy", "items", "items.product" })
    Optional<CustomerOrder> findDetailById(Long id);

    /**
     * Loads an order and locks its row until the transaction ends, so two people cannot
     * change or cancel the same order at the same moment. Must be called inside a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM CustomerOrder o WHERE o.id = :id")
    Optional<CustomerOrder> findByIdForUpdate(@Param("id") Long id);

    /** All orders, page by page, with customer and creator loaded together. */
    @Override
    @EntityGraph(attributePaths = { "customer", "createdBy" })
    Page<CustomerOrder> findAll(Pageable pageable);

    /**
     * Searches orders. Pass null for any filter you do not need.
     * keyword matches the order number, the customer name or the customer phone.
     * fromDate is included, toDate is NOT included (the caller passes the start of the day
     * after the last wanted day).
     */
    @EntityGraph(attributePaths = { "customer", "createdBy" })
    @Query("""
            SELECT o FROM CustomerOrder o
            WHERE (:status IS NULL OR o.status = :status)
              AND (:keyword IS NULL
                   OR LOWER(o.orderNumber) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(o.customer.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR o.customer.phone LIKE CONCAT('%', :keyword, '%'))
              AND (:fromDate IS NULL OR o.orderDate >= :fromDate)
              AND (:toDate IS NULL OR o.orderDate < :toDate)
            """)
    Page<CustomerOrder> search(@Param("keyword") String keyword,
                               @Param("status") OrderStatus status,
                               @Param("fromDate") LocalDateTime fromDate,
                               @Param("toDate") LocalDateTime toDate,
                               Pageable pageable);

    /** The 5 newest orders (dashboard "Recent orders"). */
    @EntityGraph(attributePaths = { "customer", "createdBy" })
    List<CustomerOrder> findTop5ByOrderByOrderDateDesc();

    /** Order history of one customer, newest first. */
    @EntityGraph(attributePaths = { "createdBy" })
    List<CustomerOrder> findByCustomerIdOrderByOrderDateDesc(Long customerId);

    boolean existsByCustomerId(Long customerId);

    long countByStatus(OrderStatus status);

    /**
     * Sum of order totals for every status except the given one.
     * Passing CANCELLED gives total sales. Returns null when there are no matching orders.
     */
    @Query("SELECT SUM(o.totalAmount) FROM CustomerOrder o WHERE o.status <> :status")
    BigDecimal sumTotalAmountByStatusNot(@Param("status") OrderStatus status);

    /**
     * The date and the total of every order between two moments, except orders with the given status.
     * Each row is an array: [0] the order date (LocalDateTime), [1] the total amount (BigDecimal).
     * The dashboard adds the totals up per day for the sales chart.
     * fromDate is included, toDate is NOT included.
     */
    @Query("""
            SELECT o.orderDate, o.totalAmount FROM CustomerOrder o
            WHERE o.orderDate >= :fromDate AND o.orderDate < :toDate AND o.status <> :status
            """)
    List<Object[]> findOrderDatesAndTotals(@Param("fromDate") LocalDateTime fromDate,
                                           @Param("toDate") LocalDateTime toDate,
                                           @Param("status") OrderStatus status);

    /**
     * The numbers of every order between two moments, except orders with the given status.
     * Each row is an array: [0] the order date (LocalDateTime), [1] subtotal, [2] discount amount,
     * [3] total amount (all BigDecimal). The sales reports add them up per day or per month.
     * fromDate is included, toDate is NOT included.
     */
    @Query("""
            SELECT o.orderDate, o.subtotal, o.discountAmount, o.totalAmount FROM CustomerOrder o
            WHERE o.orderDate >= :fromDate AND o.orderDate < :toDate AND o.status <> :status
            """)
    List<Object[]> findSalesRows(@Param("fromDate") LocalDateTime fromDate,
                                 @Param("toDate") LocalDateTime toDate,
                                 @Param("status") OrderStatus status);

    /**
     * Counts and adds up orders per status. Pass null for any filter you do not need.
     * Each row is an array: [0] the status, [1] the number of orders, [2] the sum of the subtotals,
     * [3] the sum of the discounts, [4] the sum of the totals.
     * fromDate is included, toDate is NOT included.
     */
    @Query("""
            SELECT o.status, COUNT(o), SUM(o.subtotal), SUM(o.discountAmount), SUM(o.totalAmount)
            FROM CustomerOrder o
            WHERE (:status IS NULL OR o.status = :status)
              AND (:fromDate IS NULL OR o.orderDate >= :fromDate)
              AND (:toDate IS NULL OR o.orderDate < :toDate)
            GROUP BY o.status
            """)
    List<Object[]> summarizeByStatus(@Param("status") OrderStatus status,
                                     @Param("fromDate") LocalDateTime fromDate,
                                     @Param("toDate") LocalDateTime toDate);

    /**
     * Highest order number that starts with a prefix such as "ORD-20261201-".
     * Used to create the next order number. Returns null if none exists.
     */
    @Query("SELECT MAX(o.orderNumber) FROM CustomerOrder o WHERE o.orderNumber LIKE CONCAT(:prefix, '%')")
    String findMaxOrderNumberWithPrefix(@Param("prefix") String prefix);
}