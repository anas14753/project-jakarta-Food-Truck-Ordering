package com.foodtruck.web;

import com.foodtruck.entity.Category;
import com.foodtruck.entity.MenuItem;
import com.foodtruck.service.MenuAdminService;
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

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServletTest {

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

    private AdminServlet servlet;

    @BeforeEach
    void setUp() {
        servlet = new AdminServlet();
        servlet.setMenuAdminService(menuAdminService);
    }

    @Test
    void doGetLoadsCategoriesItemsAndConsumesFlashMessage() throws Exception {
        Category category = new Category();
        category.setId(1L);
        category.setName("Burgers");
        MenuItem item = new MenuItem();
        item.setId(1L);
        item.setName("Classic Burger");
        item.setPrice(new BigDecimal("8.50"));
        when(request.getServletPath()).thenReturn("/admin");
        when(menuAdminService.listCategories()).thenReturn(List.of(category));
        when(menuAdminService.listItems()).thenReturn(List.of(item));
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(AdminServlet.FLASH_ATTRIBUTE)).thenReturn("Saved");
        when(request.getRequestDispatcher(AdminServlet.VIEW)).thenReturn(dispatcher);

        servlet.doGet(request, response);

        verify(request).setAttribute(AdminServlet.CATEGORIES_ATTRIBUTE, List.of(category));
        verify(request).setAttribute(AdminServlet.ITEMS_ATTRIBUTE, List.of(item));
        verify(request).setAttribute("message", "Saved");
        verify(session).removeAttribute(AdminServlet.FLASH_ATTRIBUTE);
        verify(dispatcher).forward(request, response);
    }

    @Test
    void doPostAvailabilityTogglesAndRedirectsWithMessage() throws Exception {
        MenuItem fries = new MenuItem();
        fries.setName("Fries");
        fries.setAvailable(false);
        when(request.getServletPath()).thenReturn("/admin/items/availability");
        when(request.getParameter("itemId")).thenReturn("4");
        when(request.getParameter("available")).thenReturn("false");
        when(menuAdminService.setAvailability(4L, false)).thenReturn(fries);
        when(request.getSession()).thenReturn(session);
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet.doPost(request, response);

        verify(menuAdminService).setAvailability(4L, false);
        verify(session).setAttribute(AdminServlet.FLASH_ATTRIBUTE,
                "Item \"Fries\" is now unavailable.");
        verify(response).sendRedirect("/foodtruck/admin");
    }

    @Test
    void doPostDeleteStoresServiceMessageAndRedirects() throws Exception {
        when(request.getServletPath()).thenReturn("/admin/items/delete");
        when(request.getParameter("itemId")).thenReturn("1");
        when(menuAdminService.deleteMenuItem(1L)).thenReturn(
                "Item \"Classic Burger\" is used by past orders and was disabled instead of deleted.");
        when(request.getSession()).thenReturn(session);
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet.doPost(request, response);

        verify(session).setAttribute(AdminServlet.FLASH_ATTRIBUTE,
                "Item \"Classic Burger\" is used by past orders and was disabled instead of deleted.");
        verify(response).sendRedirect("/foodtruck/admin");
    }

    @Test
    void doPostRejectsMissingItemIdWithoutCallingService() throws Exception {
        when(request.getServletPath()).thenReturn("/admin/items/availability");
        when(request.getSession()).thenReturn(session);
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet.doPost(request, response);

        verifyNoInteractions(menuAdminService);
        verify(session).setAttribute(AdminServlet.FLASH_ATTRIBUTE, "Item id is missing.");
        verify(response).sendRedirect("/foodtruck/admin");
    }

    @Test
    void doGetOnActionPathIsNotAllowed() throws Exception {
        when(request.getServletPath()).thenReturn("/admin/items/delete");

        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        verifyNoInteractions(menuAdminService);
    }
}
