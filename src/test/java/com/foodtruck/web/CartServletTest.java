package com.foodtruck.web;

import com.foodtruck.service.Cart;
import com.foodtruck.service.CartLine;
import com.foodtruck.service.CartService;
import com.foodtruck.service.CartView;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServletTest {

    @Mock
    private CartService cartService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession session;

    @Mock
    private RequestDispatcher dispatcher;

    private CartServlet servlet() {
        CartServlet servlet = new CartServlet();
        servlet.setCartService(cartService);
        return servlet;
    }

    @Test
    void doPostAddCallsServiceAndRedirectsToGetCart() throws Exception {
        Cart cart = new Cart();
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(CartServlet.CART_ATTRIBUTE)).thenReturn(cart);
        when(request.getParameter("action")).thenReturn("add");
        when(request.getParameter("itemId")).thenReturn("1");
        when(request.getParameter("quantity")).thenReturn("3");
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet().doPost(request, response);

        verify(cartService).addItem(cart, 1L, 3);
        verify(session).setAttribute(CartServlet.FLASH_ATTRIBUTE, "Item added to your cart.");
        verify(response).sendRedirect("/foodtruck/cart");
        verify(request, never()).getRequestDispatcher(anyString());
    }

    @Test
    void doPostCreatesCartInSessionWhenMissing() throws Exception {
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(CartServlet.CART_ATTRIBUTE)).thenReturn(null);
        when(request.getParameter("action")).thenReturn("add");
        when(request.getParameter("itemId")).thenReturn("1");
        when(request.getParameter("quantity")).thenReturn("2");
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet().doPost(request, response);

        ArgumentCaptor<Cart> cartCaptor = ArgumentCaptor.forClass(Cart.class);
        verify(session).setAttribute(eq(CartServlet.CART_ATTRIBUTE), cartCaptor.capture());
        assertNotNull(cartCaptor.getValue());
        verify(cartService).addItem(cartCaptor.getValue(), 1L, 2);
    }

    @Test
    void doPostUpdateAndRemoveDispatchToService() throws Exception {
        Cart cart = new Cart();
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(CartServlet.CART_ATTRIBUTE)).thenReturn(cart);
        when(request.getContextPath()).thenReturn("/foodtruck");

        when(request.getParameter("action")).thenReturn("update");
        when(request.getParameter("itemId")).thenReturn("4");
        when(request.getParameter("quantity")).thenReturn("5");

        servlet().doPost(request, response);
        verify(cartService).updateQuantity(cart, 4L, 5);
        verify(session).setAttribute(CartServlet.FLASH_ATTRIBUTE, "Cart updated.");

        when(request.getParameter("action")).thenReturn("remove");
        servlet().doPost(request, response);
        verify(cartService).removeItem(cart, 4L);
        verify(session).setAttribute(CartServlet.FLASH_ATTRIBUTE, "Item removed from your cart.");
    }

    @Test
    void doPostServiceErrorBecomesFlashMessageAndStillRedirects() throws Exception {
        Cart cart = new Cart();
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(CartServlet.CART_ATTRIBUTE)).thenReturn(cart);
        when(request.getParameter("action")).thenReturn("add");
        when(request.getParameter("itemId")).thenReturn("1");
        when(request.getParameter("quantity")).thenReturn("21");
        when(request.getContextPath()).thenReturn("/foodtruck");
        org.mockito.Mockito.doThrow(new IllegalArgumentException("Quantity must be between 1 and 20."))
                .when(cartService).addItem(cart, 1L, 21);

        servlet().doPost(request, response);

        verify(session).setAttribute(CartServlet.FLASH_ATTRIBUTE, "Quantity must be between 1 and 20.");
        verify(response).sendRedirect("/foodtruck/cart");
    }

    @Test
    void doPostMalformedQuantityDoesNotCallService() throws Exception {
        Cart cart = new Cart();
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(CartServlet.CART_ATTRIBUTE)).thenReturn(cart);
        when(request.getParameter("action")).thenReturn("add");
        when(request.getParameter("itemId")).thenReturn("1");
        when(request.getParameter("quantity")).thenReturn("abc");
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet().doPost(request, response);

        verify(cartService, never()).addItem(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyInt());
        verify(session).setAttribute(CartServlet.FLASH_ATTRIBUTE, "Quantity must be between 1 and 20.");
        verify(response).sendRedirect("/foodtruck/cart");
    }

    @Test
    void doGetSetsCartViewShowsFlashOnceAndForwards() throws Exception {
        Cart cart = new Cart();
        CartLine line = new CartLine(1L, "Classic Burger", new BigDecimal("8.50"), 2, new BigDecimal("17.00"));
        CartView view = new CartView(List.of(line), new BigDecimal("17.00"));

        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(CartServlet.CART_ATTRIBUTE)).thenReturn(cart);
        when(cartService.getCart(cart)).thenReturn(view);
        when(session.getAttribute(CartServlet.FLASH_ATTRIBUTE)).thenReturn("Item added to your cart.");
        when(request.getSession(true)).thenReturn(session);
        when(session.getAttribute(AuthSession.CSRF_TOKEN)).thenReturn(null);
        when(request.getRequestDispatcher(CartServlet.VIEW)).thenReturn(dispatcher);

        servlet().doGet(request, response);

        verify(request).setAttribute("cartView", view);
        verify(request).setAttribute("message", "Item added to your cart.");
        verify(session).removeAttribute(CartServlet.FLASH_ATTRIBUTE);
        verify(session).setAttribute(eq(AuthSession.CSRF_TOKEN), anyString());
        verify(dispatcher).forward(request, response);
    }
}
