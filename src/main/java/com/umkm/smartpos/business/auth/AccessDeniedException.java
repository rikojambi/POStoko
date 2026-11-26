package com.umkm.smartpos.business.auth;

/** Dilempar ketika user tidak memiliki permission yang dibutuhkan. */
public final class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(String message) {
        super(message);
    }
}
