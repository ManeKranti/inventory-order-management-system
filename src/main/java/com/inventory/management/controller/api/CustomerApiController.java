package com.inventory.management.controller.api;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventory.management.dto.CustomerOrderHistoryResponse;
import com.inventory.management.dto.CustomerRequest;
import com.inventory.management.dto.CustomerResponse;
import com.inventory.management.dto.PageResponse;
import com.inventory.management.service.CustomerService;

import jakarta.validation.Valid;

/**
 * REST API for customers. ADMIN and STAFF can read and register customers;
 * only ADMIN can update (see SecurityConfig).
 */
@RestController
@RequestMapping("/api/customers")
public class CustomerApiController {

    private final CustomerService customerService;

    public CustomerApiController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public PageResponse<CustomerResponse> list(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return PageResponse.from(customerService.search(keyword, ApiSupport.page(page), ApiSupport.size(size)));
    }

    @GetMapping("/{id}")
    public CustomerResponse get(@PathVariable("id") Long id) {
        return customerService.findById(id);
    }

    /** The orders of one customer (newest first) with the total spent. */
    @GetMapping("/{id}/orders")
    public CustomerOrderHistoryResponse orders(@PathVariable("id") Long id) {
        return customerService.getOrderHistory(id);
    }

    @PostMapping
    public ResponseEntity<CustomerResponse> create(@Valid @RequestBody CustomerRequest request) {
        CustomerResponse created = customerService.create(request);
        return ResponseEntity.created(ApiSupport.location(created.getId())).body(created);
    }

    @PutMapping("/{id}")
    public CustomerResponse update(@PathVariable("id") Long id, @Valid @RequestBody CustomerRequest request) {
        return customerService.update(id, request);
    }
}