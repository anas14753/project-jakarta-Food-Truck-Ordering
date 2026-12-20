package com.foodtruck.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LogoutServletTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession session;

    private final LogoutServlet servlet = new LogoutServlet();

    @Test
    void postInvalidatesSessionAndRedirectsToLogin() throws Exception {
        when(request.getSession(false)).thenReturn(session);
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet.doPost(request, response);

        verify(session).invalidate();
        verify(response).sendRedirect("/foodtruck/login?loggedOut=1");
    }

    @Test
    void postWithoutSessionStillRedirectsToLogin() throws Exception {
        when(request.getSession(false)).thenReturn(null);
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet.doPost(request, response);

        verify(response).sendRedirect("/foodtruck/login?loggedOut=1");
    }

    @Test
    void getDoesNotLogOutAndReturnsMethodNotAllowed() throws Exception {
        servlet.doGet(request, response);

        verify(response).sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Logout requires POST.");
        verify(request, never()).getSession(false);
        verify(session, never()).invalidate();
    }
}
