package com.foodtruck.service;

/**
 * CDI event fired when an order becomes READY for pickup. Observers that use
 * {@code TransactionPhase.AFTER_SUCCESS} only run after the status change has
 * been committed.
 */
public record OrderReadyEvent(Long orderId, String pickupNumber) {
}
