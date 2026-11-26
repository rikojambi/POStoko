package com.umkm.smartpos.business.master;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.CategoryRepository;
import com.umkm.smartpos.data.repository.ProductRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.Category;
import com.umkm.smartpos.util.ValidationUtil;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Logika bisnis kategori produk. */
public final class CategoryService {

    private final CategoryRepository categories;
    private final ProductRepository products;
    private final PermissionService permissions;
    private final AuditService audit;
    private final long outletId;

    public CategoryService(CategoryRepository categories, ProductRepository products,
                           PermissionService permissions, AuditService audit, long outletId) {
        this.categories = categories;
        this.products = products;
        this.permissions = permissions;
        this.audit = audit;
        this.outletId = outletId;
    }

    public List<Category> list(AuthenticatedUser user) {
        permissions.requireAny(user, PermissionCode.PRODUCT_VIEW, PermissionCode.CATEGORY_MANAGE);
        return categories.findAll(outletId);
    }

    public Category save(AuthenticatedUser user, Category category) {
        permissions.require(user, PermissionCode.CATEGORY_MANAGE);
        String name = ValidationUtil.requireText(category.name(), "Nama kategori", 100);
        String code = ValidationUtil.nullable(category.code());
        if (code == null) {
            code = codeFromName(name);
        } else {
            if (!ValidationUtil.isValidCode(code)) {
                throw new IllegalArgumentException("Kode kategori hanya boleh huruf, angka, titik, garis bawah, atau dash.");
            }
            code = code.toUpperCase(Locale.ROOT);
        }
        if (categories.existsName(outletId, name, category.id())) {
            throw new IllegalArgumentException("Nama kategori sudah digunakan.");
        }
        if (categories.existsCode(outletId, code, category.id())) {
            throw new IllegalArgumentException("Kode kategori sudah digunakan.");
        }
        if (category.parentId() != null && categories.findById(category.parentId()).isEmpty()) {
            throw new IllegalArgumentException("Kategori induk tidak ditemukan.");
        }
        if (createsCycle(category.id(), category.parentId())) {
            throw new IllegalArgumentException("Kategori tidak boleh menjadi induk dirinya sendiri atau turunannya.");
        }

        Category normalized = new Category(
                category.id(), outletId, category.parentId(), code, name,
                ValidationUtil.nullable(category.icon()), Math.max(0, category.sortOrder()),
                category.active(), category.createdAt(), category.updatedAt());
        long id = category.id() == 0 ? categories.create(normalized) : saveUpdate(normalized);
        audit.record(user, category.id() == 0 ? "CATEGORY_CREATED" : "CATEGORY_UPDATED",
                "master", "CATEGORY", String.valueOf(id), Map.of("name", name, "code", code));
        return categories.findById(id).orElseThrow();
    }

    public void archive(AuthenticatedUser user, long id) {
        permissions.require(user, PermissionCode.CATEGORY_MANAGE);
        Category category = categories.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Kategori tidak ditemukan."));
        if (products.countByCategory(id) > 0) {
            throw new IllegalStateException("Kategori masih dipakai produk. Pindahkan produk terlebih dahulu.");
        }
        categories.archive(id);
        audit.record(user, "CATEGORY_ARCHIVED", "master", "CATEGORY", String.valueOf(id),
                Map.of("name", category.name()));
    }

    private long saveUpdate(Category category) {
        categories.update(category);
        return category.id();
    }

    private boolean createsCycle(long id, Long parentId) {
        if (id == 0 || parentId == null) {
            return false;
        }
        List<Category> all = categories.findAll(outletId);
        Set<Long> visited = new HashSet<>();
        Long cursor = parentId;
        while (cursor != null && visited.add(cursor)) {
            if (cursor == id) {
                return true;
            }
            Long next = null;
            for (Category item : all) {
                if (item.id() == cursor) {
                    next = item.parentId();
                    break;
                }
            }
            cursor = next;
        }
        return false;
    }

    private String codeFromName(String name) {
        String code = name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "-")
                .replaceAll("^-|-$", "");
        return code.isEmpty() ? "KATEGORI" : code;
    }
}
