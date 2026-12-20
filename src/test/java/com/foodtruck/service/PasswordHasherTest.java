package com.foodtruck.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    private static int costOf(String hash) {
        return Integer.parseInt(hash.split("\\$")[2]);
    }

    @Test
    void hashUsesBcryptWithCostAtLeastTenAndVerifiesCorrectPassword() {
        String hash = hasher.hash("secret123");

        assertTrue(hash.startsWith("$2a$12$"));
        assertEquals(60, hash.length());
        assertTrue(costOf(hash) >= 10);
        assertTrue(hasher.matches("secret123", hash));
        assertFalse(hasher.matches("secret124", hash));
    }

    @Test
    void samePasswordGetsDifferentSaltAndHash() {
        String first = hasher.hash("same-password");
        String second = hasher.hash("same-password");

        assertNotEquals(first, second);
        assertTrue(hasher.matches("same-password", first));
        assertTrue(hasher.matches("same-password", second));
    }

    @Test
    void hashRejectsNullOrEmptyPassword() {
        assertThrows(IllegalArgumentException.class, () -> hasher.hash(null));
        assertThrows(IllegalArgumentException.class, () -> hasher.hash(""));
    }

    @Test
    void hashRejectsPasswordsLongerThan72Utf8Bytes() {
        String tooLong = "a".repeat(73);

        assertThrows(IllegalArgumentException.class, () -> hasher.hash(tooLong));
        assertFalse(hasher.matches(tooLong, hasher.hash("pw")));
    }

    @Test
    void matchesReturnsFalseForNullOrMalformedStoredHashes() {
        String valid = hasher.hash("pw");

        assertFalse(hasher.matches(null, valid));
        assertFalse(hasher.matches("pw", null));
        assertFalse(hasher.matches("pw", ""));
        assertFalse(hasher.matches("pw", "plain-text"));
        assertFalse(hasher.matches("pw", "bcrypt$10$salt$hash"));
        assertFalse(hasher.matches("pw", "pbkdf2_sha256$120000$c2FsdA==$aGFzaA=="));
        assertFalse(hasher.matches("pw", "$2a$12$not-a-valid-bcrypt-hash"));
    }
}
