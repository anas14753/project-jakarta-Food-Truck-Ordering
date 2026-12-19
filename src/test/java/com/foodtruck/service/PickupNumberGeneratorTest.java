package com.foodtruck.service;

import com.foodtruck.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PickupNumberGeneratorTest {

    @Mock
    private OrderRepository orderRepository;

    @Test
    void startsAfterHighestExistingPickupNumber() {
        when(orderRepository.findAllPickupNumbers())
                .thenReturn(List.of("P-0001", "P-0005", "P-1001"));
        PickupNumberGenerator generator = new PickupNumberGenerator(orderRepository);

        assertEquals("P-1002", generator.nextPickupNumber());
        assertEquals("P-1003", generator.nextPickupNumber());
    }

    @Test
    void startsAtOneWhenThereAreNoOrders() {
        when(orderRepository.findAllPickupNumbers()).thenReturn(List.of());
        PickupNumberGenerator generator = new PickupNumberGenerator(orderRepository);

        assertEquals("P-0001", generator.nextPickupNumber());
    }

    @Test
    void concurrentCallsReceiveDistinctPickupNumbers() throws Exception {
        when(orderRepository.findAllPickupNumbers()).thenReturn(List.of());
        PickupNumberGenerator generator = new PickupNumberGenerator(orderRepository);
        int count = 16;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                futures.add(pool.submit(generator::nextPickupNumber));
            }
            Set<String> unique = new HashSet<>();
            for (Future<String> future : futures) {
                unique.add(future.get());
            }
            assertEquals(count, unique.size());
        } finally {
            pool.shutdownNow();
        }
    }
}
