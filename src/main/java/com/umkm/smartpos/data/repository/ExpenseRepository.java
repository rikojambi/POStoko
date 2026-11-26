package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.Expense;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** Data access pengeluaran operasional. */
public final class ExpenseRepository {

    private final DatabaseManager database;

    public ExpenseRepository(DatabaseManager database) {
        this.database = database;
    }

    public long create(Expense expense) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     INSERT INTO expenses(outlet_id, category, description, amount, expense_date,
                                          payment_method, reference_no, created_by, created_at)
                     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                     """, Statement.RETURN_GENERATED_KEYS)) {
            int index = 1;
            ps.setLong(index++, expense.outletId());
            ps.setString(index++, expense.category());
            ps.setString(index++, expense.description());
            ps.setLong(index++, expense.amount());
            ps.setString(index++, expense.expenseDate());
            ps.setString(index++, expense.paymentMethod());
            ps.setString(index++, expense.referenceNo());
            if (expense.createdBy() == null) {
                ps.setNull(index++, Types.INTEGER);
            } else {
                ps.setLong(index++, expense.createdBy());
            }
            ps.setString(index, expense.createdAt());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key pengeluaran tidak tersedia");
                }
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menyimpan pengeluaran", e);
        }
    }

    public List<Expense> findAll(long outletId, String fromDate, String toDate) {
        StringBuilder sql = new StringBuilder("""
                SELECT id, outlet_id, category, description, amount, expense_date, payment_method,
                       reference_no, created_by, created_at
                FROM expenses WHERE outlet_id = ? AND deleted_at IS NULL
                """);
        if (fromDate != null && !fromDate.isBlank()) {
            sql.append(" AND expense_date >= ?");
        }
        if (toDate != null && !toDate.isBlank()) {
            sql.append(" AND expense_date <= ?");
        }
        sql.append(" ORDER BY expense_date DESC, id DESC LIMIT 500");
        List<Expense> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int index = 1;
            ps.setLong(index++, outletId);
            if (fromDate != null && !fromDate.isBlank()) {
                ps.setString(index++, fromDate.trim());
            }
            if (toDate != null && !toDate.isBlank()) {
                ps.setString(index, toDate.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new Expense(
                            rs.getLong("id"), rs.getLong("outlet_id"), rs.getString("category"),
                            rs.getString("description"), rs.getLong("amount"),
                            rs.getString("expense_date"), rs.getString("payment_method"),
                            rs.getString("reference_no"), nullableLong(rs, "created_by"),
                            rs.getString("created_at")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca daftar pengeluaran", e);
        }
    }

    public long total(String fromDate, String toDate, long outletId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT COALESCE(SUM(amount), 0) FROM expenses
                     WHERE outlet_id = ? AND deleted_at IS NULL AND expense_date >= ?
                       AND expense_date <= ?
                     """)) {
            ps.setLong(1, outletId);
            ps.setString(2, fromDate);
            ps.setString(3, toDate);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghitung total pengeluaran", e);
        }
    }

    private static Long nullableLong(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).longValue();
    }
}
