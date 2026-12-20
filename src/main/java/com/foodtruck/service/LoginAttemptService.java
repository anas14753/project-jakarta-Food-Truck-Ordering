package com.foodtruck.service;

import com.foodtruck.AppConstants;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Login throttle keyed by username. After five failed attempts the username
 * is locked for one minute ({@link AppConstants}); a successful login clears
 * the counter. Unknown usernames are tracked too, so the lockout never reveals
 * whether an account exists.
 */
@ApplicationScoped
public class LoginAttemptService {

    private final ConcurrentHashMap<String, Attempt> attempts = new ConcurrentHashMap<>();

    /** True while the username is inside its lockout window. */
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

    /** Records one failed attempt and locks the username at the limit. */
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
            if (failures >= AppConstants.MAX_FAILED_LOGIN_ATTEMPTS) {
                return new Attempt(failures, now.plus(AppConstants.LOGIN_LOCK_DURATION));
            }
            return new Attempt(failures, null);
        });
    }

    /** Clears failures and any lockout after a successful login. */
    public void reset(String username) {
        attempts.remove(key(username));
    }

    private static String key(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    private record Attempt(int failures, Instant lockedUntil) {
    }
}
