package com.samarpit.sabha.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SecurityGuard Brute-Force Lockout Tests")
class SecurityGuardTest {

    @Test
    void locksOnFifthConsecutiveFailureAndClearsOnSuccess() {
        String email = "bruteforce_unit@example.com";
        String ip = "198.51.100.42";
        SecurityGuard.clearLoginFailures(email, ip);

        for (int i = 1; i <= 4; i++) {
            assertFalse(SecurityGuard.recordLoginFailure(email, ip), "Attempt " + i + " should not lock yet");
            assertEquals(0, SecurityGuard.getLockoutMinutesRemaining(email, ip));
        }

        assertTrue(SecurityGuard.recordLoginFailure(email, ip), "5th failed attempt must trigger lockout");
        assertTrue(SecurityGuard.getLockoutMinutesRemaining(email, ip) >= 14);

        // Another IP for the same email remains unaffected
        assertEquals(0, SecurityGuard.getLockoutMinutesRemaining(email, "203.0.113.9"));

        // Clearing unlocks immediately
        SecurityGuard.clearLoginFailures(email, ip);
        assertEquals(0, SecurityGuard.getLockoutMinutesRemaining(email, ip));
    }
}
