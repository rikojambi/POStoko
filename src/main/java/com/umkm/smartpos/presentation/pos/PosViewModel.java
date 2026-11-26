package com.umkm.smartpos.presentation.pos;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.enums.PaymentMethod;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.CartItem;
import com.umkm.smartpos.domain.model.PaymentInput;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.ProductVariant;
import com.umkm.smartpos.domain.model.SaleDetail;
import com.umkm.smartpos.domain.model.SaleHold;
import com.umkm.smartpos.domain.model.SaleRequest;
import com.umkm.smartpos.util.MoneyUtil;
import com.umkm.smartpos.util.ValidationUtil;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.LongProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** State layar kasir: produk, keranjang, pembayaran, dan akses hak pengguna. */
public final class PosViewModel {

    private final AppContext context;
    private final ObservableList<Product> products = FXCollections.observableArrayList();
    private final FilteredList<Product> filteredProducts = new FilteredList<>(products);
    private final ObservableList<ProductVariant> variants = FXCollections.observableArrayList();
    private final ObservableList<CartItem> cart = FXCollections.observableArrayList();
    private final ObservableList<PaymentInput> payments = FXCollections.observableArrayList();

    private final StringProperty search = new SimpleStringProperty();
    private final StringProperty quantityText = new SimpleStringProperty("1");
    private final StringProperty discountText = new SimpleStringProperty("0");
    private final StringProperty roundingText = new SimpleStringProperty("0");
    private final StringProperty notes = new SimpleStringProperty();
    private final StringProperty status = new SimpleStringProperty();
    private final StringProperty error = new SimpleStringProperty();
    private final ObjectProperty<Product> selectedProduct = new SimpleObjectProperty<>();
    private final ObjectProperty<ProductVariant> selectedVariant = new SimpleObjectProperty<>();
    private final BooleanProperty canCreate = new SimpleBooleanProperty(false);
    private final BooleanProperty canPrint = new SimpleBooleanProperty(false);
    private final LongProperty subtotal = new SimpleLongProperty();
    private final LongProperty discount = new SimpleLongProperty();
    private final LongProperty tax = new SimpleLongProperty();
    private final LongProperty total = new SimpleLongProperty();
    private final LongProperty paid = new SimpleLongProperty();
    private final LongProperty remaining = new SimpleLongProperty();

    public PosViewModel(AppContext context) {
        this.context = context;
        refresh();
        recalculate();
    }

    public void refresh() {
        AuthenticatedUser user = context.session().user();
        canCreate.set(context.permissions().has(user, PermissionCode.SALE_CREATE)
                && context.permissions().has(user, PermissionCode.POS_ACCESS));
        canPrint.set(context.permissions().has(user, PermissionCode.SALE_RECEIPT_PRINT));
        error.set("");
        try {
            products.setAll(context.products().list(user, "", false));
            applyFilter();
            status.set(products.size() + " produk siap dijual");
        } catch (RuntimeException e) {
            error.set(e.getMessage() == null ? "Gagal memuat produk." : e.getMessage());
            status.set("");
        }
    }

    public void selectProduct(Product product) {
        selectedProduct.set(product);
        selectedVariant.set(null);
        variants.setAll(product == null ? List.of()
                : context.products().variants(context.session().user(), product.id()));
    }

    public void applyFilter() {
        String needle = ValidationUtil.clean(search.get()).toLowerCase(Locale.ROOT);
        filteredProducts.setPredicate(product -> needle.isEmpty()
                || contains(product.name(), needle)
                || contains(product.sku(), needle)
                || contains(product.barcode(), needle));
    }

    public void addSelectedProduct() {
        try {
            Product product = selectedProduct.get() != null ? selectedProduct.get() : filteredProducts.stream().findFirst().orElse(null);
            if (product == null) {
                throw new IllegalArgumentException("Pilih produk terlebih dahulu.");
            }
            long quantity = ValidationUtil.requirePositive(
                    ValidationUtil.parseLong(quantityText.get(), "Jumlah"), "Jumlah");
            ProductVariant variant = selectedVariant.get();
            long price = variant == null ? product.sellingPrice() : variant.sellingPrice();
            long cost = variant == null ? product.purchasePrice() : variant.purchasePrice();
            String name = variant == null ? product.name() : product.name() + " — " + variant.name();
            String sku = variant == null || variant.sku() == null || variant.sku().isBlank()
                    ? product.sku() : variant.sku();
            Long variantId = variant == null ? null : variant.id();
            CartItem existing = cart.stream()
                    .filter(item -> item.productId() == product.id() && equal(item.variantId(), variantId))
                    .findFirst().orElse(null);
            if (existing != null) {
                cart.set(cart.indexOf(existing), new CartItem(product.id(), variantId, name, sku,
                        product.unitId(), price, existing.quantity() + quantity,
                        existing.discountAmount(), cost));
            } else {
                cart.add(new CartItem(product.id(), variantId, name, sku, product.unitId(),
                        price, quantity, 0, cost));
            }
            error.set("");
            status.set(name + " ditambahkan ke keranjang");
            recalculate();
        } catch (RuntimeException e) {
            error.set(message(e));
        }
    }

    public void removeCartItem(CartItem item) {
        if (item != null && cart.remove(item)) {
            status.set("Item dihapus dari keranjang");
            recalculate();
        }
    }

    public void clearCart() {
        cart.clear();
        payments.clear();
        notes.set("");
        recalculate();
        status.set("Keranjang dikosongkan");
    }

    public void addPayment(String method, long amount, String reference) {
        try {
            if (!isKnownMethod(method)) {
                throw new IllegalArgumentException("Metode pembayaran tidak dikenal.");
            }
            ValidationUtil.requirePositive(amount, "Nominal pembayaran");
            payments.add(new PaymentInput(method.toLowerCase(Locale.ROOT), amount,
                    ValidationUtil.nullable(reference)));
            error.set("");
            recalculate();
            status.set("Pembayaran " + PaymentMethod.labelOf(method) + " ditambahkan");
        } catch (RuntimeException e) {
            error.set(message(e));
        }
    }

    public void payExact() {
        payments.clear();
        if (total.get() > 0) {
            payments.add(new PaymentInput("cash", total.get(), null));
        }
        recalculate();
        status.set("Pembayaran tunai pas ditambahkan");
    }

    public void removePayment(PaymentInput payment) {
        if (payment != null && payments.remove(payment)) {
            recalculate();
        }
    }

    public SaleDetail checkout() {
        try {
            Long shiftId = context.cash().activeShift(context.session().user())
                    .map(session -> session.id()).orElse(null);
            SaleRequest request = new SaleRequest(null, shiftId, new ArrayList<>(cart),
                    new ArrayList<>(payments), ValidationUtil.parseLong(discountText.get(), "Diskon"),
                    context.sales().defaultTaxRate(),
                    ValidationUtil.parseLong(roundingText.get(), "Pembulatan"),
                    notes.get(), UUID.randomUUID().toString());
            SaleDetail detail = context.sales().create(context.session().user(), request);
            cart.clear();
            payments.clear();
            notes.set("");
            quantityText.set("1");
            discountText.set("0");
            roundingText.set("0");
            recalculate();
            error.set("");
            status.set("Transaksi " + detail.sale().invoiceNo() + " tersimpan");
            return detail;
        } catch (RuntimeException e) {
            error.set(message(e));
            status.set("");
            return null;
        }
    }

    public SaleHold hold() {
        try {
            SaleRequest request = new SaleRequest(null, null, new ArrayList<>(cart), List.of(),
                    ValidationUtil.parseLong(discountText.get(), "Diskon"),
                    context.sales().defaultTaxRate(),
                    ValidationUtil.parseLong(roundingText.get(), "Pembulatan"),
                    notes.get(), UUID.randomUUID().toString());
            SaleHold hold = context.saleHolds().hold(context.session().user(), request);
            cart.clear();
            payments.clear();
            recalculate();
            error.set("");
            status.set("Keranjang ditunda sebagai " + hold.holdNo());
            return hold;
        } catch (RuntimeException e) {
            error.set(message(e));
            return null;
        }
    }

    public List<SaleHold> holds() {
        try {
            return context.saleHolds().holds(context.session().user());
        } catch (RuntimeException e) {
            error.set(message(e));
            return List.of();
        }
    }

    public boolean resume(long holdId) {
        try {
            SaleRequest cartHold = context.saleHolds().resume(context.session().user(), holdId);
            cart.setAll(cartHold.items());
            discountText.set(String.valueOf(cartHold.discountAmount()));
            roundingText.set(String.valueOf(cartHold.roundingAmount()));
            notes.set(cartHold.notes() == null ? "" : cartHold.notes());
            payments.clear();
            recalculate();
            status.set("Keranjang tertunda dilanjutkan");
            error.set("");
            return true;
        } catch (RuntimeException e) {
            error.set(message(e));
            return false;
        }
    }

    public void cancelHold(long holdId) {
        try {
            context.saleHolds().cancel(context.session().user(), holdId);
            status.set("Keranjang tertunda dibatalkan");
        } catch (RuntimeException e) {
            error.set(message(e));
        }
    }

    public void recalculate() {
        long sub = 0;
        long itemDiscount = 0;
        long cost = 0;
        for (CartItem item : cart) {
            sub += item.unitPrice() * item.quantity();
            itemDiscount += item.discountAmount();
            cost += item.costAmount() * item.quantity();
        }
        long globalDiscount = parseSafe(discountText.get());
        long taxable = Math.max(0, sub - itemDiscount - globalDiscount);
        long taxAmount = MoneyUtil.percentOf(taxable, context.sales().defaultTaxRate());
        long grandTotal = taxable + taxAmount + parseSafe(roundingText.get());
        long paidAmount = 0;
        for (PaymentInput payment : payments) {
            paidAmount += payment.amount();
        }
        subtotal.set(sub - itemDiscount);
        discount.set(globalDiscount);
        tax.set(taxAmount);
        total.set(Math.max(0, grandTotal));
        paid.set(paidAmount);
        remaining.set(paidAmount - total.get());
    }

    public ObservableList<Product> products() {
        return products;
    }

    public FilteredList<Product> filteredProducts() {
        return filteredProducts;
    }

    public ObservableList<ProductVariant> variants() {
        return variants;
    }

    public ObservableList<CartItem> cart() {
        return cart;
    }

    public ObservableList<PaymentInput> payments() {
        return payments;
    }

    public StringProperty searchProperty() {
        return search;
    }

    public StringProperty quantityTextProperty() {
        return quantityText;
    }

    public StringProperty discountTextProperty() {
        return discountText;
    }

    public StringProperty roundingTextProperty() {
        return roundingText;
    }

    public StringProperty notesProperty() {
        return notes;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty errorProperty() {
        return error;
    }

    public ObjectProperty<Product> selectedProductProperty() {
        return selectedProduct;
    }

    public ObjectProperty<ProductVariant> selectedVariantProperty() {
        return selectedVariant;
    }

    public BooleanProperty canCreateProperty() {
        return canCreate;
    }

    public BooleanProperty canPrintProperty() {
        return canPrint;
    }

    public LongProperty subtotalProperty() {
        return subtotal;
    }

    public LongProperty discountProperty() {
        return discount;
    }

    public LongProperty taxProperty() {
        return tax;
    }

    public LongProperty totalProperty() {
        return total;
    }

    public LongProperty paidProperty() {
        return paid;
    }

    public LongProperty remainingProperty() {
        return remaining;
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static boolean isKnownMethod(String method) {
        if (method == null) {
            return false;
        }
        for (PaymentMethod value : PaymentMethod.values()) {
            if (value.code().equalsIgnoreCase(method.trim())) {
                return true;
            }
        }
        return false;
    }

    private static boolean equal(Long left, Long right) {
        return left == null ? right == null : left.equals(right);
    }

    private static long parseSafe(String text) {
        try {
            return ValidationUtil.parseLong(text, "Nilai");
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static String message(RuntimeException e) {
        return e.getMessage() == null ? "Terjadi kesalahan." : e.getMessage();
    }
}
