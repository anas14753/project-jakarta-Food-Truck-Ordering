package com.foodtruck.web;

import com.foodtruck.entity.MenuItem;
import com.foodtruck.service.MenuAdminService;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Admin dashboard: lists categories and menu items, and handles the two quick
 * item actions (availability toggle and delete/disable). Every form posts back
 * to an /admin path, so AuthFilter enforces ADMIN role and CSRF.
 */
@WebServlet(name = "AdminServlet",
        urlPatterns = {WebPaths.ADMIN, WebPaths.ADMIN_ITEMS_AVAILABILITY, WebPaths.ADMIN_ITEMS_DELETE})
public class AdminServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String VIEW = "/WEB-INF/views/admin.jsp";
    static final String FLASH_ATTRIBUTE = "adminFlash";
    static final String CATEGORIES_ATTRIBUTE = "categories";
    static final String ITEMS_ATTRIBUTE = "items";

    @Inject
    private MenuAdminService menuAdminService;

    void setMenuAdminService(MenuAdminService menuAdminService) {
        this.menuAdminService = menuAdminService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!WebPaths.ADMIN.equals(request.getServletPath())) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        request.setAttribute(CATEGORIES_ATTRIBUTE, menuAdminService.listCategories());
        request.setAttribute(ITEMS_ATTRIBUTE, menuAdminService.listItems());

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
        String path = request.getServletPath();
        String message;
        try {
            if (WebPaths.ADMIN_ITEMS_AVAILABILITY.equals(path)) {
                Long itemId = parseLong(request.getParameter("itemId"), "Item id");
                boolean available = parseAvailability(request.getParameter("available"));
                MenuItem item = menuAdminService.setAvailability(itemId, available);
                message = "Item \"" + item.getName() + "\" is now "
                        + (item.isAvailable() ? "available" : "unavailable") + ".";
            } else if (WebPaths.ADMIN_ITEMS_DELETE.equals(path)) {
                Long itemId = parseLong(request.getParameter("itemId"), "Item id");
                message = menuAdminService.deleteMenuItem(itemId);
            } else {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
        } catch (IllegalArgumentException e) {
            message = e.getMessage();
        }
        HttpSession session = request.getSession();
        session.setAttribute(FLASH_ATTRIBUTE, message);
        response.sendRedirect(request.getContextPath() + WebPaths.ADMIN);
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

    private static boolean parseAvailability(String raw) {
        if ("true".equalsIgnoreCase(raw)) {
            return true;
        }
        if ("false".equalsIgnoreCase(raw)) {
            return false;
        }
        throw new IllegalArgumentException("Availability value is missing.");
    }
}
