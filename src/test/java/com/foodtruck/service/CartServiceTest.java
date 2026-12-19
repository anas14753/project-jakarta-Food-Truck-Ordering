package com.foodtruck.service;

import com.foodtruck.entity.MenuItem;
import com.foodtruck.repository.MenuItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private MenuItemRepository menuItemRepository;

    private CartService cartService;
    private Cart cart;

    @BeforeEach
    void setUp() {
        cartService = new CartService(menuItemRepository);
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

    @Test
    void totalIsSumOfDatabasePriceTimesQuantity() {
        when(menuItemRepository.findById(1L))
                .thenReturn(item(1L, "Classic Burger", "8.50", true));
        when(menuItemRepository.findById(4L))
                .thenReturn(item(4L, "Fries", "3.50", true));

        cartService.addItem(cart, 1L, 2);
        cartService.addItem(cart, 4L, 3);

        CartView view = cartService.getCart(cart);

        assertEquals(2, view.getLines().size());
        CartLine burgerLine = view.getLines().get(0);
        assertEquals("Classic Burger", burgerLine.getName());
        assertEquals(0, new BigDecimal("8.50").compareTo(burgerLine.getUnitPrice()));
        assertEquals(2, burgerLine.getQuantity());
        assertEquals(0, new BigDecimal("17.00").compareTo(burgerLine.getLineTotal()));
        assertEquals(0, new BigDecimal("10.50").compareTo(view.getLines().get(1).getLineTotal()));
        assertEquals(0, new BigDecimal("27.50").compareTo(view.getTotal()));
        assertFalse(view.isEmpty());
    }

    @Test
    void pricesAreReadFromDatabaseEveryTimeNotStoredInCart() {
        MenuItem burger = item(1L, "Classic Burger", "8.50", true);
        when(menuItemRepository.findById(1L)).thenReturn(burger);

        cartService.addItem(cart, 1L, 2);
        assertEquals(0, new BigDecimal("17.00").compareTo(cartService.getCart(cart).getTotal()));

        burger.setPrice(new BigDecimal("9.99"));
        assertEquals(0, new BigDecimal("19.98").compareTo(cartService.getCart(cart).getTotal()));
    }

    @Test
    void addAcceptsOneAndTwentyButRejectsZeroAndTwentyOne() {
        when(menuItemRepository.findById(1L))
                .thenReturn(item(1L, "Classic Burger", "8.50", true));

        assertThrows(IllegalArgumentException.class, () -> cartService.addItem(cart, 1L, 0));
        assertThrows(IllegalArgumentException.class, () -> cartService.addItem(cart, 1L, -1));
        assertThrows(IllegalArgumentException.class, () -> cartService.addItem(cart, 1L, 21));
        assertTrue(cart.isEmpty());

        cartService.addItem(cart, 1L, 20);
        assertEquals(20, cart.getQuantity(1L));

        Cart otherCart = new Cart();
        cartService.addItem(otherCart, 1L, 1);
        assertEquals(1, otherCart.getQuantity(1L));
    }

    @Test
    void addRejectsWhenCombinedQuantityWouldExceedTwenty() {
        when(menuItemRepository.findById(1L))
                .thenReturn(item(1L, "Classic Burger", "8.50", true));

        cartService.addItem(cart, 1L, 15);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> cartService.addItem(cart, 1L, 6));
        assertTrue(error.getMessage().contains("20"));
        assertEquals(15, cart.getQuantity(1L));

        cartService.addItem(cart, 1L, 5);
        assertEquals(20, cart.getQuantity(1L));
    }

    @Test
    void addRejectsUnavailableItem() {
        when(menuItemRepository.findById(3L))
                .thenReturn(item(3L, "Veggie Burger", "8.00", false));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> cartService.addItem(cart, 3L, 1));
        assertTrue(error.getMessage().contains("unavailable"));
        assertTrue(cart.isEmpty());
    }

    @Test
    void updateChangesQuantityAndEnforcesLimitsAndCartMembership() {
        when(menuItemRepository.findById(1L))
                .thenReturn(item(1L, "Classic Burger", "8.50", true));
        cartService.addItem(cart, 1L, 2);

        cartService.updateQuantity(cart, 1L, 5);
        assertEquals(5, cart.getQuantity(1L));
        assertEquals(0, new BigDecimal("42.50").compareTo(cartService.getCart(cart).getTotal()));

        assertThrows(IllegalArgumentException.class, () -> cartService.updateQuantity(cart, 1L, 0));
        assertThrows(IllegalArgumentException.class, () -> cartService.updateQuantity(cart, 1L, 21));
        assertThrows(IllegalArgumentException.class, () -> cartService.updateQuantity(cart, 99L, 1));
        assertEquals(5, cart.getQuantity(1L));
    }

    @Test
    void removeDeletesOneLineAndRecalculatesTotal() {
        when(menuItemRepository.findById(1L))
                .thenReturn(item(1L, "Classic Burger", "8.50", true));
        when(menuItemRepository.findById(4L))
                .thenReturn(item(4L, "Fries", "3.50", true));
        cartService.addItem(cart, 1L, 2);
        cartService.addItem(cart, 4L, 3);

        cartService.removeItem(cart, 1L);

        CartView view = cartService.getCart(cart);
        assertEquals(1, view.getLines().size());
        assertEquals("Fries", view.getLines().get(0).getName());
        assertEquals(0, new BigDecimal("10.50").compareTo(view.getTotal()));

        cartService.removeItem(cart, 4L);
        assertTrue(cartService.getCart(cart).isEmpty());
        assertEquals(0, BigDecimal.ZERO.compareTo(cartService.getCart(cart).getTotal()));
    }
}
