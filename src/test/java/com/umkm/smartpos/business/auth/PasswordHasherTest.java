package com.umkm.smartpos.business.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {

    private final PasswordHasher hasher = new BCryptPasswordHasher();

    @Test
    void hashTidakMenyimpanPlaintextDanTerverifikasi() {
        String hash = hasher.hash("rahasia123");
        assertNotEquals("rahasia123", hash);
        assertTrue(hash.startsWith("$2"));
        assertTrue(hasher.matches("rahasia123", hash));
        assertFalse(hasher.matches("salah", hash));
    }

    @Test
    void hashBerbedaUntukPasswordSama() {
        String first = hasher.hash("password123");
        String second = hasher.hash("password123");
        assertNotEquals(first, second);
        assertTrue(hasher.matches("password123", first));
        assertTrue(hasher.matches("password123", second));
    }

    @Test
    void hashNullDitolakDanCocokanHashRusakGagal() {
        assertThrows(IllegalArgumentException.class, () -> hasher.hash(null));
        assertFalse(hasher.matches("apa saja", "bukan-hash"));
        assertFalse(hasher.matches(null, "$2a$10$abcdefghijklmnopqrstuv"));
    }
}
