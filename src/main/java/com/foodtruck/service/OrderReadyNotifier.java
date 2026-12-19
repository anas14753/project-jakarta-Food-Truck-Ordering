package com.foodtruck.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;

import java.util.logging.Logger;

/**
 * Logs one pickup notification per READY order after the status transaction
 * commits. If the transaction rolls back, this observer is never called.
 */
@ApplicationScoped
public class OrderReadyNotifier {

    private static final Logger LOG = Logger.getLogger(OrderReadyNotifier.class.getName());

    public void onOrderReady(@Observes(during = TransactionPhase.AFTER_SUCCESS) OrderReadyEvent event) {
        LOG.info("Pickup notification: order " + event.pickupNumber() + " is READY for pickup.");
    }
}
