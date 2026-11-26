package com.umkm.smartpos.domain.model;

/** Role beserta jumlah permission yang melekat. */
public record RoleRow(String code, String name, int permissionCount, boolean system) {
}
