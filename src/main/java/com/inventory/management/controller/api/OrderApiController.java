package com.inventory.management.controller.api;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventory.management.dto.OrderDetailResponse;
import com.inventory.management.dto.OrderRequest;
import com.inventory.management.dto.OrderStatusRequest;
import com.inventory.management.dto.OrderSummaryResponse;
import com.inventory.management.dto.PageResponse;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.security.CustomUserDetails;
import com.inventory.management.service.OrderService;

import jakarta.validation.Valid;

/**
 * REST API for orders. ADMIN and STAFF can use it.
 * Who may cancel which order is decided in OrderService.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderApiController {

    private final OrderService orderService;

    public OrderApiController(OrderService orderService) {
        this.orderService = orderService;
    }

    /** Searches orders, newest first. Every filter is optional. */
    @GetMapping
    public PageResponse<OrderSummaryResponse> list(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "status", required = false) OrderStatus status,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return PageResponse.from(orderService.search(keyword, status, from, to,
                ApiSupport.page(page), ApiSupport.size(size)));
    }

    @GetMapping("/{id}")
    public OrderDetailResponse get(@PathVariable("id") Long id) {
        return orderService.findById(id);
    }

    /** Creates an order and takes the goods out of stock. */
    @PostMapping
    public ResponseEntity<OrderDetailResponse> create(@Valid @RequestBody OrderRequest request,
                                                      @AuthenticationPrincipal CustomUserDetails currentUser) {
        OrderDetailResponse created = orderService.create(request, currentUser.getId());
        return ResponseEntity.created(ApiSupport.location(created.getId())).body(created);
    }

    /** Moves an order one step forward (CONFIRMED, SHIPPED or DELIVERED). */
    @PatchMapping("/{id}/status")
    public OrderDetailResponse updateStatus(@PathVariable("id") Long id,
                                            @Valid @RequestBody OrderStatusRequest request) {
        return orderService.updateStatus(id, request.getStatus());
    }

    /** Cancels an order and puts the goods back into stock. */
    @PostMapping("/{id}/cancel")
    public OrderDetailResponse cancel(@PathVariable("id") Long id,
                                      @AuthenticationPrincipal CustomUserDetails currentUser) {
        return orderService.cancel(id, currentUser.getId());
    }
}