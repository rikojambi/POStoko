package com.umkm.smartpos.domain.model;

/** Pengeluaran operasional. */
public record Expense(
        long id, long outletId, String category, String description, long amount,
        String expenseDate, String paymentMethod, String referenceNo, Long createdBy,
        String createdAt) {
}
