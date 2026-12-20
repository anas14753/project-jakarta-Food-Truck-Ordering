package com.foodtruck.service;

import com.foodtruck.repository.OrderRepository;
import jakarta.ejb.Singleton;
import jakarta.inject.Inject;

import java.util.Locale;

/**
 * Allocates sequential, human-friendly pickup numbers such as {@code P-0001}.
 * The counter is initialized from the highest pickup number already stored,
 * and the synchronized method lets concurrent checkouts take distinct numbers.
 * The unique database constraint on {@code orders.pickup_number} is the final
 * guard against duplicates.
 */
@Singleton
public class PickupNumberGenerator {

    private static final String PREFIX = "P-";

    @Inject
    private OrderRepository orderRepository;

    private long lastNumber = -1;

    public PickupNumberGenerator() {
    }

    public PickupNumberGenerator(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /**
     * Returns the next unique pickup number such as {@code P-0001}. Synchronized
     * so concurrent checkouts receive distinct numbers; the first call scans
     * existing numbers and the database unique constraint is the final guard.
     */
    public synchronized String nextPickupNumber() {
        if (lastNumber < 0) {
            lastNumber = findHighestExistingNumber();
        }
        lastNumber++;
        return String.format(Locale.ROOT, PREFIX + "%04d", lastNumber);
    }

    private long findHighestExistingNumber() {
        long highest = 0;
        for (String pickupNumber : orderRepository.findAllPickupNumbers()) {
            long parsed = parseNumber(pickupNumber);
            if (parsed > highest) {
                highest = parsed;
            }
        }
        return highest;
    }

    private static long parseNumber(String pickupNumber) {
        if (pickupNumber == null) {
            return 0;
        }
        int dash = pickupNumber.lastIndexOf('-');
        String digits = dash >= 0 ? pickupNumber.substring(dash + 1) : pickupNumber;
        try {
            return Long.parseLong(digits.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
