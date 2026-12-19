package com.foodtruck.web;

import com.foodtruck.entity.Order;
import com.foodtruck.service.Cart;
import com.foodtruck.service.OrderService;
import jakarta.inject.Inject;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Places the order from the session cart (POST /orders). On success the cart
 * is removed only after OrderService has committed the order, then the browser
 * is redirected to the confirmation page (Post/Redirect/Get).
 */
@WebServlet(name = "OrderServlet", urlPatterns = {"/orders"})
public class OrderServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String CONFIRMATION_PATH = "/orders/confirmation";
    static final String STATUS_PATH = "/orders/status";

    @Inject
    private OrderService orderService;

    void setOrderService(OrderService orderService) {
        this.orderService = orderService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.sendRedirect(request.getContextPath() + STATUS_PATH);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession();
        Object existing = session.getAttribute(CartServlet.CART_ATTRIBUTE);
        Cart cart = existing instanceof Cart existingCart ? existingCart : new Cart();

        try {
            Order order = orderService.placeOrder(cart, request.getParameter("customerName"));
            session.removeAttribute(CartServlet.CART_ATTRIBUTE);
            String number = URLEncoder.encode(order.getPickupNumber(), StandardCharsets.UTF_8);
            response.sendRedirect(request.getContextPath() + CONFIRMATION_PATH + "?number=" + number);
        } catch (IllegalArgumentException e) {
            session.setAttribute(CartServlet.FLASH_ATTRIBUTE, e.getMessage());
            response.sendRedirect(request.getContextPath() + "/cart");
        }
    }
}
