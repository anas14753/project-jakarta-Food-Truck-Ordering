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

/**
 * Customer order lookup by pickup number: GET /orders/status?number=P-0001.
 * An unknown or blank number still renders the page with a clean message.
 */
@WebServlet(name = "OrderStatusServlet", urlPatterns = {WebPaths.ORDER_STATUS})
public class OrderStatusServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String VIEW = "/WEB-INF/views/order-status.jsp";

    @Inject
    private OrderService orderService;

    void setOrderService(OrderService orderService) {
        this.orderService = orderService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String rawNumber = request.getParameter("number");
        if (rawNumber != null && !rawNumber.isBlank()) {
            String number = rawNumber.trim();
            Order order = orderService.findByPickupNumber(number);
            if (order == null) {
                request.setAttribute("error",
                        "No order found for pickup number \"" + number + "\".");
            } else {
                request.setAttribute("order", new PublicOrderView(order));
            }
            request.setAttribute("number", number);
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }
}
