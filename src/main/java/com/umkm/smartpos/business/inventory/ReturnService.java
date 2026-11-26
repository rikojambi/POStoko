package com.umkm.smartpos.business.inventory;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.CashRepository;
import com.umkm.smartpos.data.repository.ReturnRepository;
import com.umkm.smartpos.data.repository.SaleRepository;
import com.umkm.smartpos.data.repository.StockRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.SaleDetail;
import com.umkm.smartpos.domain.model.SaleItem;
import com.umkm.smartpos.domain.model.SaleReturn;
import com.umkm.smartpos.domain.model.SaleReturnItem;
import com.umkm.smartpos.domain.model.SaleReturnItemInput;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.ValidationUtil;

import java.sql.Connection;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Alur retur penjualan: pengajuan, validasi, persetujuan, dan pengembalian stok. */
public final class ReturnService {

    private static final Set<String> CONDITIONS = Set.of("good", "damaged", "lost");

    private final DatabaseManager database;
    private final ReturnRepository returns;
    private final SaleRepository sales;
    private final StockRepository stocks;
    private final AppSettingsRepository settings;
    private final CashRepository cash;
    private final PermissionService permissions;
    private final AuditService audit;
    private final Clock clock;
    private final long outletId;

    public ReturnService(DatabaseManager database, ReturnRepository returns, SaleRepository sales,
                         StockRepository stocks, AppSettingsRepository settings, CashRepository cash,
                         PermissionService permissions, AuditService audit, Clock clock,
                         long outletId) {
        this.database = database;
        this.returns = returns;
        this.sales = sales;
        this.stocks = stocks;
        this.settings = settings;
        this.cash = cash;
        this.permissions = permissions;
        this.audit = audit;
        this.clock = clock;
        this.outletId = outletId;
    }

    public long request(AuthenticatedUser user, long saleId, List<SaleReturnItemInput> inputs,
                        String reason) {
        permissions.require(user, PermissionCode.RETURN_CREATE);
        String reasonText = ValidationUtil.requireText(reason, "Alasan retur", 200);
        SaleDetail sale = sales.findById(saleId)
                .orElseThrow(() -> new IllegalArgumentException("Transaksi tidak ditemukan."));
        if (sale.sale().outletId() != outletId) {
            throw new IllegalArgumentException("Transaksi bukan milik outlet ini.");
        }
        if (!"completed".equals(sale.sale().status())) {
            throw new IllegalStateException("Hanya transaksi selesai yang dapat diretur.");
        }
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("Minimal satu barang retur wajib diisi.");
        }
        Map<Long, SaleItem> byId = new HashMap<>();
        for (SaleItem item : sale.items()) {
            byId.put(item.id(), item);
        }
        List<SaleReturnItem> items = new ArrayList<>();
        long refundTotal = 0;
        long restockTotal = 0;
        try (Connection c = database.getConnection()) {
            for (SaleReturnItemInput input : inputs) {
                if (input == null || input.quantity() <= 0) {
                    throw new IllegalArgumentException("Jumlah retur harus lebih dari nol.");
                }
                String condition = input.condition() == null ? "good" : input.condition().trim();
                if (!CONDITIONS.contains(condition)) {
                    throw new IllegalArgumentException("Kondisi barang tidak valid.");
                }
                SaleItem line = byId.get(input.saleItemId());
                if (line == null) {
                    throw new IllegalArgumentException("Barang tidak ditemukan dalam transaksi ini.");
                }
                long previous = returns.returnedQuantity(c, line.id());
                if (input.quantity() > line.quantity() - previous) {
                    throw new IllegalArgumentException("Jumlah retur melebihi sisa barang yang diretur.");
                }
                long lineRefund = (line.subtotal() * input.quantity() + line.quantity() / 2)
                        / line.quantity();
                long restock = "good".equals(condition) ? input.quantity() : 0;
                refundTotal = Math.addExact(refundTotal, lineRefund);
                restockTotal += restock;
                items.add(new SaleReturnItem(0, 0, line.id(), input.quantity(), condition,
                        lineRefund, 0, DateTimeUtil.isoNow()));
            }
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                String no = returns.nextReturnNo(c,
                        LocalDate.now(clock).format(DateTimeUtil.DISPLAY_DATE).replace("/", ""));
                SaleReturn retur = new SaleReturn(0, saleId, outletId, no, sale.sale().customerId(),
                        user.user().id(), null, reasonText, refundTotal, restockTotal,
                        "pending", null, null, DateTimeUtil.isoNow(), DateTimeUtil.isoNow());
                long id = returns.create(c, retur, items);
                c.commit();
                audit.record(user, "RETURN_REQUESTED", "inventory", "RETURN", String.valueOf(id),
                        Map.of("no", no, "refund", refundTotal));
                return id;
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal menyimpan retur", e);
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

    public void approve(AuthenticatedUser user, long returnId) {
        permissions.require(user, PermissionCode.RETURN_APPROVE);
        SaleReturn retur = returns.findById(returnId)
                .orElseThrow(() -> new IllegalArgumentException("Retur tidak ditemukan."));
        if (!"pending".equals(retur.status())) {
            throw new IllegalStateException("Retur ini sudah diproses.");
        }
        List<SaleReturnItem> items = returns.findItems(returnId);
        SaleDetail sale = sales.findById(retur.saleId())
                .orElseThrow(() -> new IllegalStateException("Transaksi retur tidak ditemukan."));
        Map<Long, SaleItem> saleItems = new HashMap<>();
        for (SaleItem line : sale.items()) {
            saleItems.put(line.id(), line);
        }
        boolean allowNegative = settings.getBoolean("allow_negative_stock", false);
        long actorId = user.user().id();
        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                for (SaleReturnItem item : items) {
                    long restock = "good".equals(item.condition())
                            ? item.quantity() - item.restockedQuantity() : 0;
                    if (restock <= 0) {
                        continue;
                    }
                    SaleItem saleItem = saleItems.get(item.saleItemId());
                    if (saleItem == null) {
                        throw new IllegalStateException("Barang transaksi retur tidak ditemukan.");
                    }
                    if (saleItem.productId() == null) {
                        continue;
                    }
                    stocks.move(c, outletId, null, saleItem.productId(), saleItem.variantId(),
                            null, null, restock, "return", "return", returnId,
                            "Pengembalian stok retur " + retur.returnNo(), actorId, allowNegative);
                    returns.markRestocked(c, item.id(), restock);
                }
                returns.approve(c, returnId, actorId, DateTimeUtil.isoNow());
                cash.addRefundForSale(c, outletId, retur.saleId(), returnId,
                        retur.refundAmount(), actorId);
                c.commit();
                audit.record(user, "RETURN_APPROVED", "inventory", "RETURN",
                        String.valueOf(returnId), Map.of("no", retur.returnNo(),
                                "refund", retur.refundAmount()));
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal menyetujui retur", e);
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

    public List<SaleReturn> list(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.RETURN_VIEW);
        return returns.findAll(outletId);
    }

    public List<SaleReturnItem> items(AuthenticatedUser user, long returnId) {
        permissions.require(user, PermissionCode.RETURN_VIEW);
        return returns.findItems(returnId);
    }
}
