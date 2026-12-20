package com.foodtruck.web;

import com.foodtruck.entity.Role;
import com.foodtruck.entity.User;
import com.foodtruck.service.AuthService;
import com.foodtruck.service.LoginAttemptService;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginServletTest {

    @Mock
    private AuthService authService;

    @Mock
    private LoginAttemptService loginAttemptService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession oldSession;

    @Mock
    private HttpSession newSession;

    @Mock
    private RequestDispatcher dispatcher;

    private LoginServlet servlet;

    @BeforeEach
    void setUp() {
        servlet = new LoginServlet();
        servlet.setAuthService(authService);
        servlet.setLoginAttemptService(loginAttemptService);
    }

    private void validCsrfOnOldSession() {
        when(request.getParameter("csrfToken")).thenReturn("token-1");
        when(request.getSession(false)).thenReturn(oldSession);
        when(oldSession.getAttribute(AuthSession.CSRF_TOKEN)).thenReturn("token-1");
    }

    @Test
    void successfulLoginInvalidatesOldSessionAndStartsNewSessionWithRoleAndCsrf() throws Exception {
        validCsrfOnOldSession();
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getParameter("username")).thenReturn("chef");
        when(request.getParameter("password")).thenReturn("kitchen123");
        User chef = new User();
        chef.setId(1L);
        chef.setUsername("chef");
        chef.setRole(Role.KITCHEN);
        when(authService.authenticate("chef", "kitchen123")).thenReturn(chef);
        when(request.getSession(true)).thenReturn(newSession);

        servlet.doPost(request, response);

        verify(oldSession).invalidate();
        verify(newSession).setAttribute(AuthSession.USER_ID, 1L);
        verify(newSession).setAttribute(AuthSession.USERNAME, "chef");
        verify(newSession).setAttribute(AuthSession.ROLE, "KITCHEN");
        verify(newSession).setAttribute(eq(AuthSession.CSRF_TOKEN), anyString());
        verify(response).sendRedirect("/foodtruck/kitchen");
        verify(loginAttemptService).reset("chef");
        verify(request, never()).getRequestDispatcher(LoginServlet.VIEW);
    }

    @Test
    void wrongPasswordForwardsToLoginWithGenericErrorAndKeepsSession() throws Exception {
        when(request.getParameter("csrfToken")).thenReturn("token-1");
        when(request.getSession(false)).thenReturn(oldSession);
        when(oldSession.getAttribute(AuthSession.CSRF_TOKEN)).thenReturn("token-1");
        when(request.getParameter("username")).thenReturn("chef");
        when(request.getParameter("password")).thenReturn("wrong");
        when(authService.authenticate("chef", "wrong")).thenReturn(null);
        when(request.getSession(true)).thenReturn(oldSession);
        when(request.getRequestDispatcher(LoginServlet.VIEW)).thenReturn(dispatcher);

        servlet.doPost(request, response);

        verify(request).setAttribute("error", "Invalid username or password.");
        verify(loginAttemptService).recordFailure("chef");
        verify(request).setAttribute("csrfToken", "token-1");
        verify(dispatcher).forward(request, response);
        verify(oldSession, never()).invalidate();
        verify(response, never()).sendRedirect(anyString());
    }

    @Test
    void lockedUsernameReturns429WithoutCheckingPassword() throws Exception {
        validCsrfOnOldSession();
        when(request.getParameter("username")).thenReturn("chef");
        when(request.getParameter("password")).thenReturn("kitchen123");
        when(loginAttemptService.isLocked("chef")).thenReturn(true);
        when(request.getRequestDispatcher(LoginServlet.VIEW)).thenReturn(dispatcher);

        servlet.doPost(request, response);

        verify(response).setStatus(LoginServlet.TOO_MANY_REQUESTS);
        verify(response).setHeader("Retry-After", "60");
        verify(request).setAttribute("error",
                "Too many failed login attempts. Please try again later.");
        verify(request).setAttribute("username", "chef");
        verify(dispatcher).forward(request, response);
        verifyNoInteractions(authService);
        verify(oldSession, never()).invalidate();
        verify(response, never()).sendRedirect(anyString());
    }

    @Test
    void loginPostWithInvalidCsrfIsRejectedBeforeAuthenticating() throws Exception {
        when(request.getParameter("csrfToken")).thenReturn("bad-token");
        when(request.getSession(false)).thenReturn(oldSession);
        when(oldSession.getAttribute(AuthSession.CSRF_TOKEN)).thenReturn("token-1");

        servlet.doPost(request, response);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN,
                "Invalid or missing CSRF token.");
        verifyNoInteractions(authService);
    }

    @Test
    void loginGetCreatesCsrfTokenAndForwards() throws Exception {
        when(request.getSession(false)).thenReturn(null);
        when(request.getParameter("loggedOut")).thenReturn(null);
        when(request.getSession(true)).thenReturn(newSession);
        when(request.getRequestDispatcher(LoginServlet.VIEW)).thenReturn(dispatcher);

        servlet.doGet(request, response);

        verify(newSession).setAttribute(eq(AuthSession.CSRF_TOKEN), anyString());
        verify(request).setAttribute(eq("csrfToken"), anyString());
        verify(dispatcher).forward(request, response);
    }

    @Test
    void loggedInUserVisitingLoginIsRedirectedToKitchen() throws Exception {
        when(request.getSession(false)).thenReturn(oldSession);
        when(oldSession.getAttribute(AuthSession.ROLE)).thenReturn("KITCHEN");
        when(request.getContextPath()).thenReturn("/foodtruck");

        servlet.doGet(request, response);

        verify(response).sendRedirect("/foodtruck/kitchen");
        verify(request, never()).getRequestDispatcher(LoginServlet.VIEW);
    }
}
