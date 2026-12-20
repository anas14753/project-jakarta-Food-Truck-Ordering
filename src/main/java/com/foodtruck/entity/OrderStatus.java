package com.foodtruck.entity;

/**
 * Order lifecycle states.
 *
 * <p>The allowed transitions are defined in one place:
 * {@link #canTransitionTo(OrderStatus)}. Statuses only move forward
 * (RECEIVED -> PREPARING -> READY -> COLLECTED) and an order can only be
 * cancelled while it is still RECEIVED.</p>
 */
public enum OrderStatus {
    RECEIVED,
    PREPARING,
    READY,
    COLLECTED,
    CANCELLED;

    /**
     * The single transition rule: RECEIVED may move to PREPARING or
     * CANCELLED, PREPARING to READY, READY to COLLECTED, and every other
     * pair (including a null target) is illegal.
     */
    public boolean canTransitionTo(OrderStatus target) {
        if (target == null) {
            return false;
        }
        return switch (this) {
            case RECEIVED -> target == PREPARING || target == CANCELLED;
            case PREPARING -> target == READY;
            case READY -> target == COLLECTED;
            case COLLECTED, CANCELLED -> false;
        };
    }
}
