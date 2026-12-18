package com.foodtruck.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link HomeServlet}: it must expose the application name and
 * forward to the welcome JSP.
 */
@ExtendWith(MockitoExtension.class)
class HomeServletTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private RequestDispatcher dispatcher;

    @Test
    void doGetSetsAppNameAndForwardsToHomeView() throws Exception {
        when(request.getRequestDispatcher(HomeServlet.VIEW)).thenReturn(dispatcher);

        new HomeServlet().doGet(request, response);

        verify(request).setAttribute("appName", "Food Truck Ordering");
        verify(request).getRequestDispatcher("/WEB-INF/views/home.jsp");
        verify(dispatcher).forward(request, response);
    }
}
