package com.umkm.smartpos.domain.model;

import java.util.List;

/** Transaksi lengkap beserta baris dan pembayarannya. */
public record SaleDetail(Sale sale, List<SaleItem> items, List<SalePayment> payments) {
}
