package com.foodtruck.web;

import com.foodtruck.entity.Category;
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
 * Create and edit categories. GET shows the form; POST validates and saves
 * through MenuAdminService, forwarding back with field errors on invalid
 * input or redirecting to /admin on success (Post/Redirect/Get).
 */
@WebServlet(name = "AdminCategoryServlet",
        urlPatterns = {WebPaths.ADMIN_CATEGORIES_NEW, WebPaths.ADMIN_CATEGORIES_EDIT})
public class AdminCategoryServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String VIEW = "/WEB-INF/views/admin-category-form.jsp";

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
                + (edit ? WebPaths.ADMIN_CATEGORIES_EDIT : WebPaths.ADMIN_CATEGORIES_NEW);
        request.setAttribute("formAction", formAction);

        if (edit) {
            Long id = parseId(request.getParameter("id"));
            Category category = id == null ? null : menuAdminService.findCategory(id);
            if (category == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Category not found.");
                return;
            }
            request.setAttribute("categoryId", category.getId());
            request.setAttribute("name", category.getName());
            request.setAttribute("displayOrder", String.valueOf(category.getDisplayOrder()));
        } else {
            request.setAttribute("name", "");
            request.setAttribute("displayOrder", "0");
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        boolean edit = isEdit(request);
        String formAction = request.getContextPath()
                + (edit ? WebPaths.ADMIN_CATEGORIES_EDIT : WebPaths.ADMIN_CATEGORIES_NEW);
        request.setAttribute("formAction", formAction);

        Long id = null;
        if (edit) {
            id = parseId(request.getParameter("id"));
            if (id == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Category not found.");
                return;
            }
        }
        String name = request.getParameter("name");
        String displayOrder = request.getParameter("displayOrder");
        request.setAttribute("categoryId", id);
        request.setAttribute("name", name == null ? "" : name);
        request.setAttribute("displayOrder", displayOrder == null ? "" : displayOrder);

        try {
            Category saved = menuAdminService.saveCategory(id, name, displayOrder);
            HttpSession session = request.getSession();
            session.setAttribute(AdminServlet.FLASH_ATTRIBUTE,
                    "Category \"" + saved.getName() + "\" saved.");
            response.sendRedirect(request.getContextPath() + WebPaths.ADMIN);
        } catch (ValidationException e) {
            request.setAttribute("errors", e.getErrors());
            request.getRequestDispatcher(VIEW).forward(request, response);
        } catch (IllegalArgumentException e) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, e.getMessage());
        }
    }

    private static boolean isEdit(HttpServletRequest request) {
        return WebPaths.ADMIN_CATEGORIES_EDIT.equals(request.getServletPath());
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
