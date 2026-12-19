package com.foodtruck.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class OrderStatusTest {

    @ParameterizedTest(name = "{0} -> {1} allowed={2}")
    @MethodSource("allFromToPairs")
    void canTransitionToAllowsOnlyTheLifecycleEdges(OrderStatus from, OrderStatus to, boolean allowed) {
        assertEquals(allowed, from.canTransitionTo(to));
    }

    static Stream<Arguments> allFromToPairs() {
        Stream.Builder<Arguments> pairs = Stream.builder();
        for (OrderStatus from : OrderStatus.values()) {
            for (OrderStatus to : OrderStatus.values()) {
                pairs.add(Arguments.of(from, to, isAllowed(from, to)));
            }
        }
        return pairs.build();
    }

    private static boolean isAllowed(OrderStatus from, OrderStatus to) {
        return (from == OrderStatus.RECEIVED
                    && (to == OrderStatus.PREPARING || to == OrderStatus.CANCELLED))
                || (from == OrderStatus.PREPARING && to == OrderStatus.READY)
                || (from == OrderStatus.READY && to == OrderStatus.COLLECTED);
    }

    @Test
    void nullTargetIsNeverAllowed() {
        for (OrderStatus status : OrderStatus.values()) {
            assertFalse(status.canTransitionTo(null), status + " -> null");
        }
    }
}
