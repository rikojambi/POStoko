package com.umkm.smartpos.presentation.finance;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.CashFlowRow;
import com.umkm.smartpos.domain.model.CashMovementRow;
import com.umkm.smartpos.domain.model.CashSession;
import com.umkm.smartpos.domain.model.Expense;
import com.umkm.smartpos.domain.model.ProfitReport;
import com.umkm.smartpos.domain.model.ShiftSummary;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.MoneyUtil;
import com.umkm.smartpos.util.ValidationUtil;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.time.LocalDate;

/** State layar keuangan: shift kas, pengeluaran, dan laporan. */
public final class FinanceViewModel {

    private final AppContext context;
    private final AuthenticatedUser user;

    private final ObservableList<CashSession> sessions = FXCollections.observableArrayList();
    private final ObservableList<CashMovementRow> movements = FXCollections.observableArrayList();
    private final ObservableList<Expense> expenses = FXCollections.observableArrayList();
    private final ObservableList<CashFlowRow> cashFlow = FXCollections.observableArrayList();

    private final StringProperty status = new SimpleStringProperty();
    private final StringProperty error = new SimpleStringProperty();
    private final StringProperty summaryText = new SimpleStringProperty("Pilih sesi kas untuk melihat rekap.");
    private final StringProperty profitText = new SimpleStringProperty("Laporan belum dihitung.");
    private final ObjectProperty<ShiftSummary> selectedSummary = new SimpleObjectProperty<>();

    private final BooleanProperty canShift = new SimpleBooleanProperty();
    private final BooleanProperty canViewCash = new SimpleBooleanProperty();
    private final BooleanProperty canExpense = new SimpleBooleanProperty();
    private final BooleanProperty canProfit = new SimpleBooleanProperty();
    private final BooleanProperty canReport = new SimpleBooleanProperty();

    public FinanceViewModel(AppContext context) {
        this.context = context;
        this.user = context.session().user();
        canShift.set(context.permissions().has(user, PermissionCode.CASH_SHIFT));
        canViewCash.set(context.permissions().hasAny(user, PermissionCode.CASH_VIEW,
                PermissionCode.CASH_SHIFT, PermissionCode.POS_ACCESS));
        canExpense.set(context.permissions().has(user, PermissionCode.EXPENSE_MANAGE));
        canProfit.set(context.permissions().has(user, PermissionCode.REPORT_PROFIT_VIEW));
        canReport.set(context.permissions().hasAny(user, PermissionCode.REPORT_SALES_VIEW,
                PermissionCode.REPORT_PROFIT_VIEW));
        refresh();
    }

    public void refresh() {
        error.set("");
        run(() -> {
            sessions.setAll(context.cash().shifts(user));
            if (canExpense.get()) {
                expenses.setAll(context.expenses().list(user, "", ""));
            }
            CashSession active = context.cash().activeShift(user).orElse(null);
            if (active != null) {
                selectSession(active);
            } else {
                movements.clear();
                selectedSummary.set(null);
                summaryText.set("Belum ada sesi kas aktif untuk kasir ini.");
            }
            String today = LocalDate.now().format(DateTimeUtil.DISPLAY_DATE);
            if (canReport.get()) {
                cashFlow.setAll(context.finance().cashFlow(user, today, today));
            }
            if (canProfit.get()) {
                showProfit(today, today);
            }
            status.set("Data keuangan dimuat ulang");
        }, "Gagal memuat data keuangan.");
    }

    public void selectSession(CashSession session) {
        if (session == null) {
            movements.clear();
            selectedSummary.set(null);
            summaryText.set("Pilih sesi kas untuk melihat rekap.");
            return;
        }
        run(() -> {
            ShiftSummary summary = context.cash().summary(user, session.id());
            selectedSummary.set(summary);
            movements.setAll(context.cash().movements(user, session.id()));
            summaryText.set("Saldo awal " + MoneyUtil.format(summary.session().openingCash())
                    + " | Tunai " + MoneyUtil.format(summary.cashSales())
                    + " | Non-tunai " + MoneyUtil.format(summary.nonCashSales())
                    + " | Refund " + MoneyUtil.format(summary.refunds())
                    + " | Keluar " + MoneyUtil.format(summary.expenses())
                    + " | Harus " + MoneyUtil.format(summary.expectedCash())
                    + " | Selisih " + MoneyUtil.format(summary.difference()));
        }, "Gagal memuat rekap sesi kas.");
    }

    public void openShift(String openingText, String notes) {
        run(() -> {
            CashSession session = context.cash().openShift(user, parseNonNegative(openingText, "Saldo awal"), notes);
            refreshSessions();
            selectSession(session);
            status.set("Sesi kas " + session.sessionNo() + " dibuka");
        }, "Gagal membuka sesi kas.");
    }

    public void closeShift(String actualText, String notes) {
        run(() -> {
            CashSession selected = sessions.stream()
                    .filter(session -> "open".equals(session.status()))
                    .findFirst().orElseThrow(() -> new IllegalStateException("Tidak ada sesi kas aktif."));
            CashSession closed = context.cash().closeShift(user, selected.id(),
                    parseNonNegative(actualText, "Saldo akhir"), notes);
            refreshSessions();
            selectSession(closed);
            status.set("Sesi kas " + closed.sessionNo() + " ditutup");
        }, "Gagal menutup sesi kas.");
    }

    public void recordMovement(String type, String amountText, String description) {
        run(() -> {
            context.cash().recordMovement(user, type, parse(amountText, "Nominal"), description);
            CashSession active = context.cash().activeShift(user).orElse(null);
            if (active != null) {
                selectSession(active);
            }
            status.set("Pergerakan kas dicatat");
        }, "Gagal mencatat pergerakan kas.");
    }

    public void createExpense(String category, String description, String amountText,
                              String dateText, String paymentMethod, String referenceNo,
                              boolean attachToShift) {
        run(() -> {
            long id = context.expenses().create(user, category, description,
                    parse(amountText, "Nominal"), dateText, paymentMethod, referenceNo,
                    attachToShift);
            expenses.setAll(context.expenses().list(user, "", ""));
            CashSession active = context.cash().activeShift(user).orElse(null);
            if (active != null) {
                selectSession(active);
            }
            status.set("Pengeluaran #" + id + " tersimpan");
        }, "Gagal menyimpan pengeluaran.");
    }

    public void setExpenseFilter(String fromDate, String toDate) {
        run(() -> {
            expenses.setAll(context.expenses().list(user, fromDate, toDate));
            status.set("Pengeluaran difilter untuk " + fromDate + " s/d " + toDate);
        }, "Gagal memfilter pengeluaran.");
    }

    public void calculateReport(String fromDate, String toDate) {
        run(() -> {
            if (canProfit.get()) {
                showProfit(fromDate, toDate);
            }
            cashFlow.setAll(context.finance().cashFlow(user, fromDate, toDate));
            status.set("Laporan dihitung untuk " + fromDate + " s/d " + toDate);
        }, "Gagal menghitung laporan.");
    }

    private void showProfit(String fromDate, String toDate) {
        ProfitReport report = context.finance().profit(user, fromDate, toDate);
        profitText.set(report.label() + " | Penjualan " + MoneyUtil.format(report.revenue())
                + " | Refund " + MoneyUtil.format(report.refunds())
                + " | HPP " + MoneyUtil.format(report.cogs())
                + " | Laba kotor " + MoneyUtil.format(report.grossProfit())
                + " | Biaya operasional " + MoneyUtil.format(report.operatingExpense())
                + " | Laba bersih " + MoneyUtil.format(report.netProfit())
                + " | Transaksi " + report.transactionCount());
    }

    private void refreshSessions() {
        sessions.setAll(context.cash().shifts(user));
    }

    private static long parse(String text, String field) {
        long value = ValidationUtil.parseLong(text, field);
        if (value <= 0) {
            throw new IllegalArgumentException(field + " harus lebih dari nol.");
        }
        return value;
    }

    private static long parseNonNegative(String text, String field) {
        return ValidationUtil.requireNonNegative(ValidationUtil.parseLong(text, field), field);
    }

    public ObservableList<CashSession> sessions() {
        return sessions;
    }

    public ObservableList<CashMovementRow> movements() {
        return movements;
    }

    public ObservableList<Expense> expenses() {
        return expenses;
    }

    public ObservableList<CashFlowRow> cashFlow() {
        return cashFlow;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty errorProperty() {
        return error;
    }

    public StringProperty summaryTextProperty() {
        return summaryText;
    }

    public StringProperty profitTextProperty() {
        return profitText;
    }

    public ObjectProperty<ShiftSummary> selectedSummaryProperty() {
        return selectedSummary;
    }

    public BooleanProperty canShiftProperty() {
        return canShift;
    }

    public BooleanProperty canViewCashProperty() {
        return canViewCash;
    }

    public BooleanProperty canExpenseProperty() {
        return canExpense;
    }

    public BooleanProperty canProfitProperty() {
        return canProfit;
    }

    public BooleanProperty canReportProperty() {
        return canReport;
    }

    private void run(Runnable action, String fallbackMessage) {
        try {
            action.run();
        } catch (RuntimeException e) {
            String message = e.getMessage();
            error.set(message == null || message.isBlank() ? fallbackMessage : message);
        }
    }
}
