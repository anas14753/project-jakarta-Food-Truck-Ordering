package com.foodtruck;

import java.time.Duration;

/**
 * Cross-cutting business and security limits: the cart quantity range (1 to
 * 20) and the login lockout policy. Keeping them at the base package lets
 * entities, services and web code share the same values without one layer
 * depending on another.
 */
public final class AppConstants {

    public static final int MIN_QUANTITY = 1;
    public static final int MAX_QUANTITY = 20;
    public static final String QUANTITY_RANGE_MESSAGE =
            "Quantity must be between " + MIN_QUANTITY + " and " + MAX_QUANTITY + ".";

    public static final int MAX_FAILED_LOGIN_ATTEMPTS = 5;
    public static final int LOGIN_LOCK_SECONDS = 60;
    public static final Duration LOGIN_LOCK_DURATION = Duration.ofSeconds(LOGIN_LOCK_SECONDS);
    public static final int TOO_MANY_REQUESTS = 429;

    private AppConstants() {
    }
}
