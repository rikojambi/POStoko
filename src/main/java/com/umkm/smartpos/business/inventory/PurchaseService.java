package com.umkm.smartpos.business.inventory;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.data.repository.ProductRepository;
import com.umkm.smartpos.data.repository.PurchaseRepository;
import com.umkm.smartpos.data.repository.StockRepository;
import com.umkm.smartpos.data.repository.SupplierRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.Purchase;
import com.umkm.smartpos.domain.model.PurchaseDetail;
import com.umkm.smartpos.domain.model.PurchaseItem;
import com.umkm.smartpos.domain.model.PurchaseItemInput;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.ValidationUtil;

import java.sql.Connection;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Alur pembelian: buat pesanan dan terima barang ke ledger stok. */
public final class PurchaseService {

    private final DatabaseManager database;
    private final PurchaseRepository purchases;
    private final StockRepository stocks;
    private final SupplierRepository suppliers;
    private final ProductRepository products;
    private final PermissionService permissions;
    private final AuditService audit;
    private final Clock clock;
    private final long outletId;

    public PurchaseService(DatabaseManager database, PurchaseRepository purchases,
                           StockRepository stocks, SupplierRepository suppliers,
                           ProductRepository products, PermissionService permissions,
                           AuditService audit, Clock clock, long outletId) {
        this.database = database;
        this.purchases = purchases;
        this.stocks = stocks;
        this.suppliers = suppliers;
        this.products = products;
        this.permissions = permissions;
        this.audit = audit;
        this.clock = clock;
        this.outletId = outletId;
    }

    public PurchaseDetail create(AuthenticatedUser user, long supplierId,
                                 List<PurchaseItemInput> inputs, long additionalCost,
                                 long discountAmount, long taxAmount, String notes) {
        permissions.require(user, PermissionCode.PURCHASE_EDIT);
        suppliers.findById(supplierId)
                .orElseThrow(() -> new IllegalArgumentException("Supplier tidak ditemukan."));
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("Minimal satu barang pembelian wajib diisi.");
        }
        List<PurchaseItem> items = new ArrayList<>();
        long subtotal = 0;
        for (PurchaseItemInput input : inputs) {
            if (input == null || input.quantity() <= 0) {
                throw new IllegalArgumentException("Jumlah tiap barang harus lebih dari nol.");
            }
            var product = products.findById(input.productId())
                    .orElseThrow(() -> new IllegalArgumentException("Produk tidak ditemukan."));
            if (product.outletId() != outletId || !product.active()) {
                throw new IllegalArgumentException("Produk tidak tersedia untuk outlet ini.");
            }
            if (input.variantId() != null && products.findVariants(product.id(), true).stream()
                    .noneMatch(value -> value.id() == input.variantId() && value.active())) {
                throw new IllegalArgumentException("Varian produk tidak tersedia.");
            }
            long cost = ValidationUtil.requireNonNegative(input.unitCost(), "Harga beli");
            long discount = ValidationUtil.requireNonNegative(input.discountAmount(), "Diskon item");
            long tax = ValidationUtil.requireNonNegative(input.taxAmount(), "Pajak item");
            long gross = Math.multiplyExact(cost, input.quantity());
            if (discount > gross) {
                throw new IllegalArgumentException("Diskon item melebihi nilai pesanan.");
            }
            long lineSubtotal = gross - discount + tax;
            subtotal = Math.addExact(subtotal, lineSubtotal);
            items.add(new PurchaseItem(0, 0, product.id(), input.variantId(), product.unitId(),
                    input.quantity(), 0, cost, discount, tax, lineSubtotal,
                    ValidationUtil.nullable(input.batchNo()),
                    ValidationUtil.nullable(input.expiryDate())));
        }
        long discount = ValidationUtil.requireNonNegative(discountAmount, "Diskon");
        long extra = ValidationUtil.requireNonNegative(additionalCost, "Biaya tambahan");
        long tax = ValidationUtil.requireNonNegative(taxAmount, "Pajak");
        if (discount > subtotal) {
            throw new IllegalArgumentException("Diskon melebihi subtotal pembelian.");
        }
        long total = Math.addExact(subtotal - discount + tax, extra);
        String now = DateTimeUtil.iso(LocalDate.now(clock).atStartOfDay());
        long actorId = user.user().id();
        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                String no = purchases.nextPurchaseNo(c,
                        LocalDate.now(clock).format(DateTimeUtil.DISPLAY_DATE).replace("/", ""));
                Purchase purchase = new Purchase(0, outletId, supplierId, no, now, null, "draft",
                        "unpaid", 0, subtotal, extra, discount, tax, total, 0,
                        ValidationUtil.nullable(notes), DateTimeUtil.isoNow(), DateTimeUtil.isoNow());
                long id = purchases.create(c, purchase, items, actorId);
                c.commit();
                audit.record(user, "PURCHASE_CREATED", "inventory", "PURCHASE", String.valueOf(id),
                        Map.of("no", no, "total", total));
                return purchases.findById(id).orElseThrow();
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal menyimpan pembelian", e);
            } finally {
                c.setAutoCommit(previousAutoCommit);
            }
        } catch (Exception e) {
            if (e instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("Gagal membuka koneksi database", e);
        }
    }

    public PurchaseDetail receive(AuthenticatedUser user, long purchaseId,
                                  Map<Long, Long> receivedQuantities) {
        permissions.require(user, PermissionCode.PURCHASE_EDIT);
        PurchaseDetail detail = purchases.findById(purchaseId)
                .orElseThrow(() -> new IllegalArgumentException("Pembelian tidak ditemukan."));
        if ("received".equals(detail.purchase().status())
                || "cancelled".equals(detail.purchase().status())) {
            throw new IllegalStateException("Pembelian ini sudah tidak dapat diterima.");
        }
        if (receivedQuantities == null || receivedQuantities.isEmpty()) {
            throw new IllegalArgumentException("Belum ada barang yang ditandai diterima.");
        }
        long actorId = user.user().id();
        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                boolean allReceived = true;
                for (PurchaseItem item : detail.items()) {
                    long received = receivedQuantities.getOrDefault(item.id(), 0L);
                    if (received == 0) {
                        allReceived = false;
                        continue;
                    }
                    ValidationUtil.requirePositive(received, "Jumlah terima");
                    long remaining = item.quantityOrdered() - item.quantityReceived();
                    if (received > remaining) {
                        throw new IllegalArgumentException("Jumlah terima melebihi sisa pesanan.");
                    }
                    stocks.move(c, outletId, null, item.productId(), item.variantId(),
                            item.batchNo(), item.expiryDate(), received, "purchase", "purchase",
                            purchaseId, "Penerimaan " + detail.purchase().purchaseNo(),
                            actorId, true);
                    purchases.recordReceipt(c, item.id(), received);
                    if (item.quantityReceived() + received < item.quantityOrdered()) {
                        allReceived = false;
                    }
                }
                purchases.updateStatus(c, purchaseId, allReceived ? "received" : "partial");
                c.commit();
                audit.record(user, "PURCHASE_RECEIVED", "inventory", "PURCHASE",
                        String.valueOf(purchaseId), Map.of("no", detail.purchase().purchaseNo(),
                                "complete", allReceived));
                return purchases.findById(purchaseId).orElseThrow();
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal memproses penerimaan", e);
            } finally {
                c.setAutoCommit(previousAutoCommit);
            }
        } catch (Exception e) {
            if (e instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("Gagal membuka koneksi database", e);
        }
    }

    public List<PurchaseDetail> list(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.PURCHASE_VIEW);
        return purchases.findAll(outletId, 200);
    }
}
