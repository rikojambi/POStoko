package com.umkm.smartpos.business.master;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.SupplierRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.Supplier;
import com.umkm.smartpos.util.ValidationUtil;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Logika bisnis data supplier. */
public final class SupplierService {

    private final SupplierRepository suppliers;
    private final PermissionService permissions;
    private final AuditService audit;
    private final long outletId;

    public SupplierService(SupplierRepository suppliers, PermissionService permissions,
                           AuditService audit, long outletId) {
        this.suppliers = suppliers;
        this.permissions = permissions;
        this.audit = audit;
        this.outletId = outletId;
    }

    public List<Supplier> list(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.SUPPLIER_MANAGE);
        return suppliers.findAll(outletId);
    }

    public Supplier save(AuthenticatedUser user, Supplier supplier) {
        permissions.require(user, PermissionCode.SUPPLIER_MANAGE);
        String name = ValidationUtil.requireText(supplier.name(), "Nama supplier", 120);
        String code = ValidationUtil.nullable(supplier.code());
        if (code == null) {
            code = codeFromName(name);
        } else {
            if (!ValidationUtil.isValidCode(code)) {
                throw new IllegalArgumentException("Kode supplier hanya boleh huruf, angka, titik, garis bawah, atau dash.");
            }
            code = code.toUpperCase(Locale.ROOT);
        }
        String email = ValidationUtil.nullable(supplier.email());
        if (email != null && !ValidationUtil.isValidEmail(email)) {
            throw new IllegalArgumentException("Format email supplier tidak valid.");
        }
        String phone = ValidationUtil.nullable(supplier.phone());
        if (phone != null && !ValidationUtil.isValidPhone(phone)) {
            throw new IllegalArgumentException("Format nomor telepon supplier tidak valid.");
        }
        int term = ValidationUtil.requireNonNegative(supplier.paymentTermDays(), "Lama pembayaran");
        if (suppliers.existsCode(outletId, code, supplier.id())) {
            throw new IllegalArgumentException("Kode supplier sudah digunakan.");
        }

        Supplier normalized = new Supplier(
                supplier.id(), outletId, code, name,
                ValidationUtil.nullable(supplier.address()),
                ValidationUtil.nullable(supplier.contactName()),
                phone, email, term,
                ValidationUtil.nullable(supplier.notes()),
                supplier.active(), supplier.createdAt(), supplier.updatedAt());
        long id = supplier.id() == 0 ? suppliers.create(normalized) : saveUpdate(normalized);
        audit.record(user, supplier.id() == 0 ? "SUPPLIER_CREATED" : "SUPPLIER_UPDATED",
                "master", "SUPPLIER", String.valueOf(id), Map.of("name", name, "code", code));
        return suppliers.findById(id).orElseThrow();
    }

    public void archive(AuthenticatedUser user, long id) {
        permissions.require(user, PermissionCode.SUPPLIER_MANAGE);
        Supplier supplier = suppliers.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Supplier tidak ditemukan."));
        suppliers.archive(id);
        audit.record(user, "SUPPLIER_ARCHIVED", "master", "SUPPLIER", String.valueOf(id),
                Map.of("name", supplier.name()));
    }

    private long saveUpdate(Supplier supplier) {
        suppliers.update(supplier);
        return supplier.id();
    }

    private String codeFromName(String name) {
        String code = name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "-")
                .replaceAll("^-|-$", "");
        if (code.length() > 40) {
            code = code.substring(0, 40);
        }
        return code.isEmpty() ? "SUPPLIER" : code;
    }
}
