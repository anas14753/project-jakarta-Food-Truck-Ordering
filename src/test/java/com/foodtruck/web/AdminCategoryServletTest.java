package com.foodtruck.web;

import com.foodtruck.entity.Category;
import com.foodtruck.service.MenuAdminService;
import com.foodtruck.service.ValidationException;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminCategoryServletTest {

    @Mock
    private MenuAdminService menuAdminService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession session;

    @Mock
    private RequestDispatcher dispatcher;

    private AdminCategoryServlet servlet;

    @BeforeEach
    void setUp() {
        servlet = new AdminCategoryServlet();
        servlet.setMenuAdminService(menuAdminService);
    }

    @Test
    void doGetNewShowsEmptyCategoryForm() throws Exception {
        when(request.getServletPath()).thenReturn("/admin/categories/new");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getRequestDispatcher(AdminCategoryServlet.VIEW)).thenReturn(dispatcher);

        servlet.doGet(request, response);

        verify(request).setAttribute("formAction", "/foodtruck/admin/categories/new");
        verify(request).setAttribute("name", "");
        verify(request).setAttribute("displayOrder", "0");
        verify(dispatcher).forward(request, response);
        verifyNoInteractions(menuAdminService);
    }

    @Test
    void doGetEditLoadsCategoryValues() throws Exception {
        Category sides = new Category();
        sides.setId(2L);
        sides.setName("Sides");
        sides.setDisplayOrder(2);
        when(request.getServletPath()).thenReturn("/admin/categories/edit");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getParameter("id")).thenReturn("2");
        when(menuAdminService.findCategory(2L)).thenReturn(sides);
        when(request.getRequestDispatcher(AdminCategoryServlet.VIEW)).thenReturn(dispatcher);

        servlet.doGet(request, response);

        verify(request).setAttribute("formAction", "/foodtruck/admin/categories/edit");
        verify(request).setAttribute("categoryId", 2L);
        verify(request).setAttribute("name", "Sides");
        verify(request).setAttribute("displayOrder", "2");
        verify(dispatcher).forward(request, response);
    }

    @Test
    void doGetEditUnknownCategoryReturns404() throws Exception {
        when(request.getServletPath()).thenReturn("/admin/categories/edit");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getParameter("id")).thenReturn("99");
        when(menuAdminService.findCategory(99L)).thenReturn(null);

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND, "Category not found.");
    }

    @Test
    void doPostValidCategorySavesAndRedirects() throws Exception {
        Category saved = new Category();
        saved.setName("Desserts");
        when(request.getServletPath()).thenReturn("/admin/categories/new");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getParameter("name")).thenReturn("Desserts");
        when(request.getParameter("displayOrder")).thenReturn("4");
        when(menuAdminService.saveCategory(null, "Desserts", "4")).thenReturn(saved);
        when(request.getSession()).thenReturn(session);

        servlet.doPost(request, response);

        verify(session).setAttribute(AdminServlet.FLASH_ATTRIBUTE,
                "Category \"Desserts\" saved.");
        verify(response).sendRedirect("/foodtruck/admin");
    }

    @Test
    void doPostInvalidCategoryForwardsWithErrorsAndEnteredValues() throws Exception {
        Map<String, String> errors = Map.of("name", "Category name is required.");
        when(request.getServletPath()).thenReturn("/admin/categories/new");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getParameter("name")).thenReturn("");
        when(request.getParameter("displayOrder")).thenReturn("4");
        when(menuAdminService.saveCategory(null, "", "4"))
                .thenThrow(new ValidationException(errors));
        when(request.getRequestDispatcher(AdminCategoryServlet.VIEW)).thenReturn(dispatcher);

        servlet.doPost(request, response);

        verify(request).setAttribute("errors", errors);
        verify(request).setAttribute("name", "");
        verify(request).setAttribute("displayOrder", "4");
        verify(dispatcher).forward(request, response);
    }

    @Test
    void doPostEditUnknownCategoryReturns404() throws Exception {
        when(request.getServletPath()).thenReturn("/admin/categories/edit");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getParameter("id")).thenReturn("99");
        when(menuAdminService.saveCategory(99L, null, null))
                .thenThrow(new IllegalArgumentException("Category not found."));

        servlet.doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND, "Category not found.");
    }

    @Test
    void doPostEditMissingIdReturns404WithoutCallingService() throws Exception {
        when(request.getServletPath()).thenReturn("/admin/categories/edit");
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet.doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND, "Category not found.");
        verifyNoInteractions(menuAdminService);
    }
}
