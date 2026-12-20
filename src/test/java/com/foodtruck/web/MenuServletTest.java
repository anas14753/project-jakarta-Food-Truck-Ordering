package com.foodtruck.web;

import com.foodtruck.entity.Category;
import com.foodtruck.service.MenuService;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MenuServletTest {

    @Mock
    private MenuService menuService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private RequestDispatcher dispatcher;

    @Mock
    private HttpSession session;

    @Test
    void doGetSetsCategoriesAndForwardsToMenuView() throws Exception {
        List<Category> categories = List.of(new Category());
        when(menuService.getMenuByCategory()).thenReturn(categories);
        when(request.getSession(true)).thenReturn(session);
        when(session.getAttribute(AuthSession.CSRF_TOKEN)).thenReturn(null);
        when(request.getRequestDispatcher(MenuServlet.VIEW)).thenReturn(dispatcher);

        MenuServlet servlet = new MenuServlet();
        servlet.setMenuService(menuService);
        servlet.doGet(request, response);

        verify(request).setAttribute("categories", categories);
        verify(session).setAttribute(eq(AuthSession.CSRF_TOKEN), anyString());
        verify(request).getRequestDispatcher("/WEB-INF/views/menu.jsp");
        verify(dispatcher).forward(request, response);
    }
}
