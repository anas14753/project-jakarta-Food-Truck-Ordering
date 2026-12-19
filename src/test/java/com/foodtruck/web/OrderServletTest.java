package com.foodtruck.web;

import com.foodtruck.entity.Order;
import com.foodtruck.service.Cart;
import com.foodtruck.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServletTest {

    @Mock
    private OrderService orderService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession session;

    private OrderServlet servlet() {
        OrderServlet servlet = new OrderServlet();
        servlet.setOrderService(orderService);
        return servlet;
    }

    @Test
    void doPostSuccessClearsCartOnlyAfterServiceReturnsAndRedirectsToConfirmation() throws Exception {
        Cart cart = new Cart();
        Order order = new Order();
        order.setPickupNumber("P-0042");
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(CartServlet.CART_ATTRIBUTE)).thenReturn(cart);
        when(request.getParameter("customerName")).thenReturn("Alice");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(orderService.placeOrder(cart, "Alice")).thenReturn(order);

        servlet().doPost(request, response);

        verify(orderService).placeOrder(cart, "Alice");
        verify(session).removeAttribute(CartServlet.CART_ATTRIBUTE);
        verify(response).sendRedirect("/foodtruck/orders/confirmation?number=P-0042");
        verify(session, never()).setAttribute(eq(CartServlet.FLASH_ATTRIBUTE), anyString());
    }

    @Test
    void doPostFailureKeepsCartAndShowsFlashMessageOnCartPage() throws Exception {
        Cart cart = new Cart();
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(CartServlet.CART_ATTRIBUTE)).thenReturn(cart);
        when(request.getParameter("customerName")).thenReturn(null);
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(orderService.placeOrder(cart, null))
                .thenThrow(new IllegalArgumentException("Veggie Burger is currently unavailable."));

        servlet().doPost(request, response);

        verify(session).setAttribute(CartServlet.FLASH_ATTRIBUTE,
                "Veggie Burger is currently unavailable.");
        verify(session, never()).removeAttribute(CartServlet.CART_ATTRIBUTE);
        verify(response).sendRedirect("/foodtruck/cart");
    }

    @Test
    void doPostWithNoCartInSessionUsesEmptyCartSoServiceRejectsIt() throws Exception {
        Order order = new Order();
        order.setPickupNumber("P-0001");
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(CartServlet.CART_ATTRIBUTE)).thenReturn(null);
        when(request.getParameter("customerName")).thenReturn(null);
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(orderService.placeOrder(any(Cart.class), isNull())).thenReturn(order);

        servlet().doPost(request, response);

        ArgumentCaptor<Cart> cartCaptor = ArgumentCaptor.forClass(Cart.class);
        verify(orderService).placeOrder(cartCaptor.capture(), isNull());
        assertTrue(cartCaptor.getValue().isEmpty());
        verify(session).removeAttribute(CartServlet.CART_ATTRIBUTE);
        verify(response).sendRedirect("/foodtruck/orders/confirmation?number=P-0001");
    }

    @Test
    void doGetRedirectsToStatusPage() throws Exception {
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet().doGet(request, response);

        verify(response).sendRedirect("/foodtruck/orders/status");
    }
}
