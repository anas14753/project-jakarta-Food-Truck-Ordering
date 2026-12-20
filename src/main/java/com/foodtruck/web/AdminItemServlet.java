package com.foodtruck.web;

import com.foodtruck.entity.MenuItem;
import com.foodtruck.service.MenuAdminService;
import com.foodtruck.service.ValidationException;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Create and edit menu items. The category dropdown is loaded through
 * MenuAdminService; validation errors are returned to the same form with the
 * field messages and the values the admin typed.
 */
@WebServlet(name = "AdminItemServlet",
        urlPatterns = {WebPaths.ADMIN_ITEMS_NEW, WebPaths.ADMIN_ITEMS_EDIT})
public class AdminItemServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String VIEW = "/WEB-INF/views/admin-item-form.jsp";

    @Inject
    private MenuAdminService menuAdminService;

    void setMenuAdminService(MenuAdminService menuAdminService) {
        this.menuAdminService = menuAdminService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        boolean edit = isEdit(request);
        String formAction = request.getContextPath()
                + (edit ? WebPaths.ADMIN_ITEMS_EDIT : WebPaths.ADMIN_ITEMS_NEW);
        request.setAttribute("formAction", formAction);
        request.setAttribute("categories", menuAdminService.listCategories());

        if (edit) {
            Long id = parseId(request.getParameter("id"));
            MenuItem item = id == null ? null : menuAdminService.findMenuItem(id);
            if (item == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Menu item not found.");
                return;
            }
            request.setAttribute("itemId", item.getId());
            request.setAttribute("name", item.getName());
            request.setAttribute("categoryId", String.valueOf(item.getCategory().getId()));
            request.setAttribute("description", item.getDescription() == null ? "" : item.getDescription());
            request.setAttribute("price", item.getPrice().toPlainString());
            request.setAttribute("available", item.isAvailable());
        } else {
            request.setAttribute("name", "");
            request.setAttribute("categoryId", "");
            request.setAttribute("description", "");
            request.setAttribute("price", "");
            request.setAttribute("available", true);
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        boolean edit = isEdit(request);
        String formAction = request.getContextPath()
                + (edit ? WebPaths.ADMIN_ITEMS_EDIT : WebPaths.ADMIN_ITEMS_NEW);
        request.setAttribute("formAction", formAction);
        request.setAttribute("categories", menuAdminService.listCategories());

        Long id = null;
        if (edit) {
            id = parseId(request.getParameter("id"));
            if (id == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Menu item not found.");
                return;
            }
        }
        String categoryId = request.getParameter("categoryId");
        String name = request.getParameter("name");
        String description = request.getParameter("description");
        String price = request.getParameter("price");
        boolean available = "true".equalsIgnoreCase(request.getParameter("available"));

        request.setAttribute("itemId", id);
        request.setAttribute("categoryId", categoryId == null ? "" : categoryId);
        request.setAttribute("name", name == null ? "" : name);
        request.setAttribute("description", description == null ? "" : description);
        request.setAttribute("price", price == null ? "" : price);
        request.setAttribute("available", available);

        try {
            MenuItem saved = menuAdminService.saveMenuItem(
                    id, categoryId, name, description, price, available);
            HttpSession session = request.getSession();
            session.setAttribute(AdminServlet.FLASH_ATTRIBUTE,
                    "Item \"" + saved.getName() + "\" saved.");
            response.sendRedirect(request.getContextPath() + WebPaths.ADMIN);
        } catch (ValidationException e) {
            request.setAttribute("errors", e.getErrors());
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (IllegalArgumentException e) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, e.getMessage());
        }
    }

    private static boolean isEdit(HttpServletRequest request) {
        return WebPaths.ADMIN_ITEMS_EDIT.equals(request.getServletPath());
    }

    private static Long parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
