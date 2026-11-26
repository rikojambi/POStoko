package com.umkm.smartpos.domain.model;

/** Satuan dasar produk, misalnya PCS, KG, atau DUS. */
public record Unit(long id, String code, String name, boolean active, String createdAt) {
}
