package com.umkm.smartpos.domain.model;

/** Profil outlet/toko yang ditampilkan dan diubah pada pengaturan. */
public record Outlet(
        long id, String code, String name, String address, String phone, String email, boolean main) {
}
