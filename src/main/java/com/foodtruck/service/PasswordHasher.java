package com.foodtruck.service;

import jakarta.enterprise.context.ApplicationScoped;
import org.mindrot.jbcrypt.BCrypt;

import java.nio.charset.StandardCharsets;

/**
 * Hashes and verifies passwords with BCrypt and a random salt.
 *
 * <p>Stored format is the standard BCrypt string, for example
 * {@code $2a$12$...}. The cost factor is 12, above the course minimum of 10.
 * BCrypt only uses the first 72 bytes of a password, so longer passwords are
 * rejected instead of silently truncated. Verification returns {@code false}
 * for unsupported or malformed stored hashes (for example legacy PBKDF2
 * values) instead of throwing.</p>
 */
@ApplicationScoped
public class PasswordHasher {

    static final int COST = 12;
    static final int MAX_PASSWORD_BYTES = 72;
    private static final String BCRYPT_PREFIX = "$2a$";
    private static final int BCRYPT_HASH_LENGTH = 60;

    /** Hashes a password with BCrypt cost 12 and a fresh random salt. */
    public String hash(String password) {
        validatePassword(password);
        return BCrypt.hashpw(password, BCrypt.gensalt(COST));
    }

    /**
     * Returns true only when the stored value is a supported BCrypt hash and
     * the password matches it; malformed or legacy hashes return false.
     */
    public boolean matches(String password, String storedHash) {
        if (password == null || password.isEmpty()
                || storedHash == null || storedHash.isBlank()) {
            return false;
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            return false;
        }
        if (!storedHash.startsWith(BCRYPT_PREFIX) || storedHash.length() != BCRYPT_HASH_LENGTH) {
            return false;
        }
        try {
            return BCrypt.checkpw(password, storedHash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static void validatePassword(String password) {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Password must not be blank.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new IllegalArgumentException(
                    "Password must be at most " + MAX_PASSWORD_BYTES + " bytes.");
        }
    }
}
