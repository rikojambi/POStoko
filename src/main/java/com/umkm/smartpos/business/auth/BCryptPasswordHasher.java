package com.umkm.smartpos.business.auth;

import org.mindrot.jbcrypt.BCrypt;

/** BCrypt dengan work factor 10 (kompromi aman & responsif di PC UMKM). */
public final class BCryptPasswordHasher implements PasswordHasher {

    private static final int COST = 10;

    @Override
    public String hash(CharSequence rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("Password tidak boleh null");
        }
        return BCrypt.hashpw(rawPassword.toString(), BCrypt.gensalt(COST));
    }

    @Override
    public boolean matches(CharSequence rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null || storedHash.isBlank()) {
            return false;
        }
        try {
            return BCrypt.checkpw(rawPassword.toString(), storedHash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
