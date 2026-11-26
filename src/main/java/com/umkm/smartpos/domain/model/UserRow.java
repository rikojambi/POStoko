package com.umkm.smartpos.domain.model;

/** Baris daftar pengguna untuk layar administrasi. */
public record UserRow(
        long id, String username, String fullName, String email, String phone,
        boolean active, boolean mustChangePassword, String roles, String lastLoginAt) {
}
