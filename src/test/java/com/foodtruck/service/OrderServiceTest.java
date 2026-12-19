package com.foodtruck.service;

import com.foodtruck.entity.MenuItem;
import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderItem;
import com.foodtruck.entity.OrderStatus;
import com.foodtruck.repository.MenuItemRepository;
import com.foodtruck.repository.OrderRepository;
import jakarta.ejb.ApplicationException;
import jakarta.enterprise.event.Event;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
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

    @Mock
    private Event<OrderReadyEvent> readyEvents;

    private OrderService orderService;
    private Cart cart;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, menuItemRepository,
                pickupNumberGenerator, readyEvents);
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

    private static Order order(long id, String pickupNumber, OrderStatus status, long version) {
        Order order = new Order();
        order.setId(id);
        order.setPickupNumber(pickupNumber);
        order.setStatus(status);
        order.setVersion(version);
        return order;
    }

    @Test
    void changeStatusToPreparingFlushesAndDoesNotFireReadyEvent() {
        Order order = order(5L, "P-0005", OrderStatus.RECEIVED, 0L);
        when(orderRepository.findById(5L)).thenReturn(order);

        Order result = orderService.changeStatus(5L, OrderStatus.PREPARING, 0L);

        assertSame(order, result);
        assertEquals(OrderStatus.PREPARING, order.getStatus());
        verify(orderRepository).flush();
        verifyNoInteractions(readyEvents);
    }

    @Test
    void changeStatusToReadyFlushesThenFiresOneReadyEvent() {
        Order order = order(7L, "P-0007", OrderStatus.PREPARING, 4L);
        when(orderRepository.findById(7L)).thenReturn(order);

        orderService.changeStatus(7L, OrderStatus.READY, 4L);

        assertEquals(OrderStatus.READY, order.getStatus());
        InOrder ordered = inOrder(orderRepository, readyEvents);
        ordered.verify(orderRepository).flush();
        ordered.verify(readyEvents).fire(new OrderReadyEvent(7L, "P-0007"));
    }

    @Test
    void changeStatusToCollectedDoesNotFireReadyEvent() {
        Order order = order(8L, "P-0008", OrderStatus.READY, 2L);
        when(orderRepository.findById(8L)).thenReturn(order);

        orderService.changeStatus(8L, OrderStatus.COLLECTED, 2L);

        assertEquals(OrderStatus.COLLECTED, order.getStatus());
        verify(orderRepository).flush();
        verifyNoInteractions(readyEvents);
    }

    @Test
    void changeStatusToCancelledFromReceivedDoesNotFireReadyEvent() {
        Order order = order(9L, "P-0009", OrderStatus.RECEIVED, 0L);
        when(orderRepository.findById(9L)).thenReturn(order);

        orderService.changeStatus(9L, OrderStatus.CANCELLED, 0L);

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verify(orderRepository).flush();
        verifyNoInteractions(readyEvents);
    }

    @Test
    void changeStatusRejectsStaleExpectedVersion() {
        Order order = order(10L, "P-0010", OrderStatus.RECEIVED, 2L);
        when(orderRepository.findById(10L)).thenReturn(order);

        ConflictException error = assertThrows(ConflictException.class,
                () -> orderService.changeStatus(10L, OrderStatus.PREPARING, 1L));

        assertTrue(error.getMessage().contains("P-0010"));
        assertTrue(error.getMessage().contains("Reload"));
        assertEquals(OrderStatus.RECEIVED, order.getStatus());
        verify(orderRepository, never()).flush();
        verifyNoInteractions(readyEvents);
    }

    @Test
    void changeStatusRejectsIllegalTransitionAndLeavesStatusUnchanged() {
        Order order = order(11L, "P-0011", OrderStatus.PREPARING, 0L);
        when(orderRepository.findById(11L)).thenReturn(order);

        ConflictException error = assertThrows(ConflictException.class,
                () -> orderService.changeStatus(11L, OrderStatus.COLLECTED, 0L));

        assertTrue(error.getMessage().contains("P-0011"));
        assertTrue(error.getMessage().contains("PREPARING"));
        assertTrue(error.getMessage().contains("COLLECTED"));
        assertEquals(OrderStatus.PREPARING, order.getStatus());
        verify(orderRepository, never()).flush();
        verifyNoInteractions(readyEvents);
    }

    @Test
    void changeStatusTurnsOptimisticLockFailureIntoConflictAndFiresNoEvent() {
        Order order = order(12L, "P-0012", OrderStatus.PREPARING, 1L);
        when(orderRepository.findById(12L)).thenReturn(order);
        doThrow(new OptimisticLockException("simultaneous update"))
                .when(orderRepository).flush();

        ConflictException error = assertThrows(ConflictException.class,
                () -> orderService.changeStatus(12L, OrderStatus.READY, 1L));

        assertTrue(error.getMessage().contains("P-0012"));
        assertTrue(error.getMessage().contains("Reload"));
        assertTrue(error.getCause() instanceof OptimisticLockException);
        verifyNoInteractions(readyEvents);
    }

    @Test
    void changeStatusRejectsUnknownOrder() {
        when(orderRepository.findById(99L)).thenReturn(null);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> orderService.changeStatus(99L, OrderStatus.PREPARING, 0L));

        assertTrue(error.getMessage().contains("99"));
        verify(orderRepository, never()).flush();
        verifyNoInteractions(readyEvents);
    }

    @Test
    void changeStatusRejectsNullArguments() {
        assertThrows(IllegalArgumentException.class,
                () -> orderService.changeStatus(null, OrderStatus.PREPARING, 0L));
        assertThrows(IllegalArgumentException.class,
                () -> orderService.changeStatus(1L, null, 0L));
        assertThrows(IllegalArgumentException.class,
                () -> orderService.changeStatus(1L, OrderStatus.PREPARING, null));

        verifyNoInteractions(orderRepository, readyEvents);
    }

    @Test
    void conflictExceptionIsMarkedToRollBackTheTransaction() {
        ApplicationException annotation = ConflictException.class.getAnnotation(ApplicationException.class);

        assertNotNull(annotation);
        assertTrue(annotation.rollback());
    }
}
