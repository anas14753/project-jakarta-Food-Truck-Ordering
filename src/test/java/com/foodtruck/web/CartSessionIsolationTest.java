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
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Simulates two browsers (two HTTP sessions) adding the same item: each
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

        CartServlet servlet = new CartServlet();
        servlet.setCartService(new CartService(repository));

        Map<String, Object> browserA = new HashMap<>();
        Map<String, Object> browserB = new HashMap<>();
        HttpServletRequest requestA = addRequest(session(browserA), "1", "2");
        HttpServletRequest requestB = addRequest(session(browserB), "1", "3");
        HttpServletResponse responseA = mock(HttpServletResponse.class);
        HttpServletResponse responseB = mock(HttpServletResponse.class);

        servlet.doPost(requestA, responseA);
        servlet.doPost(requestB, responseB);

        Cart cartA = (Cart) browserA.get(CartServlet.CART_ATTRIBUTE);
        Cart cartB = (Cart) browserB.get(CartServlet.CART_ATTRIBUTE);
        assertNotNull(cartA);
        assertNotNull(cartB);
        assertNotSame(cartA, cartB);
        assertEquals(2, cartA.getQuantity(1L));
        assertEquals(3, cartB.getQuantity(1L));
        verify(responseA).sendRedirect("/foodtruck/cart");
        verify(responseB).sendRedirect("/foodtruck/cart");
    }

    private static HttpSession session(Map<String, Object> attributes) {
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute(anyString()))
                .thenAnswer(invocation -> attributes.get(invocation.getArgument(0)));
        doAnswer(invocation -> {
            attributes.put(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(session).setAttribute(anyString(), any());
        doAnswer(invocation -> {
            attributes.remove(invocation.getArgument(0));
            return null;
        }).when(session).removeAttribute(anyString());
        return session;
    }

    private static HttpServletRequest addRequest(HttpSession session, String itemId, String quantity) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getSession()).thenReturn(session);
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getParameter("action")).thenReturn("add");
        when(request.getParameter("itemId")).thenReturn(itemId);
        when(request.getParameter("quantity")).thenReturn(quantity);
        return request;
    }
}
