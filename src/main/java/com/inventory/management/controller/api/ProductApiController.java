package com.inventory.management.controller.api;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventory.management.dto.DeleteResultResponse;
import com.inventory.management.dto.InventoryTransactionResponse;
import com.inventory.management.dto.PageResponse;
import com.inventory.management.dto.ProductRequest;
import com.inventory.management.dto.ProductResponse;
import com.inventory.management.security.CustomUserDetails;
import com.inventory.management.service.ProductService;

import jakarta.validation.Valid;

/**
 * REST API for products. ADMIN and STAFF can read; only ADMIN can create, change and delete
 * (see SecurityConfig).
 */
@RestController
@RequestMapping("/api/products")
public class ProductApiController {

    private final ProductService productService;

    public ProductApiController(ProductService productService) {
        this.productService = productService;
    }

    /** Searches active products by name or SKU and by category, one page at a time. */
    @GetMapping
    public PageResponse<ProductResponse> list(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "categoryId", required = false) Long categoryId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return PageResponse.from(
                productService.search(keyword, categoryId, ApiSupport.page(page), ApiSupport.size(size)));
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable("id") Long id) {
        return productService.findById(id);
    }

    /** The newest stock changes of one product. */
    @GetMapping("/{id}/history")
    public List<InventoryTransactionResponse> history(
            @PathVariable("id") Long id,
            @RequestParam(name = "limit", defaultValue = "10") int limit) {
        return productService.getRecentHistory(id, ApiSupport.size(limit));
    }

    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request,
                                                  @AuthenticationPrincipal CustomUserDetails currentUser) {
        ProductResponse created = productService.create(request, currentUser.getId());
        return ResponseEntity.created(ApiSupport.location(created.getId())).body(created);
    }

    /** Changes a product. The quantity in the request is ignored (use the stock endpoints). */
    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable("id") Long id, @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    /** Deletes the product, or only hides it when it has stock or order history. */
    @DeleteMapping("/{id}")
    public DeleteResultResponse delete(@PathVariable("id") Long id) {
        boolean erased = productService.delete(id);
        return new DeleteResultResponse(erased, erased
                ? "The product was deleted."
                : "The product has stock or order history, so it was hidden and kept in the records.");
    }
}