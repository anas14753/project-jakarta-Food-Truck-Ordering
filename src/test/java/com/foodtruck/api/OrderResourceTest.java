package com.foodtruck.api;

import com.foodtruck.entity.MenuItem;
import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderItem;
import com.foodtruck.entity.OrderStatus;
import com.foodtruck.service.Cart;
import com.foodtruck.service.CartService;
import com.foodtruck.service.ConflictException;
import com.foodtruck.service.NotFoundException;
import com.foodtruck.service.OrderService;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderResourceTest {

    @Mock
    private CartService cartService;

    @Mock
    private OrderService orderService;

    private OrderResource resource;

    @BeforeEach
    void setUp() {
        resource = new OrderResource(cartService, orderService);
    }

    private static Order order(long id, String pickupNumber, OrderStatus status, long version) {
        MenuItem burger = new MenuItem();
        burger.setId(1L);
        burger.setName("Classic Burger");
        burger.setPrice(new BigDecimal("8.50"));

        Order order = new Order();
        order.setId(id);
        order.setPickupNumber(pickupNumber);
        order.setCustomerName("Alice");
        order.setStatus(status);
        order.setVersion(version);
        order.addItem(new OrderItem(burger, 2));
        order.setTotalAmount(new BigDecimal("17.00"));
        return order;
    }

    @Test
    void placeOrderBuildsCartThroughCartServiceAndReturns201WithLocation() {
        CreateOrderItemRequest burger = new CreateOrderItemRequest();
        burger.setItemId(1L);
        burger.setQuantity(2);
        CreateOrderItemRequest fries = new CreateOrderItemRequest();
        fries.setItemId(4L);
        fries.setQuantity(1);
        CreateOrderRequest request = new CreateOrderRequest();
        request.setCustomerName("Alice");
        request.setItems(List.of(burger, fries));

        Order placed = order(10L, "P-0010", OrderStatus.RECEIVED, 0L);
        when(orderService.placeOrder(any(Cart.class), eq("Alice"))).thenReturn(placed);

        Response response = resource.placeOrder(request);

        assertEquals(201, response.getStatus());
        assertEquals("/api/orders/P-0010", response.getLocation().toString());
        OrderDto body = assertInstanceOf(OrderDto.class, response.getEntity());
        assertEquals("P-0010", body.getPickupNumber());
        assertEquals(OrderStatus.RECEIVED, body.getStatus());
        assertEquals(new BigDecimal("17.00"), body.getTotalAmount());
        assertEquals(1, body.getItems().size());
        assertEquals("Classic Burger", body.getItems().get(0).getItemName());

        verify(cartService).addItem(any(Cart.class), eq(1L), eq(2));
        verify(cartService).addItem(any(Cart.class), eq(4L), eq(1));
        verify(orderService).placeOrder(any(Cart.class), eq("Alice"));
    }

    @Test
    void placeOrderRejectsMissingBodyAndMissingLineFields() {
        assertThrows(IllegalArgumentException.class, () -> resource.placeOrder(null));

        CreateOrderItemRequest noQuantity = new CreateOrderItemRequest();
        noQuantity.setItemId(1L);
        CreateOrderRequest request = new CreateOrderRequest();
        request.setItems(List.of(noQuantity));
        assertThrows(IllegalArgumentException.class, () -> resource.placeOrder(request));
        verifyNoInteractions(cartService, orderService);
    }

    @Test
    void placeOrderWithNoItemsStillUsesTheServiceEmptyCartRule() {
        CreateOrderRequest noItems = new CreateOrderRequest();
        when(orderService.placeOrder(any(Cart.class), eq(null)))
                .thenThrow(new IllegalArgumentException("Your cart is empty."));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> resource.placeOrder(noItems));

        assertEquals("Your cart is empty.", error.getMessage());
        verifyNoInteractions(cartService);
    }

    @Test
    void getOrderReturnsOnlyPublicPickupFieldsAndItems() {
        when(orderService.findByPickupNumber("P-0010"))
                .thenReturn(order(10L, "P-0010", OrderStatus.PREPARING, 1L));

        PublicOrderDto result = resource.getOrder("P-0010");

        assertEquals("P-0010", result.getPickupNumber());
        assertEquals(OrderStatus.PREPARING, result.getStatus());
        assertEquals(1, result.getItems().size());
        assertEquals("Classic Burger", result.getItems().get(0).getItemName());
        assertEquals(new BigDecimal("8.50"), result.getItems().get(0).getUnitPrice());
        assertEquals(2, result.getItems().get(0).getQuantity());
        assertEquals(new BigDecimal("17.00"), result.getItems().get(0).getLineTotal());
    }

    @Test
    void getOrderUnknownNumberThrowsNotFound() {
        when(orderService.findByPickupNumber("P-9999")).thenReturn(null);

        assertThrows(NotFoundException.class, () -> resource.getOrder("P-9999"));
    }

    @Test
    void updateStatusParsesBodyAndDelegatesToOrderService() {
        StatusUpdateRequest request = new StatusUpdateRequest();
        request.setStatus("ready");
        request.setVersion(1L);
        when(orderService.changeStatus(10L, OrderStatus.READY, 1L))
                .thenReturn(order(10L, "P-0010", OrderStatus.READY, 2L));

        OrderDto result = resource.updateStatus("10", request);

        assertEquals(OrderStatus.READY, result.getStatus());
        assertEquals(2L, result.getVersion());
        verify(orderService).changeStatus(10L, OrderStatus.READY, 1L);
    }

    @Test
    void updateStatusRejectsBadIdMissingFieldsAndUnknownStatus() {
        StatusUpdateRequest valid = new StatusUpdateRequest();
        valid.setStatus("READY");
        valid.setVersion(1L);

        assertThrows(IllegalArgumentException.class, () -> resource.updateStatus("abc", valid));
        assertThrows(IllegalArgumentException.class, () -> resource.updateStatus("10", null));

        StatusUpdateRequest noStatus = new StatusUpdateRequest();
        noStatus.setVersion(1L);
        assertThrows(IllegalArgumentException.class, () -> resource.updateStatus("10", noStatus));

        StatusUpdateRequest unknownStatus = new StatusUpdateRequest();
        unknownStatus.setStatus("FLYING");
        unknownStatus.setVersion(1L);
        assertThrows(IllegalArgumentException.class,
                () -> resource.updateStatus("10", unknownStatus));

        StatusUpdateRequest noVersion = new StatusUpdateRequest();
        noVersion.setStatus("READY");
        assertThrows(IllegalArgumentException.class, () -> resource.updateStatus("10", noVersion));

        verifyNoInteractions(orderService);
    }

    @Test
    void updateStatusPropagatesConflict() {
        StatusUpdateRequest request = new StatusUpdateRequest();
        request.setStatus("READY");
        request.setVersion(1L);
        when(orderService.changeStatus(10L, OrderStatus.READY, 1L))
                .thenThrow(new ConflictException("stale version"));

        assertThrows(ConflictException.class, () -> resource.updateStatus("10", request));
    }
}
