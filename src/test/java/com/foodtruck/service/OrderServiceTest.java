package com.foodtruck.service;

import com.foodtruck.entity.MenuItem;
import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderItem;
import com.foodtruck.entity.OrderStatus;
import com.foodtruck.repository.MenuItemRepository;
import com.foodtruck.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private MenuItemRepository menuItemRepository;

    @Mock
    private PickupNumberGenerator pickupNumberGenerator;

    private OrderService orderService;
    private Cart cart;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, menuItemRepository, pickupNumberGenerator);
        cart = new Cart();
    }

    private static MenuItem item(long id, String name, String price, boolean available) {
        MenuItem item = new MenuItem();
        item.setId(id);
        item.setName(name);
        item.setPrice(new BigDecimal(price));
        item.setAvailable(available);
        return item;
    }

    private void stubPickupNumberAndSave(String pickupNumber) {
        when(pickupNumberGenerator.nextPickupNumber()).thenReturn(pickupNumber);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void placeOrderRejectsEmptyCart() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> orderService.placeOrder(cart, "Alice"));

        assertTrue(error.getMessage().toLowerCase().contains("empty"));
        verifyNoInteractions(menuItemRepository, pickupNumberGenerator);
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void placeOrderRejectsUnavailableItemAndLeavesCartUntouched() {
        cart.setQuantity(3L, 1);
        when(menuItemRepository.findById(3L))
                .thenReturn(item(3L, "Veggie Burger", "8.00", false));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> orderService.placeOrder(cart, "Alice"));

        assertTrue(error.getMessage().contains("Veggie Burger"));
        assertTrue(error.getMessage().contains("unavailable"));
        verifyNoInteractions(pickupNumberGenerator);
        verify(orderRepository, never()).save(any(Order.class));
        assertEquals(1, cart.getQuantity(3L));
    }

    @Test
    void placeOrderRejectsItemThatIsNoLongerOnTheMenu() {
        cart.setQuantity(99L, 1);
        when(menuItemRepository.findById(99L)).thenReturn(null);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> orderService.placeOrder(cart, "Alice"));

        assertTrue(error.getMessage().contains("no longer on the menu"));
        verifyNoInteractions(pickupNumberGenerator);
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void placeOrderComputesTotalFromDatabasePricesAndBuildsRegisteredOrder() {
        cart.setQuantity(1L, 2);
        cart.setQuantity(4L, 3);
        when(menuItemRepository.findById(1L))
                .thenReturn(item(1L, "Classic Burger", "8.50", true));
        when(menuItemRepository.findById(4L))
                .thenReturn(item(4L, "Fries", "3.50", true));
        stubPickupNumberAndSave("P-0012");

        Order order = orderService.placeOrder(cart, "  Alice  ");

        assertEquals("P-0012", order.getPickupNumber());
        assertEquals(OrderStatus.RECEIVED, order.getStatus());
        assertEquals("Alice", order.getCustomerName());
        assertEquals(0, new BigDecimal("27.50").compareTo(order.getTotalAmount()));
        assertEquals(2, order.getItems().size());

        OrderItem burger = order.getItems().get(0);
        assertEquals("Classic Burger", burger.getItemName());
        assertEquals(0, new BigDecimal("8.50").compareTo(burger.getUnitPrice()));
        assertEquals(2, burger.getQuantity());
        assertEquals(0, new BigDecimal("17.00").compareTo(burger.getLineTotal()));

        OrderItem fries = order.getItems().get(1);
        assertEquals("Fries", fries.getItemName());
        assertEquals(3, fries.getQuantity());
        assertEquals(0, new BigDecimal("10.50").compareTo(fries.getLineTotal()));

        verify(orderRepository).save(order);
    }

    @Test
    void placeOrderTrimsBlankCustomerNameToNull() {
        cart.setQuantity(4L, 1);
        when(menuItemRepository.findById(4L))
                .thenReturn(item(4L, "Fries", "3.50", true));
        stubPickupNumberAndSave("P-0003");

        Order order = orderService.placeOrder(cart, "   ");

        assertNull(order.getCustomerName());
        assertEquals("P-0003", order.getPickupNumber());
    }

    @Test
    void placeOrderRejectsTooLongCustomerName() {
        cart.setQuantity(4L, 1);
        String longName = "a".repeat(OrderService.MAX_CUSTOMER_NAME_LENGTH + 1);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> orderService.placeOrder(cart, longName));

        assertTrue(error.getMessage().contains("at most"));
        verifyNoInteractions(menuItemRepository, pickupNumberGenerator);
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void findByPickupNumberReturnsNullForBlankOrUnknownNumber() {
        assertNull(orderService.findByPickupNumber("   "));
        verifyNoInteractions(orderRepository);

        when(orderRepository.findByPickupNumber("P-9999")).thenReturn(null);
        assertNull(orderService.findByPickupNumber("  p-9999 "));
        verify(orderRepository).findByPickupNumber("P-9999");
    }

    @Test
    void findByPickupNumberNormalizesCaseAndWhitespace() {
        Order order = new Order();
        when(orderRepository.findByPickupNumber("P-0004")).thenReturn(order);

        assertSame(order, orderService.findByPickupNumber(" p-0004 "));
    }
}
