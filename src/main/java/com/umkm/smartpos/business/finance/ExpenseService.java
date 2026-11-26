package com.umkm.smartpos.business.finance;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.data.repository.CashRepository;
import com.umkm.smartpos.data.repository.ExpenseRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.CashSession;
import com.umkm.smartpos.domain.model.Expense;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.ValidationUtil;

import java.sql.Connection;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Logika pengeluaran operasional dan pencatatan keluar kas bila shift aktif. */
public final class ExpenseService {

    private final DatabaseManager database;
    private final ExpenseRepository expenses;
    private final CashRepository cash;
    private final PermissionService permissions;
    private final AuditService audit;
    private final long outletId;

    public ExpenseService(DatabaseManager database, ExpenseRepository expenses, CashRepository cash,
                          PermissionService permissions, AuditService audit, long outletId) {
        this.database = database;
        this.expenses = expenses;
        this.cash = cash;
        this.permissions = permissions;
        this.audit = audit;
        this.outletId = outletId;
    }

    public long create(AuthenticatedUser user, String category, String description, long amount,
                       String expenseDate, String paymentMethod, String referenceNo,
                       boolean attachToShift) {
        permissions.require(user, PermissionCode.EXPENSE_MANAGE);
        String text = ValidationUtil.requireText(category, "Kategori", 80);
        String detail = ValidationUtil.requireText(description, "Keterangan", 200);
        ValidationUtil.requirePositive(amount, "Nominal pengeluaran");
        String displayDate = ValidationUtil.isBlank(expenseDate)
                ? LocalDate.now().format(DateTimeUtil.DISPLAY_DATE)
                : expenseDate.trim();
        LocalDate parsedDate;
        try {
            parsedDate = LocalDate.parse(displayDate, DateTimeUtil.DISPLAY_DATE);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Tanggal pengeluaran harus DD/MM/YYYY.");
        }
        String date = parsedDate.format(DateTimeFormatter.ISO_LOCAL_DATE);
        String method = ValidationUtil.nullable(paymentMethod);
        String reference = ValidationUtil.nullable(referenceNo);
        CashSession session = attachToShift ? cash.findOpen(outletId, user.user().id()).orElse(null) : null;
        long id;
        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                id = expenses.create(new Expense(0, outletId, text, detail, amount, date,
                        method, reference, user.user().id(), DateTimeUtil.isoNow()));
                if (session != null && "cash".equalsIgnoreCase(method == null ? "cash" : method)) {
                    cash.addMovement(c, session.id(), outletId, "expense", amount, "expense", id,
                            detail, user.user().id());
                }
                c.commit();
                audit.record(user, "EXPENSE_CREATED", "finance", "EXPENSE", String.valueOf(id),
                        Map.of("category", text, "amount", amount, "date", date));
                return id;
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal menyimpan pengeluaran", e);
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

    public List<Expense> list(AuthenticatedUser user, String fromDate, String toDate) {
        permissions.require(user, PermissionCode.EXPENSE_MANAGE);
        return expenses.findAll(outletId, isoDate(fromDate, "Tanggal awal"),
                isoDate(toDate, "Tanggal akhir"));
    }

    private static String isoDate(String value, String field) {
        if (ValidationUtil.isBlank(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DateTimeUtil.DISPLAY_DATE)
                    .format(DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(field + " harus DD/MM/YYYY.");
        }
    }
}
