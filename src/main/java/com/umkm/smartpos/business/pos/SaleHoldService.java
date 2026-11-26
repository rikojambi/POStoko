package com.umkm.smartpos.business.pos;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.data.repository.SaleRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.SaleHold;
import com.umkm.smartpos.domain.model.SaleRequest;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.ValidationUtil;

import java.sql.Connection;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Menyimpan dan melanjutkan keranjang yang ditunda kasir. */
public final class SaleHoldService {

    private final DatabaseManager database;
    private final SaleRepository sales;
    private final PermissionService permissions;
    private final AuditService audit;
    private final Clock clock;
    private final ObjectMapper mapper = new ObjectMapper();
    private final long outletId;

    public SaleHoldService(DatabaseManager database, SaleRepository sales,
                           PermissionService permissions, AuditService audit,
                           Clock clock, long outletId) {
        this.database = database;
        this.sales = sales;
        this.permissions = permissions;
        this.audit = audit;
        this.clock = clock;
        this.outletId = outletId;
    }

    public SaleHold hold(AuthenticatedUser user, SaleRequest cart) {
        require(user);
        if (cart == null || cart.items() == null || cart.items().isEmpty()) {
            throw new IllegalArgumentException("Keranjang kosong tidak dapat ditunda.");
        }
        SaleRequest cleanCart = new SaleRequest(cart.customerId(), cart.shiftId(), cart.items(),
                List.of(), cart.discountAmount(), cart.taxRate(), cart.roundingAmount(),
                ValidationUtil.nullable(cart.notes()), null);
        long actorId = user.user().id();
        try {
            String json = mapper.writeValueAsString(cleanCart);
            try (Connection c = database.getConnection()) {
                boolean previousAutoCommit = c.getAutoCommit();
                c.setAutoCommit(false);
                try {
                    String prefix = LocalDate.now(clock).format(DateTimeUtil.DISPLAY_DATE).replace("/", "");
                    String holdNo = sales.nextHoldNo(c, prefix);
                    String expires = DateTimeUtil.iso(LocalDateTime.now(clock).plusDays(2));
                    SaleHold hold = new SaleHold(0, outletId, actorId, holdNo, json,
                            cleanCart.customerId(), cleanCart.notes(), "held", expires, "", "");
                    long id = sales.saveHold(c, hold);
                    c.commit();
                    audit.record(user, "SALE_HELD", "pos", "SALE_HOLD", String.valueOf(id),
                            Map.of("holdNo", holdNo));
                    return sales.findHoldById(id).orElseThrow();
                } catch (Exception e) {
                    c.rollback();
                    if (e instanceof RuntimeException runtimeException) {
                        throw runtimeException;
                    }
                    throw new IllegalStateException("Gagal menunda keranjang", e);
                } finally {
                    c.setAutoCommit(previousAutoCommit);
                }
            }
        } catch (Exception e) {
            if (e instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("Gagal menulis keranjang tertunda", e);
        }
    }

    public List<SaleHold> holds(AuthenticatedUser user) {
        require(user);
        return sales.findHolds(outletId, user.user().id());
    }

    public SaleRequest resume(AuthenticatedUser user, long holdId) {
        require(user);
        SaleHold hold = sales.findHoldById(holdId)
                .orElseThrow(() -> new IllegalArgumentException("Keranjang tertunda tidak ditemukan."));
        if (hold.outletId() != outletId || hold.cashierId() != user.user().id()) {
            throw new IllegalArgumentException("Keranjang tertunda bukan milik akun ini.");
        }
        if (!"held".equalsIgnoreCase(hold.status())) {
            throw new IllegalStateException("Keranjang tertunda sudah tidak aktif.");
        }
        try {
            SaleRequest cart = mapper.readValue(hold.cartJson(), SaleRequest.class);
            try (Connection c = database.getConnection()) {
                boolean previousAutoCommit = c.getAutoCommit();
                c.setAutoCommit(false);
                try {
                    sales.setHoldStatus(c, holdId, "resumed");
                    c.commit();
                } catch (Exception e) {
                    c.rollback();
                    throw e;
                } finally {
                    c.setAutoCommit(previousAutoCommit);
                }
            }
            audit.record(user, "SALE_RESUMED", "pos", "SALE_HOLD", String.valueOf(holdId),
                    Map.of("holdNo", hold.holdNo()));
            return cart;
        } catch (Exception e) {
            if (e instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("Gagal melanjutkan keranjang tertunda", e);
        }
    }

    public void cancel(AuthenticatedUser user, long holdId) {
        require(user);
        SaleHold hold = sales.findHoldById(holdId)
                .orElseThrow(() -> new IllegalArgumentException("Keranjang tertunda tidak ditemukan."));
        if (hold.cashierId() != user.user().id()) {
            throw new IllegalArgumentException("Keranjang tertunda bukan milik akun ini.");
        }
        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                sales.setHoldStatus(c, holdId, "cancelled");
                c.commit();
            } catch (Exception e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(previousAutoCommit);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Gagal membatalkan keranjang tertunda", e);
        }
        audit.record(user, "SALE_HOLD_CANCELLED", "pos", "SALE_HOLD", String.valueOf(holdId),
                Map.of("holdNo", hold.holdNo()));
    }

    private void require(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.POS_ACCESS);
        permissions.require(user, PermissionCode.SALE_CREATE);
    }
}
