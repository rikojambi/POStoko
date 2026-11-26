package com.umkm.smartpos.business.settings;

import com.umkm.smartpos.TestDatabase;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.AccessDeniedException;
import com.umkm.smartpos.business.auth.BCryptPasswordHasher;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.data.repository.OutletRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Pengujian pengaturan toko dengan SQLite nyata, validasi, dan audit. */
class SettingsServiceTest {

    @TempDir
    Path tempDir;

    private TestDatabase test;
    private AppSettingsRepository settings;
    private OutletRepository outlets;
    private AuditRepository auditRepository;
    private SettingsService service;
    private AuthenticatedUser owner;
    private AuthenticatedUser manager;
    private AuthenticatedUser kasir;

    @BeforeEach
    void setUp() {
        test = new TestDatabase(tempDir);
        UserRepository users = new UserRepository(test.database());
        BCryptPasswordHasher hasher = new BCryptPasswordHasher();
        long ownerId = users.create("owner", "Owner", hasher.hash("owner123"), "owner");
        long managerId = users.create("manajer", "Manajer", hasher.hash("manajer123"), "manajer");
        long kasirId = users.create("kasir", "Kasir", hasher.hash("kasir123"), "kasir");
        owner = loggedIn(users, ownerId, "owner",
                Set.of(PermissionCode.SETTINGS_VIEW, PermissionCode.SETTINGS_EDIT));
        manager = loggedIn(users, managerId, "manajer", Set.of(PermissionCode.SETTINGS_VIEW));
        kasir = loggedIn(users, kasirId, "kasir", Set.of());

        settings = new AppSettingsRepository(test.database());
        outlets = new OutletRepository(test.database());
        auditRepository = new AuditRepository(test.database());
        service = new SettingsService(settings, outlets, new PermissionService(),
                new AuditService(auditRepository), 1L);
    }

    @AfterEach
    void tearDown() {
        if (test != null) {
            test.close();
        }
    }

    @Test
    void pengaturanValidTersimpanProfilOutletBerubahDanAuditTercatat() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("store_name", "Warung Bu Tani");
        values.put("store_address", "Jl. Mawar No. 12");
        values.put("store_phone", "0812-3456-7890");
        values.put("store_email", "warung@example.com");
        values.put("idle_minutes", "30");
        values.put("tax_rate", "2.5");
        values.put("receipt_paper", "58");
        values.put("allow_negative_stock", "true");
        values.put("invoice_format", "NOTA/{yyyyMMdd}/{seq}");
        values.put("rounding_nearest", "50");

        service.update(owner, values);

        assertEquals("Warung Bu Tani", settings.get("store_name", ""));
        assertEquals("30", settings.get("idle_minutes", ""));
        assertEquals("2.5", settings.get("tax_rate", ""));
        assertEquals("1", settings.get("allow_negative_stock", ""));
        assertEquals("50", settings.get("rounding_nearest", ""));
        assertEquals("Warung Bu Tani", service.outlet(owner).name());
        assertEquals("Jl. Mawar No. 12", service.outlet(owner).address());
        assertTrue(service.items(owner).stream()
                .anyMatch(item -> "store_name".equals(item.key())
                        && "Warung Bu Tani".equals(item.value())));

        var auditRows = auditRepository.search("", "", "", "SETTINGS_UPDATED", 10);
        assertEquals(1, auditRows.size());
        assertEquals("owner", auditRows.get(0).username());
        assertTrue(auditRows.get(0).details().contains("store_name"));
    }

    @Test
    void nilaiTidakValidDitolakTanpaMenyimpanSebagianPerubahan() {
        String namaAwal = settings.get("store_name", "");
        Map<String, String> invalidTax = new LinkedHashMap<>();
        invalidTax.put("store_name", "Toko Berubah");
        invalidTax.put("tax_rate", "101");
        assertThrows(IllegalArgumentException.class, () -> service.update(owner, invalidTax));
        assertEquals(namaAwal, settings.get("store_name", ""));

        assertThrows(IllegalArgumentException.class,
                () -> service.update(owner, Map.of("rahasia", "x")));
        assertThrows(IllegalArgumentException.class,
                () -> service.update(owner, Map.of("invoice_format", "INV/{yyyyMMdd}")));
        assertThrows(IllegalArgumentException.class,
                () -> service.update(owner, Map.of("receipt_paper", "A3")));
        assertThrows(IllegalArgumentException.class,
                () -> service.update(owner, Map.of("store_phone", "abc")));
        assertThrows(IllegalArgumentException.class, () -> service.update(owner, Map.of()));
    }

    @Test
    void permissionMengaturBatasLihatDanUbah() {
        assertTrue(service.items(manager).stream()
                .anyMatch(item -> "store_name".equals(item.key())));
        assertThrows(AccessDeniedException.class, () -> service.items(kasir));
        assertThrows(AccessDeniedException.class,
                () -> service.outlet(kasir));
        assertThrows(AccessDeniedException.class,
                () -> service.update(manager, Map.of("store_name", "Toko Manajer")));
        assertThrows(AccessDeniedException.class,
                () -> service.update(kasir, Map.of("store_name", "Toko Kasir")));
    }

    private AuthenticatedUser loggedIn(UserRepository users, long id, String role, Set<String> permissions) {
        User user = users.findById(id).orElseThrow();
        return new AuthenticatedUser(user, Set.of(role), permissions);
    }
}
