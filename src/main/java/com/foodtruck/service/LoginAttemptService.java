package com.foodtruck.service;

import jakarta.enterprise.context.ApplicationScoped;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Small in-memory login throttle keyed by username. After five failed
 * attempts the username is locked for one minute; a successful login clears
 * the counter. Unknown usernames are tracked too, so the lockout never
 * reveals whether an account exists.
 */
@ApplicationScoped
public class LoginAttemptService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(1);

    private final ConcurrentHashMap<String, Attempt> attempts = new ConcurrentHashMap<>();

    public boolean isLocked(String username) {
        return isLocked(username, Instant.now());
    }

    boolean isLocked(String username, Instant now) {
        String key = key(username);
        Attempt attempt = attempts.get(key);
        if (attempt == null || attempt.lockedUntil() == null) {
            return false;
        }
        if (now.isBefore(attempt.lockedUntil())) {
            return true;
        }
        attempts.remove(key, attempt);
        return false;
    }

    public void recordFailure(String username) {
        recordFailure(username, Instant.now());
    }

    void recordFailure(String username, Instant now) {
        String key = key(username);
        attempts.compute(key, (ignored, existing) -> {
            if (existing != null && existing.lockedUntil() != null) {
                if (now.isBefore(existing.lockedUntil())) {
                    return existing;
                }
                existing = null;
            }
            int failures = (existing == null ? 0 : existing.failures()) + 1;
            if (failures >= MAX_FAILED_ATTEMPTS) {
                return new Attempt(failures, now.plus(LOCK_DURATION));
            }
            return new Attempt(failures, null);
        });
    }

    public void reset(String username) {
        attempts.remove(key(username));
    }

    private static String key(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    private record Attempt(int failures, Instant lockedUntil) {
    }
}
