package com.inventory.management.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.OptionResponse;
import com.inventory.management.dto.OrderDetailResponse;
import com.inventory.management.dto.OrderItemRequest;
import com.inventory.management.dto.OrderItemResponse;
import com.inventory.management.dto.OrderProductOption;
import com.inventory.management.dto.OrderRequest;
import com.inventory.management.dto.OrderSummaryResponse;
import com.inventory.management.entity.Customer;
import com.inventory.management.entity.CustomerOrder;
import com.inventory.management.entity.OrderItem;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.entity.Product;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.entity.User;
import com.inventory.management.exception.BusinessRuleException;
import com.inventory.management.exception.InsufficientStockException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.CustomerOrderRepository;
import com.inventory.management.repository.CustomerRepository;
import com.inventory.management.repository.ProductRepository;
import com.inventory.management.repository.UserRepository;

/**
 * Business logic for orders. ADMIN and STAFF can use it.
 * Creating and cancelling an order change the stock through StockService, inside one
 * database transaction, so the order and the stock can never get out of step.
 */
@Service
@PreAuthorize("hasAnyRole('ADMIN','STAFF')")
public class OrderService {

    private final CustomerOrderRepository customerOrderRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final StockService stockService;

    public OrderService(CustomerOrderRepository customerOrderRepository,
                        CustomerRepository customerRepository,
                        ProductRepository productRepository,
                        UserRepository userRepository,
                        StockService stockService) {
        this.customerOrderRepository = customerOrderRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.stockService = stockService;
    }

    // ---------- reading ----------

    /** Searches orders, newest first, one page at a time. Any filter can be null. */
    @Transactional(readOnly = true)
    public Page<OrderSummaryResponse> search(String keyword, OrderStatus status,
                                             LocalDate fromDate, LocalDate toDate, int page, int size) {
        String cleanKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        LocalDateTime from = (fromDate == null) ? null : fromDate.atStartOfDay();
        LocalDateTime to = (toDate == null) ? null : toDate.plusDays(1).atStartOfDay();
        Pageable pageable = PageRequest.of(Math.max(page, 0), size,
                Sort.by(Sort.Order.desc("orderDate"), Sort.Order.desc("id")));
        return customerOrderRepository.search(cleanKeyword, status, from, to, pageable)
                .map(order -> new OrderSummaryResponse(
                        order.getId(),
                        order.getOrderNumber(),
                        order.getOrderDate(),
                        order.getCustomer().getId(),
                        order.getCustomer().getName(),
                        order.getStatus(),
                        order.getTotalAmount(),
                        order.getCreatedBy().getFullName()));
    }

    @Transactional(readOnly = true)
    public OrderDetailResponse findById(Long id) {
        CustomerOrder order = customerOrderRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id " + id));
        return toDetail(order);
    }

    /** Active products that are in stock, for the product drop-downs of the order form. */
    @Transactional(readOnly = true)
    public List<OrderProductOption> getProductOptions() {
        return productRepository.findByActiveTrueOrderByNameAsc().stream()
                .filter(product -> product.getQuantity() > 0)
                .map(product -> new OrderProductOption(
                        product.getId(),
                        product.getSku() + " - " + product.getName() + " (in stock: "
                                + product.getQuantity() + ", Rs " + product.getSellingPrice() + ")",
                        product.getSellingPrice(),
                        product.getQuantity()))
                .toList();
    }

    /** Customers for the customer drop-down of the order form. */
    @Transactional(readOnly = true)
    public List<OptionResponse> getCustomerOptions() {
        return customerRepository.findAllByOrderByNameAsc().stream()
                .map(customer -> new OptionResponse(customer.getId(),
                        customer.getName() + " (" + customer.getPhone() + ")"))
                .toList();
    }

    // ---------- creating ----------

    /**
     * Creates an order and takes the goods out of stock, all in one transaction.
     * Nothing is saved if any product is missing, hidden or short of stock.
     */
    @Transactional
    public OrderDetailResponse create(OrderRequest request, Long createdByUserId) {
        Customer customer = customerRepository.findById(request.getCustomerId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Customer not found with id " + request.getCustomerId()));
        User createdBy = userRepository.findById(createdByUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + createdByUserId));

        // 1. Merge lines of the same product. The TreeMap sorts by product id, so products are
        //    always locked in the same order, which prevents deadlocks between two orders.
        Map<Long, Integer> requestedQuantities = new TreeMap<>();
        for (OrderItemRequest item : request.getItems()) {
            requestedQuantities.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }

        // 2. Lock every product and check the stock BEFORE changing anything
        Map<Long, Product> lockedProducts = new LinkedHashMap<>();
        for (Map.Entry<Long, Integer> entry : requestedQuantities.entrySet()) {
            Product product = stockService.lockProduct(entry.getKey());
            if (product.getQuantity() < entry.getValue()) {
                throw new InsufficientStockException(product.getName(), product.getQuantity(), entry.getValue());
            }
            lockedProducts.put(entry.getKey(), product);
        }

        // 3. Build the order and its lines (the price is copied from the product now)
        LocalDateTime now = LocalDateTime.now();
        CustomerOrder order = new CustomerOrder();
        order.setCustomer(customer);
        order.setCreatedBy(createdBy);
        order.setOrderDate(now);
        order.setStatus(OrderStatus.PENDING);
        order.setNotes(request.getNotes());

        BigDecimal subtotal = BigDecimal.ZERO;
        for (Map.Entry<Long, Product> entry : lockedProducts.entrySet()) {
            Product product = entry.getValue();
            int quantity = requestedQuantities.get(entry.getKey());
            BigDecimal lineTotal = product.getSellingPrice()
                    .multiply(BigDecimal.valueOf(quantity))
                    .setScale(2, RoundingMode.HALF_UP);

            OrderItem item = new OrderItem();
            item.setProduct(product);
            item.setQuantity(quantity);
            item.setUnitPrice(product.getSellingPrice());
            item.setLineTotal(lineTotal);
            order.addItem(item);

            subtotal = subtotal.add(lineTotal);
        }

        // 4. Discount and total
        BigDecimal discount = request.getDiscountAmount() == null
                ? BigDecimal.ZERO : request.getDiscountAmount().setScale(2, RoundingMode.HALF_UP);
        if (discount.signum() < 0 || discount.compareTo(subtotal) > 0) {
            throw new BusinessRuleException("discountAmount",
                    "The discount must be between 0 and the order subtotal (" + subtotal + ")");
        }
        order.setSubtotal(subtotal);
        order.setDiscountAmount(discount);
        order.setTotalAmount(subtotal.subtract(discount));
        order.setOrderNumber(nextOrderNumber(now.toLocalDate()));

        // 5. Save the order, then take the goods out of stock (one history row per product)
        CustomerOrder saved;
        try {
            saved = customerOrderRepository.saveAndFlush(order);
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException("The order number was already taken. Please try again.");
        }
        for (Map.Entry<Long, Product> entry : lockedProducts.entrySet()) {
            stockService.applyChange(entry.getValue(), TransactionType.ORDER_SALE,
                    -requestedQuantities.get(entry.getKey()),
                    "Sale for " + saved.getOrderNumber(), createdBy, saved);
        }
        return toDetail(saved);
    }

    // ---------- changing ----------

    /**
     * Moves an order one step forward: PENDING to CONFIRMED to SHIPPED to DELIVERED.
     * Cancelling has its own method, because it also puts the stock back.
     */
    @Transactional
    public OrderDetailResponse updateStatus(Long orderId, OrderStatus newStatus) {
        if (newStatus == OrderStatus.CANCELLED) {
            throw new BusinessRuleException("Use the Cancel action to cancel an order");
        }
        CustomerOrder order = getOrderForUpdate(orderId);
        if (nextStatus(order.getStatus()) != newStatus) {
            throw new BusinessRuleException("An order that is " + order.getStatus()
                    + " cannot be changed to " + newStatus);
        }
        order.setStatus(newStatus);
        return toDetail(customerOrderRepository.save(order));
    }

    /**
     * Cancels an order and puts every product back into stock, all in one transaction.
     * STAFF can cancel PENDING orders. ADMIN can cancel PENDING and CONFIRMED orders.
     */
    @Transactional
    public OrderDetailResponse cancel(Long orderId, Long cancelledByUserId) {
        CustomerOrder order = getOrderForUpdate(orderId);

        if (!canCancel(order.getStatus(), isAdmin())) {
            if (order.getStatus() == OrderStatus.CONFIRMED) {
                throw new BusinessRuleException("Only an administrator can cancel a confirmed order");
            }
            throw new BusinessRuleException("An order that is " + order.getStatus() + " cannot be cancelled");
        }
        User cancelledBy = userRepository.findById(cancelledByUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + cancelledByUserId));

        // Sorted by product id, so products are always locked in the same order
        Map<Long, OrderItem> itemsByProduct = new TreeMap<>();
        for (OrderItem item : order.getItems()) {
            itemsByProduct.put(item.getProduct().getId(), item);
        }
        for (Map.Entry<Long, OrderItem> entry : itemsByProduct.entrySet()) {
            Product product = stockService.lockAnyProduct(entry.getKey());
            stockService.applyChange(product, TransactionType.ORDER_CANCEL, entry.getValue().getQuantity(),
                    "Stock restored: " + order.getOrderNumber() + " cancelled", cancelledBy, order);
        }

        order.setStatus(OrderStatus.CANCELLED);
        return toDetail(customerOrderRepository.save(order));
    }

    // ---------- private helpers ----------

    /** Loads an order and locks its row, so two people cannot change the same order at once. */
    private CustomerOrder getOrderForUpdate(Long id) {
        return customerOrderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id " + id));
    }

    /** Creates numbers like ORD-20261208-001 that count up during each day. */
    private String nextOrderNumber(LocalDate date) {
        String prefix = "ORD-" + date.format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        String highest = customerOrderRepository.findMaxOrderNumberWithPrefix(prefix);
        int next = (highest == null) ? 1 : Integer.parseInt(highest.substring(prefix.length())) + 1;
        return prefix + String.format("%03d", next);
    }

    /** The one status an order may move to next, or null when it is final. */
    private OrderStatus nextStatus(OrderStatus status) {
        return switch (status) {
            case PENDING -> OrderStatus.CONFIRMED;
            case CONFIRMED -> OrderStatus.SHIPPED;
            case SHIPPED -> OrderStatus.DELIVERED;
            case DELIVERED, CANCELLED -> null;
        };
    }

    private boolean canCancel(OrderStatus status, boolean admin) {
        return status == OrderStatus.PENDING || (status == OrderStatus.CONFIRMED && admin);
    }

    /** True when the logged-in user has the ADMIN role. */
    private boolean isAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    private OrderDetailResponse toDetail(CustomerOrder order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(item -> new OrderItemResponse(
                        item.getId(),
                        item.getProduct().getId(),
                        item.getProduct().getSku(),
                        item.getProduct().getName(),
                        item.getProduct().isActive(),
                        item.getQuantity(),
                        item.getUnitPrice(),
                        item.getLineTotal()))
                .toList();

        OrderStatus next = nextStatus(order.getStatus());

        OrderDetailResponse response = new OrderDetailResponse();
        response.setId(order.getId());
        response.setOrderNumber(order.getOrderNumber());
        response.setOrderDate(order.getOrderDate());
        response.setStatus(order.getStatus());
        response.setCustomerId(order.getCustomer().getId());
        response.setCustomerName(order.getCustomer().getName());
        response.setCustomerPhone(order.getCustomer().getPhone());
        response.setCreatedByName(order.getCreatedBy().getFullName());
        response.setSubtotal(order.getSubtotal());
        response.setDiscountAmount(order.getDiscountAmount());
        response.setTotalAmount(order.getTotalAmount());
        response.setNotes(order.getNotes());
        response.setItems(items);
        response.setNextStatuses(next == null ? List.of() : List.of(next));
        response.setCanCancel(canCancel(order.getStatus(), isAdmin()));
        response.setUpdatedAt(order.getUpdatedAt());
        return response;
    }
}