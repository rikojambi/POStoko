package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.TestDatabase;
import com.umkm.smartpos.business.auth.BCryptPasswordHasher;
import com.umkm.smartpos.domain.enums.PeriodFilter;
import com.umkm.smartpos.domain.model.DashboardSummary;
import com.umkm.smartpos.domain.model.Period;
import com.umkm.smartpos.util.DateTimeUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class DashboardRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void agregatBerasalDariDataTransaksi() throws Exception {
        try (TestDatabase test = new TestDatabase(tempDir)) {
            UserRepository users = new UserRepository(test.database());
            long cashierId = users.create("kasir", "Kasir", new BCryptPasswordHasher().hash("kasir123"), "kasir");
            long productId;
            try (Connection c = test.database().getConnection()) {
                productId = insertProduct(c);
                insertSale(c, cashierId, productId);
            }

            DashboardRepository repository = new DashboardRepository(test.database());
            LocalDate today = LocalDate.now();
            Period period = new Period(PeriodFilter.HARI_INI,
                    today.atStartOfDay(),
                    today.plusDays(1).atStartOfDay(),
                    today.minusDays(1).atStartOfDay(),
                    today.atStartOfDay(),
                    "Hari ini");

            DashboardSummary summary = repository.load(1, period);

            assertEquals(150_000L, summary.salesTotal());
            assertEquals(1L, summary.transactionCount());
            assertEquals(60_000L, summary.grossProfit());
            assertEquals(90_000L, summary.cogs());
            assertEquals(150_000L, summary.averageTransaction());
            assertEquals(1, summary.lowStockCount());
            assertEquals(1L, summary.productCount());
            assertEquals(2L, summary.stockQuantity());
            assertEquals(30_000L, summary.stockValue());
            assertFalse(summary.topProducts().isEmpty());
            assertEquals("Indomie Goreng", summary.topProducts().get(0).name());
            assertEquals(10L, summary.topProducts().get(0).quantity());
            assertEquals(1, summary.payments().size());
            assertEquals("Tunai", summary.payments().get(0).methodLabel());
            assertEquals(150_000L, summary.payments().get(0).amount());
            assertEquals(150_000L, summary.dailySales().get(6).value());
            assertEquals(12, summary.monthlySales().size());
            assertTrue(summary.recentActivity().isEmpty());
        }
    }

    @Test
    void periodeKosongMenghasilkanNol() throws Exception {
        try (TestDatabase test = new TestDatabase(tempDir)) {
            DashboardRepository repository = new DashboardRepository(test.database());
            LocalDate today = LocalDate.now();
            Period period = new Period(PeriodFilter.HARI_INI,
                    today.atStartOfDay(), today.plusDays(1).atStartOfDay(),
                    today.minusDays(1).atStartOfDay(), today.atStartOfDay(), "Hari ini");

            DashboardSummary summary = repository.load(1, period);

            assertEquals(0L, summary.salesTotal());
            assertEquals(0L, summary.transactionCount());
            assertEquals(0L, summary.averageTransaction());
            assertEquals(0L, summary.productCount());
            assertEquals(0L, summary.stockQuantity());
            assertEquals(0L, summary.stockValue());
            assertTrue(summary.payments().isEmpty());
            assertTrue(summary.topProducts().isEmpty());
            assertTrue(summary.recentActivity().isEmpty());
        }
    }

    private long insertProduct(Connection c) throws SQLException {
        String now = DateTimeUtil.isoNow();
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO products(outlet_id, sku, barcode, name, unit_id, purchase_price,
                                     selling_price, wholesale_price, stock_quantity, min_stock,
                                     is_active, created_at, updated_at)
                VALUES (1, 'SKU-1', '8990000000012', 'Indomie Goreng', 1, 9000, 15000, 14000,
                        2, 3, 1, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, now);
            ps.setString(2, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private void insertSale(Connection c, long cashierId, long productId) throws SQLException {
        String now = DateTimeUtil.isoNow();
        long saleId;
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO sales(outlet_id, invoice_no, cashier_id, subtotal, discount_amount,
                                  tax_amount, total_amount, cost_amount, profit_amount,
                                  status, idempotency_key, created_at, updated_at)
                VALUES (1, 'INV-TEST-001', ?, 150000, 0, 0, 150000, 90000, 60000,
                        'completed', 'idem-test-001', ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, cashierId);
            ps.setString(2, now);
            ps.setString(3, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                saleId = keys.getLong(1);
            }
        }
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO sale_items(sale_id, product_id, product_name_snapshot, sku_snapshot,
                                       quantity, unit_id, unit_price, subtotal, cost_amount, created_at)
                VALUES (?, ?, 'Indomie Goreng', 'SKU-1', 10, 1, 15000, 150000, 90000, ?)
                """)) {
            ps.setLong(1, saleId);
            ps.setLong(2, productId);
            ps.setString(3, now);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO sale_payments(sale_id, method, amount, paid_at, created_at)
                VALUES (?, 'cash', 150000, ?, ?)
                """)) {
            ps.setLong(1, saleId);
            ps.setString(2, now);
            ps.setString(3, now);
            ps.executeUpdate();
        }
    }
}
