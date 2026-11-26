package com.umkm.smartpos.business.settings;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.OutletRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.Outlet;
import com.umkm.smartpos.domain.model.SettingItem;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Pengaturan toko dan aplikasi dengan whitelist serta validasi nilai. */
public final class SettingsService {

    private static final Set<String> EDITABLE = Set.of(
            "store_name", "store_address", "store_phone", "store_email", "idle_minutes",
            "tax_rate", "receipt_paper", "allow_negative_stock", "invoice_format",
            "rounding_nearest", "backup_enabled", "ai_enabled");
    private static final Pattern PHONE = Pattern.compile("[0-9+()\\- ]{5,30}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}");

    private final AppSettingsRepository settings;
    private final OutletRepository outlets;
    private final PermissionService permissions;
    private final AuditService audit;
    private final long outletId;

    public SettingsService(AppSettingsRepository settings, OutletRepository outlets,
                           PermissionService permissions, AuditService audit, long outletId) {
        this.settings = settings;
        this.outlets = outlets;
        this.permissions = permissions;
        this.audit = audit;
        this.outletId = outletId;
    }

    public List<SettingItem> items(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.SETTINGS_VIEW);
        Map<String, String> values = settings.findAll();
        Map<String, String> descriptions = settings.descriptions();
        List<SettingItem> result = new ArrayList<>();
        values.forEach((key, value) -> result.add(
                new SettingItem(key, value, descriptions.getOrDefault(key, ""))));
        return result;
    }

    public Outlet outlet(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.SETTINGS_VIEW);
        return outlets.findById(outletId)
                .orElseThrow(() -> new IllegalStateException("Outlet utama tidak ditemukan."));
    }

    public void update(AuthenticatedUser user, Map<String, String> values) {
        permissions.require(user, PermissionCode.SETTINGS_EDIT);
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException("Tidak ada pengaturan yang diubah.");
        }
        Map<String, String> validated = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String key = entry.getKey();
            if (!EDITABLE.contains(key)) {
                throw new IllegalArgumentException("Pengaturan tidak dapat diubah: " + key);
            }
            validated.put(key, validate(key, entry.getValue()));
        }
        settings.setAll(validated);
        if (validated.containsKey("store_name") || validated.containsKey("store_address")
                || validated.containsKey("store_phone") || validated.containsKey("store_email")) {
            Outlet current = outlets.findById(outletId)
                    .orElseThrow(() -> new IllegalStateException("Outlet utama tidak ditemukan."));
            outlets.updateProfile(outletId,
                    validated.getOrDefault("store_name", current.name()),
                    validated.getOrDefault("store_address", current.address()),
                    validated.getOrDefault("store_phone", current.phone()),
                    validated.getOrDefault("store_email", current.email()));
        }
        audit.record(user, "SETTINGS_UPDATED", "settings", "SETTINGS", String.valueOf(outletId),
                Map.of("keys", String.join(", ", validated.keySet())));
    }

    private static String validate(String key, String raw) {
        String value = raw == null ? "" : raw.trim();
        switch (key) {
            case "store_name":
                if (value.isEmpty() || value.length() > 100) {
                    throw new IllegalArgumentException("Nama toko wajib diisi maksimal 100 karakter.");
                }
                return value;
            case "store_address":
                if (value.length() > 255) {
                    throw new IllegalArgumentException("Alamat maksimal 255 karakter.");
                }
                return value;
            case "store_phone":
                if (!value.isEmpty() && !PHONE.matcher(value).matches()) {
                    throw new IllegalArgumentException("Nomor telepon tidak valid.");
                }
                return value;
            case "store_email":
                if (!value.isEmpty() && !EMAIL.matcher(value).matches()) {
                    throw new IllegalArgumentException("Alamat email tidak valid.");
                }
                return value;
            case "idle_minutes": {
                int minutes = integer(key, value);
                if (minutes < 1 || minutes > 240) {
                    throw new IllegalArgumentException("Idle minutes harus 1 sampai 240.");
                }
                return String.valueOf(minutes);
            }
            case "rounding_nearest": {
                int rounding = integer(key, value);
                if (rounding < 0 || rounding > 1000) {
                    throw new IllegalArgumentException("Pembulatan harus 0 sampai 1000 rupiah.");
                }
                return String.valueOf(rounding);
            }
            case "tax_rate": {
                BigDecimal rate;
                try {
                    rate = new BigDecimal(value);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Tarif pajak harus berupa angka.");
                }
                if (rate.signum() < 0 || rate.compareTo(BigDecimal.valueOf(100)) > 0) {
                    throw new IllegalArgumentException("Tarif pajak harus 0 sampai 100 persen.");
                }
                return rate.stripTrailingZeros().toPlainString();
            }
            case "receipt_paper":
                if (!Set.of("58", "80", "A4").contains(value)) {
                    throw new IllegalArgumentException("Kertas struk harus 58, 80, atau A4.");
                }
                return value;
            case "allow_negative_stock":
            case "backup_enabled":
            case "ai_enabled":
                if (!Set.of("0", "1", "true", "false").contains(value.toLowerCase())) {
                    throw new IllegalArgumentException("Nilai harus 0 atau 1.");
                }
                return Set.of("1", "true").contains(value.toLowerCase()) ? "1" : "0";
            case "invoice_format":
                if (value.isEmpty() || value.length() > 100 || !value.contains("{seq}")) {
                    throw new IllegalArgumentException("Format faktur wajib mengandung {seq}.");
                }
                return value;
            default:
                throw new IllegalArgumentException("Pengaturan tidak dikenal: " + key);
        }
    }

    private static int integer(String key, String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " harus berupa bilangan bulat.");
        }
    }
}
