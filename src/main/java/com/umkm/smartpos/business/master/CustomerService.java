package com.umkm.smartpos.business.master;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.CustomerRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.Customer;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.ValidationUtil;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Logika bisnis data pelanggan. */
public final class CustomerService {

    private static final Set<String> CUSTOMER_TYPES = Set.of("umum", "terdaftar", "grosir");

    private final CustomerRepository customers;
    private final PermissionService permissions;
    private final AuditService audit;
    private final long outletId;

    public CustomerService(CustomerRepository customers, PermissionService permissions,
                           AuditService audit, long outletId) {
        this.customers = customers;
        this.permissions = permissions;
        this.audit = audit;
        this.outletId = outletId;
    }

    public List<Customer> list(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.CUSTOMER_VIEW);
        return customers.findAll(outletId);
    }

    public Customer save(AuthenticatedUser user, Customer customer) {
        permissions.require(user, PermissionCode.CUSTOMER_MANAGE);
        String name = ValidationUtil.requireText(customer.name(), "Nama pelanggan", 120);
        String code = ValidationUtil.nullable(customer.code());
        if (code == null) {
            code = codeFromName(name);
        } else {
            if (!ValidationUtil.isValidCode(code)) {
                throw new IllegalArgumentException("Kode pelanggan hanya boleh huruf, angka, titik, garis bawah, atau dash.");
            }
            code = code.toUpperCase(Locale.ROOT);
        }
        String email = ValidationUtil.nullable(customer.email());
        if (email != null && !ValidationUtil.isValidEmail(email)) {
            throw new IllegalArgumentException("Format email pelanggan tidak valid.");
        }
        String phone = ValidationUtil.nullable(customer.phone());
        if (phone != null && !ValidationUtil.isValidPhone(phone)) {
            throw new IllegalArgumentException("Format nomor telepon pelanggan tidak valid.");
        }
        String type = ValidationUtil.clean(customer.customerType()).toLowerCase(Locale.ROOT);
        if (type.isEmpty()) {
            type = "umum";
        }
        if (!CUSTOMER_TYPES.contains(type)) {
            throw new IllegalArgumentException("Jenis pelanggan tidak dikenal.");
        }
        String joinedAt = ValidationUtil.isBlank(customer.joinedAt())
                ? DateTimeUtil.iso(LocalDate.now().atStartOfDay())
                : customer.joinedAt();
        if (customers.existsCode(outletId, code, customer.id())) {
            throw new IllegalArgumentException("Kode pelanggan sudah digunakan.");
        }

        Customer normalized = new Customer(
                customer.id(), outletId, code, name, phone, email,
                ValidationUtil.nullable(customer.address()), joinedAt, type,
                ValidationUtil.nullable(customer.classification()),
                customer.active(), customer.createdAt(), customer.updatedAt());
        long id = customer.id() == 0 ? customers.create(normalized) : saveUpdate(normalized);
        audit.record(user, customer.id() == 0 ? "CUSTOMER_CREATED" : "CUSTOMER_UPDATED",
                "master", "CUSTOMER", String.valueOf(id), Map.of("name", name, "code", code));
        return customers.findById(id).orElseThrow();
    }

    public void archive(AuthenticatedUser user, long id) {
        permissions.require(user, PermissionCode.CUSTOMER_MANAGE);
        Customer customer = customers.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Pelanggan tidak ditemukan."));
        customers.archive(id);
        audit.record(user, "CUSTOMER_ARCHIVED", "master", "CUSTOMER", String.valueOf(id),
                Map.of("name", customer.name()));
    }

    private long saveUpdate(Customer customer) {
        customers.update(customer);
        return customer.id();
    }

    private String codeFromName(String name) {
        String code = name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "-")
                .replaceAll("^-|-$", "");
        if (code.length() > 40) {
            code = code.substring(0, 40);
        }
        return code.isEmpty() ? "PELANGGAN" : code;
    }
}
