package com.umkm.smartpos.business.finance;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.data.repository.CashRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.CashMovementRow;
import com.umkm.smartpos.domain.model.CashSession;
import com.umkm.smartpos.domain.model.ShiftSummary;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.ValidationUtil;

import java.sql.Connection;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Alur buka/tutup shift kas dan pencatatan kas masuk/keluar. */
public final class CashService {

    private final DatabaseManager database;
    private final CashRepository cash;
    private final PermissionService permissions;
    private final AuditService audit;
    private final Clock clock;
    private final long outletId;

    public CashService(DatabaseManager database, CashRepository cash,
                       PermissionService permissions, AuditService audit, Clock clock,
                       long outletId) {
        this.database = database;
        this.cash = cash;
        this.permissions = permissions;
        this.audit = audit;
        this.clock = clock;
        this.outletId = outletId;
    }

    public CashSession openShift(AuthenticatedUser user, long openingCash, String notes) {
        permissions.require(user, PermissionCode.CASH_SHIFT);
        ValidationUtil.requireNonNegative(openingCash, "Saldo awal kas");
        long cashierId = user.user().id();
        if (cash.findOpen(outletId, cashierId).isPresent()) {
            throw new IllegalStateException("Masih ada sesi kas yang belum ditutup.");
        }
        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                String now = DateTimeUtil.isoNow();
                String no = cash.nextSessionNo(c,
                        LocalDate.now(clock).format(DateTimeUtil.DISPLAY_DATE).replace("/", ""));
                CashSession session = new CashSession(0, outletId, cashierId, no, now, null,
                        openingCash, null, null, null, "open", ValidationUtil.nullable(notes), now);
                long id = cash.open(c, session);
                cash.addMovement(c, id, outletId, "in", openingCash, "session", id,
                        "Saldo awal shift " + no, cashierId);
                c.commit();
                audit.record(user, "CASH_SHIFT_OPENED", "finance", "CASH_SESSION",
                        String.valueOf(id), Map.of("no", no, "opening", openingCash));
                return cash.findById(id).orElseThrow();
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal membuka sesi kas", e);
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

    public CashSession closeShift(AuthenticatedUser user, long sessionId, long actualCash,
                                  String notes) {
        permissions.require(user, PermissionCode.CASH_SHIFT);
        ValidationUtil.requireNonNegative(actualCash, "Saldo akhir kas");
        CashSession session = cash.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Sesi kas tidak ditemukan."));
        if (session.outletId() != outletId || !"open".equals(session.status())) {
            throw new IllegalStateException("Sesi kas tidak aktif untuk outlet ini.");
        }
        ShiftSummary summary = summary(user, sessionId);
        long difference = actualCash - summary.expectedCash();
        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                cash.close(c, sessionId, summary.expectedCash(), actualCash, difference,
                        DateTimeUtil.isoNow(), ValidationUtil.nullable(notes));
                c.commit();
                audit.record(user, "CASH_SHIFT_CLOSED", "finance", "CASH_SESSION",
                        String.valueOf(sessionId), Map.of("no", session.sessionNo(),
                                "expected", summary.expectedCash(), "actual", actualCash,
                                "difference", difference));
                return cash.findById(sessionId).orElseThrow();
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal menutup sesi kas", e);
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

    public Optional<CashSession> activeShift(AuthenticatedUser user) {
        requireViewOrPos(user);
        return cash.findOpen(outletId, user.user().id());
    }

    public List<CashSession> shifts(AuthenticatedUser user) {
        requireViewOrPos(user);
        return cash.sessions(outletId, 200);
    }

    public ShiftSummary summary(AuthenticatedUser user, long sessionId) {
        requireViewOrPos(user);
        CashSession session = cash.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Sesi kas tidak ditemukan."));
        try (Connection c = database.getConnection()) {
            long cashSales = cash.cashSales(c, sessionId);
            long nonCash = cash.nonCashSales(c, sessionId);
            long refunds = cash.refunds(c, sessionId);
            long expenses = cash.expenseOut(c, sessionId);
            long expected = session.openingCash() + cashSales - refunds - expenses;
            long difference = session.actualCash() == null ? 0 : session.actualCash() - expected;
            return new ShiftSummary(session, cashSales, nonCash, refunds, expenses,
                    expected, difference);
        } catch (Exception e) {
            if (e instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("Gagal menghitung rekap kas", e);
        }
    }

    public void recordMovement(AuthenticatedUser user, String type, long amount,
                               String description) {
        permissions.require(user, PermissionCode.CASH_SHIFT);
        if (!"in".equals(type) && !"out".equals(type)) {
            throw new IllegalArgumentException("Jenis pergerakan kas tidak valid.");
        }
        ValidationUtil.requirePositive(amount, "Nominal kas");
        String text = ValidationUtil.requireText(description, "Keterangan", 200);
        CashSession session = cash.findOpen(outletId, user.user().id())
                .orElseThrow(() -> new IllegalStateException("Tidak ada sesi kas aktif."));
        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                cash.addMovement(c, session.id(), outletId, type, amount, "manual", null,
                        text, user.user().id());
                c.commit();
                audit.record(user, "CASH_MOVEMENT", "finance", "CASH_SESSION",
                        String.valueOf(session.id()), Map.of("type", type, "amount", amount));
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal mencatat pergerakan kas", e);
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

    public List<CashMovementRow> movements(AuthenticatedUser user, long sessionId) {
        requireViewOrPos(user);
        return cash.movements(sessionId);
    }

    private void requireViewOrPos(AuthenticatedUser user) {
        permissions.requireAny(user, PermissionCode.CASH_VIEW, PermissionCode.CASH_SHIFT,
                PermissionCode.POS_ACCESS, PermissionCode.SALE_CREATE);
    }
}
