package com.samarpit.sabha.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PasswordUtil (jBCrypt) Security Tests")
class PasswordUtilTest {

    @Test
    void hashesWithCost12AndUniqueSalts() {
        String h1 = PasswordUtil.hashPassword("S@marpit2026!");
        String h2 = PasswordUtil.hashPassword("S@marpit2026!");

        assertNotNull(h1);
        assertTrue(h1.startsWith("$2a$12$"), "Expected jBCrypt cost 12 prefix");
        assertEquals(60, h1.length());
        assertNotEquals(h1, h2, "Each hash must use a unique random salt");
        assertTrue(PasswordUtil.verifyPassword("S@marpit2026!", h1));
        assertTrue(PasswordUtil.verifyPassword("S@marpit2026!", h2));
    }

    @Test
    void rejectsWrongOrMalformedInputsSafely() {
        String hash = PasswordUtil.hashPassword("CorrectHorseBatteryStaple");
        assertFalse(PasswordUtil.verifyPassword("WrongPassword", hash));
        assertFalse(PasswordUtil.verifyPassword(null, hash));
        assertFalse(PasswordUtil.verifyPassword("CorrectHorseBatteryStaple", null));
        assertFalse(PasswordUtil.verifyPassword("CorrectHorseBatteryStaple", "not-a-bcrypt-hash"));
    }

    @Test
    void rejectsEmptyPlainPassword() {
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword(""));
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword(null));
    }
}
