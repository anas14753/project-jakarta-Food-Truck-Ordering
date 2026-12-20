package com.foodtruck.web;

import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderStatus;
import com.foodtruck.service.ConflictException;
import com.foodtruck.service.OrderService;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * Kitchen dashboard. GET shows active orders oldest first; POST asks
 * OrderService to change one order's status, stores a flash message (success
 * or conflict), and redirects back to GET /kitchen (Post/Redirect/Get).
 */
@WebServlet(name = "KitchenServlet", urlPatterns = {WebPaths.KITCHEN})
public class KitchenServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String VIEW = "/WEB-INF/views/kitchen.jsp";
    static final String FLASH_ATTRIBUTE = "kitchenFlash";
    static final String QUEUE_ATTRIBUTE = "orders";

    @Inject
    private OrderService orderService;

    void setOrderService(OrderService orderService) {
        this.orderService = orderService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        List<KitchenOrderView> queue = orderService.findKitchenQueue().stream()
                .map(KitchenOrderView::new)
                .toList();
        request.setAttribute(QUEUE_ATTRIBUTE, queue);

        HttpSession session = request.getSession(false);
        if (session != null) {
            Object message = session.getAttribute(FLASH_ATTRIBUTE);
            if (message != null) {
                request.setAttribute("message", message);
                session.removeAttribute(FLASH_ATTRIBUTE);
            }
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String message;
        try {
            Long orderId = parseLong(request.getParameter("orderId"), "Order id");
            Long version = parseLong(request.getParameter("version"), "Version");
            OrderStatus target = parseStatus(request.getParameter("targetStatus"));
            Order changed = orderService.changeStatus(orderId, target, version);
            message = "Order " + changed.getPickupNumber() + " is now " + changed.getStatus() + ".";
        } catch (ConflictException e) {
            message = e.getMessage();
        } catch (IllegalArgumentException e) {
            message = e.getMessage();
        }
        HttpSession session = request.getSession();
        session.setAttribute(FLASH_ATTRIBUTE, message);
        response.sendRedirect(request.getContextPath() + WebPaths.KITCHEN);
    }

    private static Long parseLong(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(field + " is missing.");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + " is invalid.");
        }
    }

    private static OrderStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Target status is missing.");
        }
        try {
            return OrderStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown target status.");
        }
    }
}
