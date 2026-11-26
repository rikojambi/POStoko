package com.umkm.smartpos.domain.model;

/** Input hitungan fisik dari UI. */
public record OpnameItemInput(long productId, Long variantId, long actualQuantity, String notes) {
}
