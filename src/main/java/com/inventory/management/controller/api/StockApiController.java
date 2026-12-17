package com.inventory.management.controller.api;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventory.management.dto.LowStockProductResponse;
import com.inventory.management.dto.PageResponse;
import com.inventory.management.dto.StockAdjustmentRequest;
import com.inventory.management.dto.StockMovementRequest;
import com.inventory.management.dto.StockSummaryResponse;
import com.inventory.management.dto.StockTransactionResponse;
import com.inventory.management.entity.TransactionType;
import com.inventory.management.security.CustomUserDetails;
import com.inventory.management.service.StockService;

import jakarta.validation.Valid;

/**
 * REST API for stock. The low-stock list is open to ADMIN and STAFF.
 * Everything else is ADMIN only (see SecurityConfig).
 */
@RestController
@RequestMapping("/api/stock")
public class StockApiController {

    private final StockService stockService;

    public StockApiController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping("/summary")
    public StockSummaryResponse summary() {
        return stockService.getSummary();
    }

    @GetMapping("/low")
    public List<LowStockProductResponse> lowStock() {
        return stockService.getLowStockProducts();
    }

    /** The stock history, newest first. Every filter is optional. */
    @GetMapping("/history")
    public PageResponse<StockTransactionResponse> history(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "type", required = false) TransactionType type,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return PageResponse.from(stockService.searchHistory(keyword, type, from, to,
                ApiSupport.page(page), ApiSupport.size(size)));
    }

    @PostMapping("/in")
    public ResponseEntity<StockTransactionResponse> stockIn(@Valid @RequestBody StockMovementRequest request,
                                                            @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED).body(stockService.stockIn(request, currentUser.getId()));
    }

    @PostMapping("/out")
    public ResponseEntity<StockTransactionResponse> stockOut(@Valid @RequestBody StockMovementRequest request,
                                                             @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED).body(stockService.stockOut(request, currentUser.getId()));
    }

    @PostMapping("/adjust")
    public ResponseEntity<StockTransactionResponse> adjust(@Valid @RequestBody StockAdjustmentRequest request,
                                                           @AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED).body(stockService.adjust(request, currentUser.getId()));
    }
}