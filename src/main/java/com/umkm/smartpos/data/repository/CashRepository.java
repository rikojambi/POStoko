package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.CashMovementRow;
import com.umkm.smartpos.domain.model.CashSession;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Data access sesi kas dan pergerakan kas. */
public final class CashRepository {

    private final DatabaseManager database;

    public CashRepository(DatabaseManager database) {
        this.database = database;
    }

    public long open(Connection c, CashSession session) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO cash_sessions(outlet_id, cashier_id, session_no, opened_at, opening_cash,
                                          status, notes, created_at)
                VALUES (?, ?, ?, ?, ?, 'open', ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            int index = 1;
            ps.setLong(index++, session.outletId());
            ps.setLong(index++, session.cashierId());
            ps.setString(index++, session.sessionNo());
            ps.setString(index++, session.openedAt());
            ps.setLong(index++, session.openingCash());
            ps.setString(index++, session.notes());
            ps.setString(index, session.createdAt());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key sesi kas tidak tersedia");
                }
                return keys.getLong(1);
            }
        }
    }

    public void close(Connection c, long sessionId, long expected, long actual, long difference,
                      String closedAt, String notes) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE cash_sessions SET expected_cash = ?, actual_cash = ?, difference_amount = ?,
                                         closed_at = ?, status = 'closed', notes = ?
                WHERE id = ? AND status = 'open'
                """)) {
            int index = 1;
            ps.setLong(index++, expected);
            ps.setLong(index++, actual);
            ps.setLong(index++, difference);
            ps.setString(index++, closedAt);
            ps.setString(index++, notes);
            ps.setLong(index, sessionId);
            if (ps.executeUpdate() == 0) {
                throw new IllegalStateException("Sesi kas sudah ditutup atau tidak ditemukan.");
            }
        }
    }

    public String nextSessionNo(Connection c, String datePrefix) throws SQLException {
        String prefix = "SHIFT/" + datePrefix + "/";
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(MAX(CAST(substr(session_no, ?) AS INTEGER)), 0) + 1
                FROM cash_sessions WHERE session_no LIKE ?
                """)) {
            ps.setInt(1, prefix.length() + 1);
            ps.setString(2, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                return prefix + String.format("%04d", rs.next() ? rs.getLong(1) : 1);
            }
        }
    }

    public Optional<CashSession> findOpen(long outletId, long cashierId) {
        return findOne("""
                SELECT id, outlet_id, cashier_id, session_no, opened_at, closed_at, opening_cash,
                       expected_cash, actual_cash, difference_amount, status, notes, created_at
                FROM cash_sessions WHERE outlet_id = ? AND cashier_id = ? AND status = 'open'
                ORDER BY opened_at DESC, id DESC LIMIT 1
                """, outletId, cashierId);
    }

    public Optional<CashSession> findOpen(long outletId) {
        return findOne("""
                SELECT id, outlet_id, cashier_id, session_no, opened_at, closed_at, opening_cash,
                       expected_cash, actual_cash, difference_amount, status, notes, created_at
                FROM cash_sessions WHERE outlet_id = ? AND status = 'open'
                ORDER BY opened_at DESC, id DESC LIMIT 1
                """, outletId);
    }

    public Optional<CashSession> findById(long id) {
        return findOne("""
                SELECT id, outlet_id, cashier_id, session_no, opened_at, closed_at, opening_cash,
                       expected_cash, actual_cash, difference_amount, status, notes, created_at
                FROM cash_sessions WHERE id = ?
                """, id);
    }

    private Optional<CashSession> findOne(String sql, Object... parameters) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                ps.setObject(index + 1, parameters[index]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca sesi kas", e);
        }
    }

    public List<CashSession> sessions(long outletId, int limit) {
        List<CashSession> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT id, outlet_id, cashier_id, session_no, opened_at, closed_at, opening_cash,
                            expected_cash, actual_cash, difference_amount, status, notes, created_at
                     FROM cash_sessions WHERE outlet_id = ?
                     ORDER BY opened_at DESC, id DESC LIMIT ?
                     """)) {
            ps.setLong(1, outletId);
            ps.setInt(2, Math.max(1, Math.min(limit, 500)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca daftar sesi kas", e);
        }
    }

    public void addMovement(Connection c, long sessionId, long outletId, String type, long amount,
                            String referenceType, Long referenceId, String description,
                            long performedBy) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO cash_movements(session_id, outlet_id, type, amount, reference_type,
                                           reference_id, description, performed_by, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            int index = 1;
            ps.setLong(index++, sessionId);
            ps.setLong(index++, outletId);
            ps.setString(index++, type);
            ps.setLong(index++, amount);
            ps.setString(index++, referenceType);
            setNullableLong(ps, index++, referenceId);
            ps.setString(index++, description);
            setNullableLong(ps, index++, performedBy > 0 ? Long.valueOf(performedBy) : null);
            ps.setString(index, DateTimeUtil.isoNow());
            ps.executeUpdate();
        }
    }

    public List<CashMovementRow> movements(long sessionId) {
        List<CashMovementRow> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT id, session_id, outlet_id, type, amount, reference_type, reference_id,
                            description, performed_by, created_at
                     FROM cash_movements WHERE session_id = ? ORDER BY id
                     """)) {
            ps.setLong(1, sessionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new CashMovementRow(
                            rs.getLong("id"), rs.getLong("session_id"), rs.getLong("outlet_id"),
                            rs.getString("type"), rs.getLong("amount"),
                            rs.getString("reference_type"), nullableLong(rs, "reference_id"),
                            rs.getString("description"), nullableLong(rs, "performed_by"),
                            rs.getString("created_at")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca pergerakan kas", e);
        }
    }

    /** Mencatat refund ke sesi kas asal transaksi bila transaksi memiliki shift. */
    public void addRefundForSale(Connection c, long outletId, long saleId, long returnId,
                                 long amount, long actorId) throws SQLException {
        if (amount <= 0) {
            return;
        }
        Long sessionId;
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT shift_id FROM sales WHERE id = ? AND outlet_id = ?")) {
            ps.setLong(1, saleId);
            ps.setLong(2, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                sessionId = rs.next() ? nullableLong(rs, "shift_id") : null;
            }
        }
        if (sessionId != null) {
            addMovement(c, sessionId, outletId, "refund", amount, "return", returnId,
                    "Refund retur #" + returnId, actorId);
        }
    }

    public long cashSales(Connection c, long sessionId) throws SQLException {
        return sumByPayment(c, sessionId, "cash");
    }

    public long nonCashSales(Connection c, long sessionId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(SUM(sp.amount), 0) FROM sale_payments sp
                JOIN sales s ON s.id = sp.sale_id
                WHERE s.shift_id = ? AND s.status = 'completed' AND sp.method <> 'cash'
                """)) {
            ps.setLong(1, sessionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    private long sumByPayment(Connection c, long sessionId, String method) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(SUM(sp.amount), 0) FROM sale_payments sp
                JOIN sales s ON s.id = sp.sale_id
                WHERE s.shift_id = ? AND s.status = 'completed' AND sp.method = ?
                """)) {
            ps.setLong(1, sessionId);
            ps.setString(2, method);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    public long refunds(Connection c, long sessionId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(SUM(sr.refund_amount), 0) FROM sale_returns sr
                JOIN sales s ON s.id = sr.sale_id
                WHERE s.shift_id = ? AND sr.status = 'completed'
                """)) {
            ps.setLong(1, sessionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    public long expenseOut(Connection c, long sessionId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(SUM(amount), 0) FROM cash_movements
                WHERE session_id = ? AND type IN ('expense', 'out', 'withdrawal')
                """)) {
            ps.setLong(1, sessionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    private static CashSession map(ResultSet rs) throws SQLException {
        return new CashSession(
                rs.getLong("id"), rs.getLong("outlet_id"), rs.getLong("cashier_id"),
                rs.getString("session_no"), rs.getString("opened_at"), rs.getString("closed_at"),
                rs.getLong("opening_cash"), nullableLong(rs, "expected_cash"),
                nullableLong(rs, "actual_cash"), nullableLong(rs, "difference_amount"),
                rs.getString("status"), rs.getString("notes"), rs.getString("created_at"));
    }

    private static Long nullableLong(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).longValue();
    }

    private static void setNullableLong(PreparedStatement ps, int index, Long value)
            throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setLong(index, value);
        }
    }
}
