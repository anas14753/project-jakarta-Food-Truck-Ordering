package com.foodtruck.web;

import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KitchenOrderViewTest {

    private static Order orderWith(OrderStatus status) {
        Order order = new Order();
        order.setId(1L);
        order.setPickupNumber("P-0001");
        order.setCustomerName("Alice");
        order.setStatus(status);
        order.setVersion(3L);
        order.setTotalAmount(new BigDecimal("12.50"));
        order.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        return order;
    }

    @Test
    void onlyLegalActionsAreOfferedForEveryStatus() {
        Map<OrderStatus, List<OrderStatus>> expected = Map.of(
                OrderStatus.RECEIVED, List.of(OrderStatus.PREPARING, OrderStatus.CANCELLED),
                OrderStatus.PREPARING, List.of(OrderStatus.READY),
                OrderStatus.READY, List.of(OrderStatus.COLLECTED),
                OrderStatus.COLLECTED, List.of(),
                OrderStatus.CANCELLED, List.of());

        for (OrderStatus status : OrderStatus.values()) {
            KitchenOrderView view = new KitchenOrderView(orderWith(status));
            List<OrderStatus> targets = view.getActions().stream()
                    .map(KitchenAction::getTarget)
                    .toList();
            assertEquals(expected.get(status), targets, "Actions for " + status);
        }
    }

    @Test
    void viewExposesDisplayFieldsAndReadableLabels() {
        KitchenOrderView view = new KitchenOrderView(orderWith(OrderStatus.RECEIVED));

        assertEquals(1L, view.getId());
        assertEquals("P-0001", view.getPickupNumber());
        assertEquals("Alice", view.getCustomerName());
        assertEquals(OrderStatus.RECEIVED, view.getStatus());
        assertEquals(3L, view.getVersion());
        assertEquals(0, new BigDecimal("12.50").compareTo(view.getTotalAmount()));
        assertEquals("03:04:05", view.getPlacedAt());
        assertEquals(List.of("Start preparing", "Cancel order"),
                view.getActions().stream().map(KitchenAction::getLabel).toList());
    }
}
