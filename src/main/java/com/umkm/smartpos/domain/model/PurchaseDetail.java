package com.umkm.smartpos.domain.model;

import java.util.List;

/** Pembelian beserta seluruh barisnya. */
public record PurchaseDetail(Purchase purchase, List<PurchaseItem> items) {
}
