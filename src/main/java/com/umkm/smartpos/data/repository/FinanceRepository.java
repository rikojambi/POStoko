package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.CashFlowRow;
import com.umkm.smartpos.domain.model.Expense;
import com.umkm.smartpos.domain.model.ProfitReport;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Data access laporan keuangan dari transaksi, retur, dan pengeluaran nyata. */
public final class FinanceRepository {

    private final DatabaseManager database;
    private final ExpenseRepository expenses;

    public FinanceRepository(DatabaseManager database, ExpenseRepository expenses) {
        this.database = database;
        this.expenses = expenses;
    }

    public ProfitReport profit(long outletId, String fromDate, String toDate, String label) {
        long revenue = 0;
        long cogs = 0;
        long count = 0;
        long refunds = 0;
        try (Connection c = database.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement("""
                    SELECT COALESCE(SUM(total_amount), 0), COALESCE(SUM(cost_amount), 0), COUNT(*)
                    FROM sales
                    WHERE outlet_id = ? AND status = 'completed' AND deleted_at IS NULL
                      AND date(created_at) >= ? AND date(created_at) <= ?
                    """)) {
                ps.setLong(1, outletId);
                ps.setString(2, fromDate);
                ps.setString(3, toDate);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        revenue = rs.getLong(1);
                        cogs = rs.getLong(2);
                        count = rs.getLong(3);
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement("""
                    SELECT COALESCE(SUM(sr.refund_amount), 0) FROM sale_returns sr
                    JOIN sales s ON s.id = sr.sale_id
                    WHERE s.outlet_id = ? AND sr.status = 'completed'
                      AND date(sr.created_at) >= ? AND date(sr.created_at) <= ?
                    """)) {
                ps.setLong(1, outletId);
                ps.setString(2, fromDate);
                ps.setString(3, toDate);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        refunds = rs.getLong(1);
                    }
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghitung laba rugi", e);
        }
        long operating = expenses.total(fromDate, toDate, outletId);
        long gross = revenue - refunds - cogs;
        return new ProfitReport(label, revenue, refunds, cogs, gross, operating,
                gross - operating, count);
    }

    public List<CashFlowRow> cashFlow(long outletId, String fromDate, String toDate) {
        Map<String, long[]> byDate = new LinkedHashMap<>();
        try (Connection c = database.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement("""
                    SELECT date(sp.paid_at) AS tanggal, SUM(sp.amount) AS jumlah
                    FROM sale_payments sp JOIN sales s ON s.id = sp.sale_id
                    WHERE s.outlet_id = ? AND s.status = 'completed' AND sp.method = 'cash'
                      AND date(sp.paid_at) >= ? AND date(sp.paid_at) <= ?
                    GROUP BY date(sp.paid_at)
                    """)) {
                ps.setLong(1, outletId);
                ps.setString(2, fromDate);
                ps.setString(3, toDate);
                accumulate(ps, byDate, 0);
            }
            try (PreparedStatement ps = c.prepareStatement("""
                    SELECT date(sr.created_at) AS tanggal, SUM(sr.refund_amount) AS jumlah
                    FROM sale_returns sr JOIN sales s ON s.id = sr.sale_id
                    WHERE s.outlet_id = ? AND sr.status = 'completed'
                      AND date(sr.created_at) >= ? AND date(sr.created_at) <= ?
                    GROUP BY date(sr.created_at)
                    """)) {
                ps.setLong(1, outletId);
                ps.setString(2, fromDate);
                ps.setString(3, toDate);
                accumulate(ps, byDate, 1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghitung arus kas", e);
        }
        for (Expense expense : expenses.findAll(outletId, fromDate, toDate)) {
            String date = expense.expenseDate() == null ? "" : expense.expenseDate().substring(0, 10);
            long[] values = byDate.computeIfAbsent(date, key -> new long[2]);
            values[1] += expense.amount();
        }
        List<CashFlowRow> result = new ArrayList<>();
        byDate.entrySet().stream()
                .sorted(Comparator.comparing(Map.Entry::getKey))
                .forEach(entry -> {
                    long in = entry.getValue()[0];
                    long out = entry.getValue()[1];
                    result.add(new CashFlowRow(entry.getKey(), in, out, in - out));
                });
        return result;
    }

    private static void accumulate(PreparedStatement ps, Map<String, long[]> byDate, int index)
            throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String date = rs.getString("tanggal");
                if (date == null) {
                    continue;
                }
                long[] values = byDate.computeIfAbsent(date, key -> new long[2]);
                values[index] += rs.getLong("jumlah");
            }
        }
    }
}
