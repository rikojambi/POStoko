package com.umkm.smartpos.domain.model;

/** Data akun dari tabel users. Password hash tidak pernah dikirim ke UI. */
public record User(
        long id,
        String username,
        String fullName,
        String email,
        String phone,
        String passwordHash,
        boolean active,
        boolean mustChangePassword,
        int failedLoginAttempts,
        String lockedUntil,
        String lastLoginAt) {
}
