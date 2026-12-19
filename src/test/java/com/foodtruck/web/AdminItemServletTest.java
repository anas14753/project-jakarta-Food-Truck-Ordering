package com.foodtruck.web;

import com.foodtruck.entity.Category;
import com.foodtruck.entity.MenuItem;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminItemServletTest {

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

    private AdminItemServlet servlet;

    @BeforeEach
    void setUp() {
        servlet = new AdminItemServlet();
        servlet.setMenuAdminService(menuAdminService);
    }

    private static Category category(long id, String name) {
        Category category = new Category();
        category.setId(id);
        category.setName(name);
        return category;
    }

    @Test
    void doGetNewShowsEmptyItemFormWithCategories() throws Exception {
        List<Category> categories = List.of(category(1L, "Burgers"));
        when(request.getServletPath()).thenReturn("/admin/items/new");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(menuAdminService.listCategories()).thenReturn(categories);
        when(request.getRequestDispatcher(AdminItemServlet.VIEW)).thenReturn(dispatcher);

        servlet.doGet(request, response);

        verify(request).setAttribute("formAction", "/foodtruck/admin/items/new");
        verify(request).setAttribute("categories", categories);
        verify(request).setAttribute("name", "");
        verify(request).setAttribute("price", "");
        verify(request).setAttribute("available", true);
        verify(dispatcher).forward(request, response);
    }

    @Test
    void doGetEditLoadsItemValues() throws Exception {
        Category sides = category(2L, "Sides");
        MenuItem fries = new MenuItem();
        fries.setId(4L);
        fries.setCategory(sides);
        fries.setName("Fries");
        fries.setDescription("Crispy golden fries");
        fries.setPrice(new BigDecimal("3.50"));
        fries.setAvailable(true);
        when(request.getServletPath()).thenReturn("/admin/items/edit");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getParameter("id")).thenReturn("4");
        when(menuAdminService.listCategories()).thenReturn(List.of(sides));
        when(menuAdminService.findMenuItem(4L)).thenReturn(fries);
        when(request.getRequestDispatcher(AdminItemServlet.VIEW)).thenReturn(dispatcher);

        servlet.doGet(request, response);

        verify(request).setAttribute("itemId", 4L);
        verify(request).setAttribute("categoryId", "2");
        verify(request).setAttribute("name", "Fries");
        verify(request).setAttribute("description", "Crispy golden fries");
        verify(request).setAttribute("price", "3.50");
        verify(request).setAttribute("available", true);
        verify(dispatcher).forward(request, response);
    }

    @Test
    void doGetEditUnknownItemReturns404() throws Exception {
        when(request.getServletPath()).thenReturn("/admin/items/edit");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getParameter("id")).thenReturn("abc");
        when(menuAdminService.listCategories()).thenReturn(List.of());

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND, "Menu item not found.");
    }

    @Test
    void doPostInvalidPriceForwardsWithErrorsAndEnteredValues() throws Exception {
        List<Category> categories = List.of(category(1L, "Burgers"));
        Map<String, String> errors = Map.of("price", "Price must be at least 0.01.");
        when(request.getServletPath()).thenReturn("/admin/items/new");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(menuAdminService.listCategories()).thenReturn(categories);
        when(request.getParameter("categoryId")).thenReturn("1");
        when(request.getParameter("name")).thenReturn("Bad Burger");
        when(request.getParameter("description")).thenReturn("");
        when(request.getParameter("price")).thenReturn("-5.00");
        when(request.getParameter("available")).thenReturn("true");
        when(menuAdminService.saveMenuItem(null, "1", "Bad Burger", "", "-5.00", true))
                .thenThrow(new ValidationException(errors));
        when(request.getRequestDispatcher(AdminItemServlet.VIEW)).thenReturn(dispatcher);

        servlet.doPost(request, response);

        verify(request).setAttribute("errors", errors);
        verify(request).setAttribute("price", "-5.00");
        verify(request).setAttribute("name", "Bad Burger");
        verify(request).setAttribute("categories", categories);
        verify(dispatcher).forward(request, response);
    }

    @Test
    void doPostValidEditSavesAndRedirects() throws Exception {
        MenuItem saved = new MenuItem();
        saved.setName("Fries");
        when(request.getServletPath()).thenReturn("/admin/items/edit");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(menuAdminService.listCategories()).thenReturn(List.of());
        when(request.getParameter("id")).thenReturn("4");
        when(request.getParameter("categoryId")).thenReturn("2");
        when(request.getParameter("name")).thenReturn("Fries");
        when(request.getParameter("description")).thenReturn("Crispy golden fries");
        when(request.getParameter("price")).thenReturn("3.75");
        when(request.getParameter("available")).thenReturn("true");
        when(menuAdminService.saveMenuItem(4L, "2", "Fries", "Crispy golden fries", "3.75", true))
                .thenReturn(saved);
        when(request.getSession()).thenReturn(session);

        servlet.doPost(request, response);

        verify(session).setAttribute(AdminServlet.FLASH_ATTRIBUTE, "Item \"Fries\" saved.");
        verify(response).sendRedirect("/foodtruck/admin");
    }

    @Test
    void doPostEditMissingIdReturns404WithoutCallingService() throws Exception {
        when(request.getServletPath()).thenReturn("/admin/items/edit");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(menuAdminService.listCategories()).thenReturn(List.of());

        servlet.doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND, "Menu item not found.");
    }
}
