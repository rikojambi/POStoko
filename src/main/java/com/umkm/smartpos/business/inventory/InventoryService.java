package com.umkm.smartpos.business.inventory;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.InventoryRepository;
import com.umkm.smartpos.data.repository.ProductRepository;
import com.umkm.smartpos.data.repository.StockRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.OpnameItemInput;
import com.umkm.smartpos.domain.model.StockAdjustment;
import com.umkm.smartpos.domain.model.StockBalanceRow;
import com.umkm.smartpos.domain.model.StockMovement;
import com.umkm.smartpos.domain.model.StockOpname;
import com.umkm.smartpos.domain.model.StockOpnameItem;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.ValidationUtil;

import java.sql.Connection;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Manajemen stok: laporan, ledger, penyesuaian, dan hitungan fisik (opname). */
public final class InventoryService {

    private final DatabaseManager database;
    private final InventoryRepository inventory;
    private final StockRepository stocks;
    private final ProductRepository products;
    private final AppSettingsRepository settings;
    private final PermissionService permissions;
    private final AuditService audit;
    private final Clock clock;
    private final long outletId;

    public InventoryService(DatabaseManager database, InventoryRepository inventory,
                            StockRepository stocks, ProductRepository products,
                            AppSettingsRepository settings, PermissionService permissions,
                            AuditService audit, Clock clock, long outletId) {
        this.database = database;
        this.inventory = inventory;
        this.stocks = stocks;
        this.products = products;
        this.settings = settings;
        this.permissions = permissions;
        this.audit = audit;
        this.clock = clock;
        this.outletId = outletId;
    }

    public List<StockBalanceRow> stockReport(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.STOCK_VIEW);
        return inventory.stockReport(outletId);
    }

    public List<StockMovement> movements(AuthenticatedUser user, Long productId, int limit) {
        permissions.require(user, PermissionCode.STOCK_VIEW);
        return inventory.movements(outletId, productId, limit);
    }

    public long adjust(AuthenticatedUser user, StockAdjustment adjustment) {
        permissions.require(user, PermissionCode.STOCK_EDIT);
        if (adjustment == null || adjustment.productId() <= 0) {
            throw new IllegalArgumentException("Produk penyesuaian wajib dipilih.");
        }
        if (adjustment.quantity() == 0) {
            throw new IllegalArgumentException("Jumlah penyesuaian tidak boleh nol.");
        }
        String reason = ValidationUtil.requireText(adjustment.reason(), "Alasan", 200);
        products.findById(adjustment.productId())
                .orElseThrow(() -> new IllegalArgumentException("Produk tidak ditemukan."));
        boolean allowNegative = settings.getBoolean("allow_negative_stock", false);
        long actorId = user.user().id();
        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                long balance = stocks.move(c, outletId, null, adjustment.productId(),
                        adjustment.variantId(), null, null, adjustment.quantity(),
                        "adjustment", "adjustment", null, reason, actorId, allowNegative);
                c.commit();
                audit.record(user, "STOCK_ADJUSTED", "inventory", "PRODUCT",
                        String.valueOf(adjustment.productId()),
                        Map.of("quantity", adjustment.quantity(), "balance", balance, "reason", reason));
                return balance;
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal menyesuaikan stok", e);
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

    public long createOpname(AuthenticatedUser user, List<OpnameItemInput> inputs, String notes) {
        permissions.require(user, PermissionCode.STOCK_OPNAME);
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("Minimal satu produk wajib dihitung.");
        }
        List<StockOpnameItem> items = new ArrayList<>();
        try (Connection c = database.getConnection()) {
            for (OpnameItemInput input : inputs) {
                if (input == null || input.productId() <= 0) {
                    throw new IllegalArgumentException("Produk opname tidak valid.");
                }
                long actual = ValidationUtil.requireNonNegative(input.actualQuantity(), "Jumlah fisik");
                products.findById(input.productId())
                        .orElseThrow(() -> new IllegalArgumentException("Produk tidak ditemukan."));
                long system = stocks.totalBalanceWithCache(c, outletId, input.productId(),
                        input.variantId());
                items.add(new StockOpnameItem(0, 0, input.productId(), input.variantId(),
                        system, actual, actual - system, ValidationUtil.nullable(input.notes())));
            }
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                String no = inventory.nextOpnameNo(c,
                        LocalDate.now(clock).format(DateTimeUtil.DISPLAY_DATE).replace("/", ""));
                StockOpname opname = new StockOpname(0, outletId, null, no,
                        DateTimeUtil.iso(LocalDate.now(clock).atStartOfDay()),
                        "draft", ValidationUtil.nullable(notes), DateTimeUtil.isoNow(),
                        DateTimeUtil.isoNow());
                long id = inventory.saveOpname(c, opname, items, user.user().id());
                c.commit();
                audit.record(user, "OPNAME_CREATED", "inventory", "OPNAME", String.valueOf(id),
                        Map.of("no", no, "items", items.size()));
                return id;
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal menyimpan opname", e);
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

    public void completeOpname(AuthenticatedUser user, long opnameId) {
        permissions.require(user, PermissionCode.STOCK_OPNAME);
        StockOpname opname = inventory.findOpname(opnameId)
                .orElseThrow(() -> new IllegalArgumentException("Opname tidak ditemukan."));
        if (!"draft".equals(opname.status())) {
            throw new IllegalStateException("Opname ini sudah diproses.");
        }
        List<StockOpnameItem> items = inventory.findOpnameItems(opnameId);
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Opname tidak memiliki barang.");
        }
        boolean allowNegative = settings.getBoolean("allow_negative_stock", false);
        long actorId = user.user().id();
        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                for (StockOpnameItem item : items) {
                    if (item.difference() == 0) {
                        continue;
                    }
                    stocks.move(c, outletId, null, item.productId(), item.variantId(), null, null,
                            item.difference(), "opname", "opname", opnameId,
                            "Penyesuaian opname " + opname.opnameNo(), actorId, allowNegative);
                }
                inventory.completeOpname(c, opnameId);
                c.commit();
                audit.record(user, "OPNAME_COMPLETED", "inventory", "OPNAME",
                        String.valueOf(opnameId), Map.of("no", opname.opnameNo(),
                                "items", items.size()));
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal memproses opname", e);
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

    public List<StockOpname> opnames(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.STOCK_OPNAME);
        return inventory.opnames(outletId);
    }

    public List<StockOpnameItem> opnameItems(AuthenticatedUser user, long opnameId) {
        permissions.require(user, PermissionCode.STOCK_OPNAME);
        return inventory.findOpnameItems(opnameId);
    }
}
