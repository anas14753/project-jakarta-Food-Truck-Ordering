package com.foodtruck.api;

import com.foodtruck.entity.MenuItem;
import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderItem;
import com.foodtruck.entity.OrderStatus;
import com.foodtruck.service.OrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KitchenResourceTest {

    @Mock
    private OrderService orderService;

    @Test
    void queueReturnsOrderDtosOldestFirst() {
        MenuItem fries = new MenuItem();
        fries.setId(4L);
        fries.setName("Fries");
        fries.setPrice(new BigDecimal("3.50"));

        Order first = new Order();
        first.setId(1L);
        first.setPickupNumber("P-0001");
        first.setStatus(OrderStatus.PREPARING);
        first.setVersion(1L);
        first.addItem(new OrderItem(fries, 1));
        first.setTotalAmount(new BigDecimal("3.50"));

        Order second = new Order();
        second.setId(2L);
        second.setPickupNumber("P-0002");
        second.setStatus(OrderStatus.READY);
        second.setVersion(2L);
        second.addItem(new OrderItem(fries, 2));
        second.setTotalAmount(new BigDecimal("7.00"));

        when(orderService.findKitchenQueue()).thenReturn(List.of(first, second));

        List<OrderDto> queue = new KitchenResource(orderService).getQueue();

        assertEquals(2, queue.size());
        assertEquals("P-0001", queue.get(0).getPickupNumber());
        assertEquals(OrderStatus.PREPARING, queue.get(0).getStatus());
        assertEquals("P-0002", queue.get(1).getPickupNumber());
        assertEquals(OrderStatus.READY, queue.get(1).getStatus());
        assertEquals(2, queue.get(1).getItems().get(0).getQuantity());
    }
}
