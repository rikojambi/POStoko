package com.umkm.smartpos.business.pos;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.CustomerRepository;
import com.umkm.smartpos.data.repository.ProductRepository;
import com.umkm.smartpos.data.repository.SaleRepository;
import com.umkm.smartpos.data.repository.StockRepository;
import com.umkm.smartpos.domain.enums.PaymentMethod;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.CartItem;
import com.umkm.smartpos.domain.model.PaymentInput;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.ProductVariant;
import com.umkm.smartpos.domain.model.Sale;
import com.umkm.smartpos.domain.model.SaleDetail;
import com.umkm.smartpos.domain.model.SaleItem;
import com.umkm.smartpos.domain.model.SaleRequest;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.MoneyUtil;
import com.umkm.smartpos.util.ValidationUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Logika bisnis transaksi kasir. Seluruh penulisan terjadi dalam satu transaksi database. */
public final class SaleService {

    private final DatabaseManager database;
    private final SaleRepository sales;
    private final StockRepository stocks;
    private final ProductRepository products;
    private final CustomerRepository customers;
    private final AppSettingsRepository settings;
    private final PermissionService permissions;
    private final AuditService audit;
    private final Clock clock;
    private final long outletId;

    public SaleService(DatabaseManager database, SaleRepository sales, StockRepository stocks,
                       ProductRepository products, CustomerRepository customers,
                       AppSettingsRepository settings, PermissionService permissions,
                       AuditService audit, Clock clock, long outletId) {
        this.database = database;
        this.sales = sales;
        this.stocks = stocks;
        this.products = products;
        this.customers = customers;
        this.settings = settings;
        this.permissions = permissions;
        this.audit = audit;
        this.clock = clock;
        this.outletId = outletId;
    }

    public SaleDetail create(AuthenticatedUser user, SaleRequest request) {
        permissions.require(user, PermissionCode.POS_ACCESS);
        permissions.require(user, PermissionCode.SALE_CREATE);
        if (request == null) {
            throw new IllegalArgumentException("Data transaksi tidak boleh kosong.");
        }
        String idempotencyKey = ValidationUtil.requireText(request.idempotencyKey(), "Kunci transaksi", 80);
        if (sales.findByIdempotencyKey(idempotencyKey).isPresent()) {
            throw new IllegalStateException("Transaksi dengan kunci ini sudah diproses.");
        }

        Calculated calculated = calculate(user, request);
        boolean allowNegative = settings.getBoolean("allow_negative_stock", false);
        String invoiceFormat = settings.get("invoice_format", "INV/{yyyyMMdd}/{seq}");
        String cashierName = user.displayName();
        long actorId = user.user().id();

        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                if (sales.existsIdempotencyKey(c, idempotencyKey)) {
                    throw new IllegalStateException("Transaksi dengan kunci ini sudah diproses.");
                }
                validateShift(c, request.shiftId());
                String datePrefix = LocalDate.now(clock).format(DateTimeUtil.DISPLAY_DATE)
                        .replace("/", "");
                String invoiceNo = sales.nextInvoiceNo(c, datePrefix, invoiceFormat);
                String now = DateTimeUtil.iso(LocalDateTime.now(clock));
                Sale sale = new Sale(0, outletId, invoiceNo, request.customerId(), actorId,
                        request.shiftId(), calculated.subtotal, calculated.discountAmount,
                        calculated.taxAmount, calculated.roundingAmount, calculated.total,
                        calculated.cost, calculated.profit, "completed",
                        ValidationUtil.nullable(request.notes()), idempotencyKey, now, now);
                long saleId = sales.create(c, sale, calculated.items, request.payments());

                for (SaleItem item : calculated.items) {
                    stocks.move(c, outletId, null, item.productId(), item.variantId(),
                            null, null, -item.quantity(), "sale", "sale", saleId,
                            "Penjualan " + invoiceNo, actorId, allowNegative);
                }
                c.commit();
                audit.record(user, "SALE_CREATED", "pos", "SALE", String.valueOf(saleId),
                        Map.of("invoice", invoiceNo, "total", calculated.total,
                                "cashier", cashierName));
                return sales.findById(saleId).orElseThrow();
            } catch (Exception e) {
                c.rollback();
                if (isDuplicate(e)) {
                    throw new IllegalStateException("Transaksi dengan kunci ini sudah diproses.", e);
                }
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal menyimpan transaksi", e);
            } finally {
                c.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuka koneksi database", e);
        }
    }

    public SaleDetail find(AuthenticatedUser user, long saleId) {
        permissions.require(user, PermissionCode.POS_ACCESS);
        return sales.findById(saleId)
                .orElseThrow(() -> new IllegalArgumentException("Transaksi tidak ditemukan."));
    }

    public List<SaleDetail> history(AuthenticatedUser user, String search) {
        permissions.require(user, PermissionCode.POS_ACCESS);
        return sales.findRecent(outletId, search, 200);
    }

    public double defaultTaxRate() {
        String raw = settings.get("tax_rate", "0");
        try {
            double value = Double.parseDouble(raw.replace(',', '.'));
            return value >= 0 && value <= 100 ? value : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private Calculated calculate(AuthenticatedUser user, SaleRequest request) {
        if (request.items() == null || request.items().isEmpty()) {
            throw new IllegalArgumentException("Keranjang masih kosong.");
        }
        List<SaleItem> items = new ArrayList<>();
        long subtotal = 0;
        long cost = 0;
        for (CartItem item : request.items()) {
            if (item == null || item.quantity() <= 0) {
                throw new IllegalArgumentException("Jumlah tiap item harus lebih dari nol.");
            }
            Product product = products.findById(item.productId())
                    .orElseThrow(() -> new IllegalArgumentException("Produk tidak ditemukan."));
            if (product.outletId() != outletId || !product.active()) {
                throw new IllegalArgumentException("Produk tidak tersedia untuk outlet ini.");
            }
            Long variantId = null;
            String name = product.name();
            String sku = product.sku();
            long price = product.sellingPrice();
            long itemCost = product.purchasePrice();
            if (item.variantId() != null) {
                ProductVariant variant = products.findVariants(product.id(), true).stream()
                        .filter(value -> value.id() == item.variantId() && value.active())
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Varian produk tidak tersedia."));
                variantId = variant.id();
                name = product.name() + " — " + variant.name();
                sku = variant.sku() == null || variant.sku().isBlank() ? product.sku() : variant.sku();
                price = variant.sellingPrice();
                itemCost = variant.purchasePrice();
            }
            long discount = ValidationUtil.requireNonNegative(item.discountAmount(), "Diskon item");
            long gross = Math.multiplyExact(price, item.quantity());
            if (discount > gross) {
                throw new IllegalArgumentException("Diskon item melebihi harga barang.");
            }
            long lineSubtotal = gross - discount;
            subtotal = Math.addExact(subtotal, lineSubtotal);
            cost = Math.addExact(cost, Math.multiplyExact(itemCost, item.quantity()));
            items.add(new SaleItem(0, 0, product.id(), variantId, name, sku, item.quantity(),
                    product.unitId(), price, discount, 0, lineSubtotal,
                    Math.multiplyExact(itemCost, item.quantity()), DateTimeUtil.isoNow()));
        }

        long globalDiscount = ValidationUtil.requireNonNegative(request.discountAmount(), "Diskon");
        if (globalDiscount > subtotal) {
            throw new IllegalArgumentException("Diskon melebihi subtotal.");
        }
        double taxRate = ValidationUtil.requireNonNegative(request.taxRate(), "Pajak");
        if (taxRate > 100) {
            throw new IllegalArgumentException("Pajak maksimal 100%.");
        }
        long taxAmount = MoneyUtil.percentOf(subtotal - globalDiscount, taxRate);
        long rounding = request.roundingAmount();
        if (Math.abs(rounding) > 10_000) {
            throw new IllegalArgumentException("Pembulatan maksimal Rp 10.000.");
        }
        long total = Math.addExact(Math.subtractExact(subtotal, globalDiscount), taxAmount);
        total = Math.addExact(total, rounding);
        if (total <= 0) {
            throw new IllegalArgumentException("Total transaksi harus lebih dari nol.");
        }

        distributeTax(items, subtotal, taxAmount);

        if (request.payments() == null || request.payments().isEmpty()) {
            throw new IllegalArgumentException("Minimal satu metode pembayaran wajib diisi.");
        }
        long paid = 0;
        for (PaymentInput payment : request.payments()) {
            if (payment == null || !isKnownMethod(payment.method())) {
                throw new IllegalArgumentException("Metode pembayaran tidak dikenal.");
            }
            long amount = ValidationUtil.requirePositive(payment.amount(), "Nominal pembayaran");
            paid = Math.addExact(paid, amount);
        }
        if (paid != total) {
            throw new IllegalArgumentException("Total pembayaran harus sama dengan total transaksi ("
                    + MoneyUtil.format(total) + ").");
        }
        if (request.customerId() != null) {
            customers.findById(request.customerId())
                    .orElseThrow(() -> new IllegalArgumentException("Pelanggan tidak ditemukan."));
        }
        long profit = total - cost;
        return new Calculated(items, subtotal, globalDiscount, taxAmount, rounding, total, cost, profit);
    }

    private void distributeTax(List<SaleItem> items, long subtotal, long taxAmount) {
        if (taxAmount == 0 || subtotal == 0) {
            return;
        }
        long allocated = 0;
        for (int index = 0; index < items.size(); index++) {
            SaleItem item = items.get(index);
            long share;
            if (index == items.size() - 1) {
                share = taxAmount - allocated;
            } else {
                share = BigDecimal.valueOf(taxAmount)
                        .multiply(BigDecimal.valueOf(item.subtotal()))
                        .divide(BigDecimal.valueOf(subtotal), 0, RoundingMode.HALF_UP)
                        .longValueExact();
            }
            allocated += share;
            items.set(index, new SaleItem(item.id(), item.saleId(), item.productId(),
                    item.variantId(), item.productNameSnapshot(), item.skuSnapshot(),
                    item.quantity(), item.unitId(), item.unitPrice(), item.discountAmount(),
                    share, item.subtotal(), item.costAmount(), item.createdAt()));
        }
    }

    private void validateShift(Connection c, Long shiftId) throws SQLException {
        if (shiftId == null) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT 1 FROM cash_sessions WHERE id = ? AND outlet_id = ? AND status = 'open'
                """)) {
            ps.setLong(1, shiftId);
            ps.setLong(2, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Sesi kasir tidak aktif untuk outlet ini.");
                }
            }
        }
    }

    private boolean isKnownMethod(String code) {
        if (code == null) {
            return false;
        }
        for (PaymentMethod method : PaymentMethod.values()) {
            if (method.code().equalsIgnoreCase(code.trim().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private boolean isDuplicate(Exception e) {
        Throwable current = e;
        while (current != null) {
            if (current instanceof SQLIntegrityConstraintViolationException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private record Calculated(List<SaleItem> items, long subtotal, long discountAmount,
                              long taxAmount, long roundingAmount, long total, long cost,
                              long profit) {
    }
}
