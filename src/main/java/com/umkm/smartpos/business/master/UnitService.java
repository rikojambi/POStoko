package com.umkm.smartpos.business.master;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.UnitConversionRepository;
import com.umkm.smartpos.data.repository.UnitRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.Unit;
import com.umkm.smartpos.domain.model.UnitConversion;
import com.umkm.smartpos.util.ValidationUtil;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Logika bisnis satuan dan konversinya. */
public final class UnitService {

    private final UnitRepository units;
    private final UnitConversionRepository conversions;
    private final PermissionService permissions;
    private final AuditService audit;

    public UnitService(UnitRepository units, UnitConversionRepository conversions,
                       PermissionService permissions, AuditService audit) {
        this.units = units;
        this.conversions = conversions;
        this.permissions = permissions;
        this.audit = audit;
    }

    public List<Unit> list(AuthenticatedUser user) {
        permissions.requireAny(user, PermissionCode.PRODUCT_VIEW, PermissionCode.CATEGORY_MANAGE);
        return units.findAll();
    }

    public Unit save(AuthenticatedUser user, Unit unit) {
        permissions.require(user, PermissionCode.CATEGORY_MANAGE);
        String code = ValidationUtil.requireText(unit.code(), "Kode satuan", 40).toUpperCase(Locale.ROOT);
        String name = ValidationUtil.requireText(unit.name(), "Nama satuan", 100);
        if (!ValidationUtil.isValidCode(code)) {
            throw new IllegalArgumentException("Kode satuan hanya boleh huruf, angka, titik, garis bawah, atau dash.");
        }
        if (units.existsCode(code, unit.id())) {
            throw new IllegalArgumentException("Kode satuan sudah digunakan.");
        }
        Unit normalized = new Unit(unit.id(), code, name, unit.active(), unit.createdAt());
        long id = unit.id() == 0 ? units.create(normalized) : saveUpdate(normalized);
        audit.record(user, unit.id() == 0 ? "UNIT_CREATED" : "UNIT_UPDATED",
                "master", "UNIT", String.valueOf(id), Map.of("code", code, "name", name));
        return units.findById(id).orElseThrow();
    }

    public void deactivate(AuthenticatedUser user, long id) {
        permissions.require(user, PermissionCode.CATEGORY_MANAGE);
        Unit unit = units.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Satuan tidak ditemukan."));
        if (units.hasProducts(id)) {
            throw new IllegalStateException("Satuan masih dipakai produk. Pindahkan produk terlebih dahulu.");
        }
        units.deactivate(id);
        audit.record(user, "UNIT_DEACTIVATED", "master", "UNIT", String.valueOf(id),
                Map.of("code", unit.code()));
    }

    public List<UnitConversion> conversions(AuthenticatedUser user) {
        permissions.requireAny(user, PermissionCode.PRODUCT_VIEW, PermissionCode.CATEGORY_MANAGE);
        return conversions.findAll();
    }

    public void saveConversion(AuthenticatedUser user, long fromUnitId, long toUnitId, double factor) {
        permissions.require(user, PermissionCode.CATEGORY_MANAGE);
        if (fromUnitId == toUnitId) {
            throw new IllegalArgumentException("Satuan asal dan tujuan harus berbeda.");
        }
        if (units.findById(fromUnitId).isEmpty() || units.findById(toUnitId).isEmpty()) {
            throw new IllegalArgumentException("Satuan konversi tidak ditemukan.");
        }
        double safeFactor = ValidationUtil.requireNonNegative(factor, "Faktor konversi");
        if (safeFactor == 0) {
            throw new IllegalArgumentException("Faktor konversi harus lebih dari nol.");
        }
        conversions.upsert(fromUnitId, toUnitId, safeFactor);
        audit.record(user, "UNIT_CONVERSION_SAVED", "master", "UNIT_CONVERSION",
                fromUnitId + "->" + toUnitId, Map.of("factor", safeFactor));
    }

    public void deleteConversion(AuthenticatedUser user, long id) {
        permissions.require(user, PermissionCode.CATEGORY_MANAGE);
        conversions.delete(id);
        audit.record(user, "UNIT_CONVERSION_DELETED", "master", "UNIT_CONVERSION",
                String.valueOf(id), Map.of());
    }

    private long saveUpdate(Unit unit) {
        units.update(unit);
        return unit.id();
    }
}
