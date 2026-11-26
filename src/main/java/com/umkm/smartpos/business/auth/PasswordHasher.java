package com.umkm.smartpos.business.auth;

/** Kontrak hashing password. Implementasi produksi memakai BCrypt. */
public interface PasswordHasher {

    String hash(CharSequence rawPassword);

    boolean matches(CharSequence rawPassword, String storedHash);
}
