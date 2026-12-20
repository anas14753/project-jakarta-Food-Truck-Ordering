package com.foodtruck.service;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptServiceTest {

    private final LoginAttemptService service = new LoginAttemptService();
    private final Instant start = Instant.parse("2026-12-20T10:00:00Z");

    @Test
    void fiveFailuresLockUsernameForOneMinute() {
        for (int i = 0; i < 4; i++) {
            service.recordFailure("chef", start);
        }
        assertFalse(service.isLocked("chef", start));

        service.recordFailure("chef", start);
        assertTrue(service.isLocked("chef", start));
        assertTrue(service.isLocked("chef", start.plusSeconds(59)));
        assertFalse(service.isLocked("chef", start.plusSeconds(60)));
    }

    @Test
    void lockExpiresAndStartsFreshFailureCount() {
        for (int i = 0; i < 5; i++) {
            service.recordFailure("chef", start);
        }
        Instant afterLock = start.plusSeconds(60);

        assertFalse(service.isLocked("chef", afterLock));
        service.recordFailure("chef", afterLock);
        assertFalse(service.isLocked("chef", afterLock));
    }

    @Test
    void successfulLoginResetsFailureCount() {
        for (int i = 0; i < 4; i++) {
            service.recordFailure("chef", start);
        }
        service.reset("chef");

        service.recordFailure("chef", start);
        assertFalse(service.isLocked("chef", start));
    }

    @Test
    void usernamesAreTrackedIndependentlyAndIgnoringCase() {
        for (int i = 0; i < 5; i++) {
            service.recordFailure("chef", start);
        }

        assertTrue(service.isLocked("chef", start));
        assertTrue(service.isLocked(" CHEF ", start));
        assertFalse(service.isLocked("admin", start));

        service.reset("chef");
        assertFalse(service.isLocked("chef", start));
    }
}
