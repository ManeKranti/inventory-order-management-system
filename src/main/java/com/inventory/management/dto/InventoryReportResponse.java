package com.inventory.management.dto;

import java.time.LocalDate;
import java.util.List;

import com.inventory.management.entity.TransactionType;

/**
 * The inventory transaction report: a summary per type and one page of stock changes.
 */
public class InventoryReportResponse {

    private final String keyword;
    private final TransactionType type;
    private final LocalDate from;
    private final LocalDate to;
    private final List<TypeSummaryRow> typeRows;
    private final long totalRecords;
    private final PageResponse<StockTransactionResponse> transactions;

    public InventoryReportResponse(String keyword, TransactionType type, LocalDate from, LocalDate to,
                                   List<TypeSummaryRow> typeRows, long totalRecords,
                                   PageResponse<StockTransactionResponse> transactions) {
        this.keyword = keyword;
        this.type = type;
        this.from = from;
        this.to = to;
        this.typeRows = typeRows;
        this.totalRecords = totalRecords;
        this.transactions = transactions;
    }

    public String getKeyword() {
        return keyword;
    }

    public TransactionType getType() {
        return type;
    }

    public LocalDate getFrom() {
        return from;
    }

    public LocalDate getTo() {
        return to;
    }

    public List<TypeSummaryRow> getTypeRows() {
        return typeRows;
    }

    public long getTotalRecords() {
        return totalRecords;
    }

    public PageResponse<StockTransactionResponse> getTransactions() {
        return transactions;
    }
}