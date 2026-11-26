package com.umkm.smartpos.business.master;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.data.repository.CategoryRepository;
import com.umkm.smartpos.data.repository.ProductRepository;
import com.umkm.smartpos.data.repository.UnitRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.Category;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.ProductVariant;
import com.umkm.smartpos.domain.model.Unit;
import com.umkm.smartpos.util.ValidationUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Logika bisnis produk dan varian. Perubahan produk + varian dilakukan dalam satu transaksi. */
public final class ProductService {

    private final DatabaseManager database;
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final UnitRepository units;
    private final PermissionService permissions;
    private final AuditService audit;
    private final long outletId;

    public ProductService(DatabaseManager database, ProductRepository products,
                          CategoryRepository categories, UnitRepository units,
                          PermissionService permissions, AuditService audit, long outletId) {
        this.database = database;
        this.products = products;
        this.categories = categories;
        this.units = units;
        this.permissions = permissions;
        this.audit = audit;
        this.outletId = outletId;
    }

    public List<Product> list(AuthenticatedUser user, String search, boolean includeInactive) {
        permissions.require(user, PermissionCode.PRODUCT_VIEW);
        return products.findAll(outletId, search, includeInactive);
    }

    public Product find(AuthenticatedUser user, long id) {
        permissions.require(user, PermissionCode.PRODUCT_VIEW);
        return products.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Produk tidak ditemukan."));
    }

    public List<ProductVariant> variants(AuthenticatedUser user, long productId) {
        permissions.require(user, PermissionCode.PRODUCT_VIEW);
        if (productId == 0) {
            return List.of();
        }
        return products.findVariants(productId, true);
    }

    public Product save(AuthenticatedUser user, Product product, List<ProductVariant> variants) {
        boolean isNew = product.id() == 0;
        permissions.require(user, isNew ? PermissionCode.PRODUCT_CREATE : PermissionCode.PRODUCT_EDIT);
        Product normalized = validate(user, product);
        List<ProductVariant> normalizedVariants = validateVariants(
                variants == null ? List.of() : variants, normalized.id(), isNew ? Set.of() : existingVariantIds(normalized.id()));
        long actorId = user.user().id();

        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                long id;
                if (isNew) {
                    id = products.create(c, normalized, actorId);
                } else {
                    products.update(c, normalized, actorId);
                    id = normalized.id();
                }
                for (ProductVariant variant : normalizedVariants) {
                    products.upsertVariant(c, new ProductVariant(
                            variant.id(), id, variant.sku(), variant.barcode(), variant.name(),
                            variant.optionsJson(), variant.purchasePrice(), variant.sellingPrice(),
                            variant.wholesalePrice(), variant.stockQuantity(), variant.minStock(),
                            variant.active(), variant.createdAt(), variant.updatedAt()));
                }
                if (!isNew) {
                    Set<Long> keptIds = new HashSet<>();
                    for (ProductVariant variant : normalizedVariants) {
                        if (variant.id() > 0) {
                            keptIds.add(variant.id());
                        }
                    }
                    List<Long> archivedIds = new ArrayList<>();
                    for (long existingId : existingVariantIds(id)) {
                        if (!keptIds.contains(existingId)) {
                            archivedIds.add(existingId);
                        }
                    }
                    products.archiveVariants(c, archivedIds);
                }
                c.commit();
                audit.record(user, isNew ? "PRODUCT_CREATED" : "PRODUCT_UPDATED", "master", "PRODUCT",
                        String.valueOf(id), Map.of("name", normalized.name(), "sku", normalized.sku()));
                return products.findById(id).orElseThrow();
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal menyimpan produk", e);
            } finally {
                c.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuka koneksi database", e);
        }
    }

    public void archive(AuthenticatedUser user, long id) {
        permissions.require(user, PermissionCode.PRODUCT_DELETE);
        Product product = products.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Produk tidak ditemukan."));
        long actorId = user.user().id();
        try (Connection c = database.getConnection()) {
            boolean previousAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                products.archive(c, id, actorId);
                products.archiveVariantsOf(c, id);
                c.commit();
                audit.record(user, "PRODUCT_ARCHIVED", "master", "PRODUCT", String.valueOf(id),
                        Map.of("name", product.name(), "sku", product.sku()));
            } catch (Exception e) {
                c.rollback();
                if (e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("Gagal mengarsipkan produk", e);
            } finally {
                c.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuka koneksi database", e);
        }
    }

    private Set<Long> existingVariantIds(long productId) {
        Set<Long> ids = new HashSet<>();
        for (ProductVariant variant : products.findVariants(productId, true)) {
            ids.add(variant.id());
        }
        return ids;
    }

    private Product validate(AuthenticatedUser user, Product product) {
        String name = ValidationUtil.requireText(product.name(), "Nama produk", 150);
        String sku = ValidationUtil.requireText(product.sku(), "SKU", 64);
        if (!ValidationUtil.isValidSku(sku)) {
            throw new IllegalArgumentException("SKU hanya boleh huruf, angka, titik, garis bawah, slash, atau dash.");
        }
        sku = sku.toUpperCase(Locale.ROOT);
        if (products.findBySku(outletId, sku, product.id()).isPresent()) {
            throw new IllegalArgumentException("SKU sudah dipakai produk lain.");
        }
        String barcode = ValidationUtil.nullable(product.barcode());
        if (barcode != null && barcode.length() > 64) {
            throw new IllegalArgumentException("Barcode maksimal 64 karakter.");
        }
        if (products.findByBarcode(outletId, barcode, product.id()).isPresent()) {
            throw new IllegalArgumentException("Barcode sudah dipakai produk lain.");
        }

        Unit unit = units.findById(product.unitId())
                .orElseThrow(() -> new IllegalArgumentException("Satuan produk tidak ditemukan."));
        if (!unit.active()) {
            throw new IllegalArgumentException("Satuan produk sudah dinonaktifkan.");
        }
        if (product.categoryId() != null) {
            Category category = categories.findById(product.categoryId())
                    .orElseThrow(() -> new IllegalArgumentException("Kategori produk tidak ditemukan."));
            if (!category.active()) {
                throw new IllegalArgumentException("Kategori produk sudah dinonaktifkan.");
            }
        }

        long purchase = ValidationUtil.requireNonNegative(product.purchasePrice(), "Harga beli");
        long selling = ValidationUtil.requirePositive(product.sellingPrice(), "Harga jual");
        long wholesale = ValidationUtil.requireNonNegative(product.wholesalePrice(), "Harga grosir");
        long stock = ValidationUtil.requireNonNegative(product.stockQuantity(), "Stok");
        long minStock = ValidationUtil.requireNonNegative(product.minStock(), "Stok minimum");
        double taxRate = ValidationUtil.requireNonNegative(product.taxRate(), "Pajak");
        if (taxRate > 100) {
            throw new IllegalArgumentException("Pajak maksimal 100%.");
        }

        return new Product(
                product.id(), outletId, sku, barcode, name, product.categoryId(),
                ValidationUtil.nullable(product.brand()),
                ValidationUtil.nullable(product.description()),
                product.unitId(), purchase, selling, wholesale, stock, minStock,
                ValidationUtil.nullable(product.location()),
                product.active(), taxRate, product.hasExpiry(),
                product.createdAt(), product.updatedAt());
    }

    private List<ProductVariant> validateVariants(List<ProductVariant> variants, long productId,
                                                   Set<Long> allowedIds) {
        List<ProductVariant> result = new ArrayList<>();
        Set<String> seenSkus = new HashSet<>();
        for (ProductVariant variant : variants) {
            String name = ValidationUtil.requireText(variant.name(), "Nama varian", 100);
            String sku = ValidationUtil.nullable(variant.sku());
            if (sku != null) {
                if (!ValidationUtil.isValidSku(sku)) {
                    throw new IllegalArgumentException("SKU varian tidak valid: " + sku);
                }
                sku = sku.toUpperCase(Locale.ROOT);
                if (!seenSkus.add(sku)) {
                    throw new IllegalArgumentException("SKU varian duplikat: " + sku);
                }
            }
            String barcode = ValidationUtil.nullable(variant.barcode());
            long purchase = ValidationUtil.requireNonNegative(variant.purchasePrice(), "Harga beli varian");
            long selling = ValidationUtil.requirePositive(variant.sellingPrice(), "Harga jual varian");
            long wholesale = ValidationUtil.requireNonNegative(variant.wholesalePrice(), "Harga grosir varian");
            long stock = ValidationUtil.requireNonNegative(variant.stockQuantity(), "Stok varian");
            long minStock = ValidationUtil.requireNonNegative(variant.minStock(), "Stok minimum varian");
            if (variant.id() > 0 && !allowedIds.contains(variant.id())) {
                throw new IllegalArgumentException("Varian tidak ditemukan pada produk ini.");
            }
            result.add(new ProductVariant(
                    variant.id(), productId, sku, barcode, name,
                    ValidationUtil.nullable(variant.optionsJson()),
                    purchase, selling, wholesale, stock, minStock,
                    variant.active(), variant.createdAt(), variant.updatedAt()));
        }
        return result;
    }
}
