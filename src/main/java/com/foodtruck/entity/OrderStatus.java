package com.foodtruck.entity;

/**
 * Order lifecycle states. Transition rules are added in Step 6.
 */
public enum OrderStatus {
    RECEIVED,
    PREPARING,
    READY,
    COLLECTED,
    CANCELLED
}
