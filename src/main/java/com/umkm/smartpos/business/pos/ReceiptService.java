package com.umkm.smartpos.business.pos;

import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.CustomerRepository;
import com.umkm.smartpos.data.repository.SaleRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.Receipt;
import com.umkm.smartpos.domain.model.SaleDetail;

/** Menyiapkan data struk dari transaksi yang tersimpan. */
public final class ReceiptService {

    private final SaleRepository sales;
    private final UserRepository users;
    private final CustomerRepository customers;
    private final AppSettingsRepository settings;
    private final PermissionService permissions;

    public ReceiptService(SaleRepository sales, UserRepository users, CustomerRepository customers,
                          AppSettingsRepository settings, PermissionService permissions) {
        this.sales = sales;
        this.users = users;
        this.customers = customers;
        this.settings = settings;
        this.permissions = permissions;
    }

    public Receipt build(AuthenticatedUser user, long saleId) {
        permissions.require(user, PermissionCode.POS_ACCESS);
        permissions.require(user, PermissionCode.SALE_RECEIPT_PRINT);
        SaleDetail detail = sales.findById(saleId)
                .orElseThrow(() -> new IllegalArgumentException("Transaksi tidak ditemukan."));
        String cashier = users.findById(detail.sale().cashierId())
                .map(value -> value.fullName() == null || value.fullName().isBlank()
                        ? value.username() : value.fullName())
                .orElse("Kasir");
        String customer = null;
        if (detail.sale().customerId() != null) {
            customer = customers.findById(detail.sale().customerId())
                    .map(value -> value.name()).orElse(null);
        }
        int paper = parsePaper(settings.get("receipt_paper", "80"));
        return new Receipt(
                settings.get("store_name", "UMKM SmartPOS"),
                settings.get("store_address", ""),
                settings.get("store_phone", ""),
                detail.sale().invoiceNo(),
                detail.sale().createdAt(),
                cashier,
                customer,
                detail.items(),
                detail.sale().subtotal(),
                detail.sale().discountAmount(),
                detail.sale().taxAmount(),
                detail.sale().roundingAmount(),
                detail.sale().totalAmount(),
                detail.payments(),
                paper);
    }

    private int parsePaper(String value) {
        try {
            int parsed = Integer.parseInt(value == null ? "80" : value.trim());
            return parsed == 58 || parsed == 210 || parsed == 297 ? parsed : 80;
        } catch (NumberFormatException e) {
            return 80;
        }
    }
}
