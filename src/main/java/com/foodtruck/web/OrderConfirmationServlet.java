package com.foodtruck.web;

import com.foodtruck.entity.Order;
import com.foodtruck.service.OrderService;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Confirmation page shown right after a successful order placement:
 * GET /orders/confirmation?number=P-0001.
 */
@WebServlet(name = "OrderConfirmationServlet", urlPatterns = {"/orders/confirmation"})
public class OrderConfirmationServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String VIEW = "/WEB-INF/views/order-confirmation.jsp";

    @Inject
    private OrderService orderService;

    void setOrderService(OrderService orderService) {
        this.orderService = orderService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String rawNumber = request.getParameter("number");
        if (rawNumber == null || rawNumber.isBlank()) {
            response.sendRedirect(request.getContextPath() + OrderServlet.STATUS_PATH);
            return;
        }
        String number = rawNumber.trim();
        Order order = orderService.findByPickupNumber(number);
        if (order == null) {
            String encoded = URLEncoder.encode(number, StandardCharsets.UTF_8);
            response.sendRedirect(request.getContextPath() + OrderServlet.STATUS_PATH + "?number=" + encoded);
            return;
        }
        request.setAttribute("order", new PublicOrderView(order));
        request.getRequestDispatcher(VIEW).forward(request, response);
    }
}
