package com.inventory.management.controller.api;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventory.management.dto.PageResponse;
import com.inventory.management.dto.SupplierProductResponse;
import com.inventory.management.dto.SupplierRequest;
import com.inventory.management.dto.SupplierResponse;
import com.inventory.management.service.SupplierService;

import jakarta.validation.Valid;

/**
 * REST API for suppliers (ADMIN only, see SecurityConfig).
 */
@RestController
@RequestMapping("/api/suppliers")
public class SupplierApiController {

    private final SupplierService supplierService;

    public SupplierApiController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @GetMapping
    public PageResponse<SupplierResponse> list(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return PageResponse.from(supplierService.search(keyword, ApiSupport.page(page), ApiSupport.size(size)));
    }

    @GetMapping("/{id}")
    public SupplierResponse get(@PathVariable("id") Long id) {
        return supplierService.findById(id);
    }

    /** The active products this supplier provides. */
    @GetMapping("/{id}/products")
    public List<SupplierProductResponse> products(@PathVariable("id") Long id) {
        return supplierService.getProducts(id);
    }

    @PostMapping
    public ResponseEntity<SupplierResponse> create(@Valid @RequestBody SupplierRequest request) {
        SupplierResponse created = supplierService.create(request);
        return ResponseEntity.created(ApiSupport.location(created.getId())).body(created);
    }

    @PutMapping("/{id}")
    public SupplierResponse update(@PathVariable("id") Long id, @Valid @RequestBody SupplierRequest request) {
        return supplierService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        supplierService.delete(id);
        return ResponseEntity.noContent().build();
    }
}