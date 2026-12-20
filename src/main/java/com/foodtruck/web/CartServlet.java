package com.foodtruck.web;

import com.foodtruck.service.Cart;
import com.foodtruck.service.CartService;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Session cart. GET shows the cart; every POST changes it and then redirects
 * back to GET /cart (Post/Redirect/Get) so refreshing never repeats a change.
 */
@WebServlet(name = "CartServlet", urlPatterns = {"/cart"})
public class CartServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String VIEW = "/WEB-INF/views/cart.jsp";
    static final String CART_ATTRIBUTE = "cart";
    static final String FLASH_ATTRIBUTE = "cartFlash";

    @Inject
    private CartService cartService;

    void setCartService(CartService cartService) {
        this.cartService = cartService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        Cart cart = getOrCreateCart(session);
        AuthSession.csrfToken(request, true);

        request.setAttribute("cartView", cartService.getCart(cart));

        Object message = session.getAttribute(FLASH_ATTRIBUTE);
        if (message != null) {
            request.setAttribute("message", message);
            session.removeAttribute(FLASH_ATTRIBUTE);
        }

        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession();
        Cart cart = getOrCreateCart(session);

        String message;
        try {
            String action = request.getParameter("action");
            if ("add".equals(action)) {
                cartService.addItem(cart, parseItemId(request), parseQuantity(request));
                message = "Item added to your cart.";
            } else if ("update".equals(action)) {
                cartService.updateQuantity(cart, parseItemId(request), parseQuantity(request));
                message = "Cart updated.";
            } else if ("remove".equals(action)) {
                cartService.removeItem(cart, parseItemId(request));
                message = "Item removed from your cart.";
            } else {
                throw new IllegalArgumentException("Unknown cart action.");
            }
        } catch (IllegalArgumentException e) {
            message = e.getMessage();
        }

        session.setAttribute(FLASH_ATTRIBUTE, message);
        response.sendRedirect(request.getContextPath() + "/cart");
    }

    private static Cart getOrCreateCart(HttpSession session) {
        Object existing = session.getAttribute(CART_ATTRIBUTE);
        if (existing instanceof Cart cart) {
            return cart;
        }
        Cart cart = new Cart();
        session.setAttribute(CART_ATTRIBUTE, cart);
        return cart;
    }

    private static Long parseItemId(HttpServletRequest request) {
        String raw = request.getParameter("itemId");
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Please choose a menu item.");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Please choose a menu item.");
        }
    }

    private static int parseQuantity(HttpServletRequest request) {
        String raw = request.getParameter("quantity");
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(
                    "Quantity must be between " + CartService.MIN_QUANTITY
                            + " and " + CartService.MAX_QUANTITY + ".");
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Quantity must be between " + CartService.MIN_QUANTITY
                            + " and " + CartService.MAX_QUANTITY + ".");
        }
    }
}
