package com.foodtruck.web;

import com.foodtruck.entity.MenuItem;
import com.foodtruck.repository.MenuItemRepository;
import com.foodtruck.service.Cart;
import com.foodtruck.service.CartService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Simulates two browsers (two CDI session contexts) adding the same item: each
 * session must keep its own independent cart.
 */
class CartSessionIsolationTest {

    @Test
    void twoBrowsersKeepSeparateCarts() throws Exception {
        MenuItemRepository repository = mock(MenuItemRepository.class);
        MenuItem burger = new MenuItem();
        burger.setId(1L);
        burger.setName("Classic Burger");
        burger.setPrice(new BigDecimal("8.50"));
        burger.setAvailable(true);
        when(repository.findById(1L)).thenReturn(burger);

        CartService service = new CartService(repository);
        Cart cartA = new Cart();
        Cart cartB = new Cart();

        CartServlet servletA = new CartServlet();
        servletA.setCartService(service);
        servletA.setCart(cartA);
        CartServlet servletB = new CartServlet();
        servletB.setCartService(service);
        servletB.setCart(cartB);

        HttpServletResponse responseA = mock(HttpServletResponse.class);
        HttpServletResponse responseB = mock(HttpServletResponse.class);

        servletA.doPost(addRequest("2"), responseA);
        servletB.doPost(addRequest("3"), responseB);

        assertNotSame(cartA, cartB);
        assertEquals(2, cartA.getQuantity(1L));
        assertEquals(3, cartB.getQuantity(1L));
        verify(responseA).sendRedirect("/foodtruck/cart");
        verify(responseB).sendRedirect("/foodtruck/cart");
    }

    private static HttpServletRequest addRequest(String quantity) {
        HttpSession session = mock(HttpSession.class);
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getSession()).thenReturn(session);
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getParameter("action")).thenReturn("add");
        when(request.getParameter("itemId")).thenReturn("1");
        when(request.getParameter("quantity")).thenReturn(quantity);
        return request;
    }
}
