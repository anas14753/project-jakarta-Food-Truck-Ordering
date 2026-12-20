package com.foodtruck.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthFilterTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession session;

    @Mock
    private FilterChain chain;

    private final AuthFilter filter = new AuthFilter();

    private void request(String method, String path) {
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getRequestURI()).thenReturn("/foodtruck" + path);
        when(request.getMethod()).thenReturn(method);
    }

    private void loggedInAs(String role) {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(AuthSession.ROLE)).thenReturn(role);
    }

    private StringWriter captureJsonResponse() throws Exception {
        StringWriter body = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(body, true));
        return body;
    }

    @Test
    void anonymousKitchenPageRedirectsToLogin() throws Exception {
        request("GET", "/kitchen");

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/foodtruck/login");
        verifyNoInteractions(chain);
    }

    @Test
    void anonymousAdminPageRedirectsToLogin() throws Exception {
        request("GET", "/admin");

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/foodtruck/login");
        verifyNoInteractions(chain);
    }

    @Test
    void anonymousLogoutRedirectsToLogin() throws Exception {
        request("POST", "/logout");

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/foodtruck/login");
        verifyNoInteractions(chain);
    }

    @Test
    void kitchenUserCannotOpenAdminPage() throws Exception {
        request("GET", "/admin");
        loggedInAs("KITCHEN");

        filter.doFilter(request, response, chain);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN, "Administrator role required.");
        verifyNoInteractions(chain);
    }

    @Test
    void adminCanOpenAdminPage() throws Exception {
        request("GET", "/admin");
        loggedInAs("ADMIN");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendError(HttpServletResponse.SC_FORBIDDEN,
                "Administrator role required.");
    }

    @Test
    void kitchenUserCanOpenKitchenPage() throws Exception {
        request("GET", "/kitchen");
        loggedInAs("KITCHEN");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    void kitchenPostWithoutCsrfTokenIsForbidden() throws Exception {
        request("POST", "/kitchen");
        loggedInAs("KITCHEN");
        when(request.getParameter("csrfToken")).thenReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN,
                "Invalid or missing CSRF token.");
        verifyNoInteractions(chain);
    }

    @Test
    void kitchenPostWithWrongCsrfTokenIsForbidden() throws Exception {
        request("POST", "/kitchen");
        loggedInAs("KITCHEN");
        when(session.getAttribute(AuthSession.CSRF_TOKEN)).thenReturn("token-1");
        when(request.getParameter("csrfToken")).thenReturn("token-2");

        filter.doFilter(request, response, chain);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN,
                "Invalid or missing CSRF token.");
        verifyNoInteractions(chain);
    }

    @Test
    void kitchenPostWithValidCsrfTokenPasses() throws Exception {
        request("POST", "/kitchen");
        loggedInAs("KITCHEN");
        when(session.getAttribute(AuthSession.CSRF_TOKEN)).thenReturn("token-1");
        when(request.getParameter("csrfToken")).thenReturn("token-1");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendError(HttpServletResponse.SC_FORBIDDEN,
                "Invalid or missing CSRF token.");
    }

    @Test
    void publicMenuAndPublicApiAreNotBlocked() throws Exception {
        request("GET", "/menu");
        filter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);

        request("GET", "/api/menu");
        filter.doFilter(request, response, chain);
        verify(chain, org.mockito.Mockito.times(2)).doFilter(request, response);
        verifyNoInteractions(session);
    }

    @Test
    void anonymousApiKitchenReturns401Json() throws Exception {
        request("GET", "/api/kitchen/queue");
        StringWriter body = captureJsonResponse();

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(response).setContentType("application/json");
        assertEquals("{\"error\":\"Authentication required.\"}", body.toString());
        verifyNoInteractions(chain);
    }

    @Test
    void kitchenUserOnAdminApiGets403Json() throws Exception {
        request("GET", "/api/admin/users");
        loggedInAs("KITCHEN");
        StringWriter body = captureJsonResponse();

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(response).setContentType("application/json");
        assertEquals("{\"error\":\"Insufficient role.\"}", body.toString());
        verifyNoInteractions(chain);
    }

    @Test
    void anonymousPatchOrderStatusReturns401Json() throws Exception {
        request("PATCH", "/api/orders/5/status");
        StringWriter body = captureJsonResponse();

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        assertEquals("{\"error\":\"Authentication required.\"}", body.toString());
        verifyNoInteractions(chain);
    }

    @Test
    void adminPostWithoutCsrfTokenIsForbidden() throws Exception {
        request("POST", "/admin/items/delete");
        loggedInAs("ADMIN");
        when(request.getParameter("csrfToken")).thenReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN,
                "Invalid or missing CSRF token.");
        verifyNoInteractions(chain);
    }

    @Test
    void kitchenUserCannotPostAdminAction() throws Exception {
        request("POST", "/admin/items/availability");
        loggedInAs("KITCHEN");

        filter.doFilter(request, response, chain);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN,
                "Administrator role required.");
        verifyNoInteractions(chain);
    }

    @Test
    void adminPostWithValidCsrfTokenPasses() throws Exception {
        request("POST", "/admin/items/availability");
        loggedInAs("ADMIN");
        when(session.getAttribute(AuthSession.CSRF_TOKEN)).thenReturn("token-1");
        when(request.getParameter("csrfToken")).thenReturn("token-1");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    void kitchenPatchOrderStatusPassesWithoutCsrfCheck() throws Exception {
        request("PATCH", "/api/orders/5/status");
        loggedInAs("KITCHEN");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(request, never()).getParameter("csrfToken");
    }

    @Test
    void kitchenCanReadKitchenQueue() throws Exception {
        request("GET", "/api/kitchen/queue");
        loggedInAs("KITCHEN");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    void adminCannotReadKitchenQueue() throws Exception {
        request("GET", "/api/kitchen/queue");
        loggedInAs("ADMIN");
        StringWriter body = captureJsonResponse();

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        assertEquals("{\"error\":\"Insufficient role.\"}", body.toString());
        verifyNoInteractions(chain);
    }

    @Test
    void adminCannotPatchOrderStatus() throws Exception {
        request("PATCH", "/api/orders/5/status");
        loggedInAs("ADMIN");
        StringWriter body = captureJsonResponse();

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        assertEquals("{\"error\":\"Insufficient role.\"}", body.toString());
        verifyNoInteractions(chain);
    }

    @Test
    void cartPostWithoutCsrfTokenIsForbidden() throws Exception {
        request("POST", "/cart");
        when(request.getParameter("csrfToken")).thenReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN,
                "Invalid or missing CSRF token.");
        verifyNoInteractions(chain);
    }

    @Test
    void cartPostWithValidCsrfTokenPasses() throws Exception {
        request("POST", "/cart");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(AuthSession.CSRF_TOKEN)).thenReturn("token-1");
        when(request.getParameter("csrfToken")).thenReturn("token-1");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendError(HttpServletResponse.SC_FORBIDDEN,
                "Invalid or missing CSRF token.");
    }

    @Test
    void checkoutPostWithoutCsrfTokenIsForbidden() throws Exception {
        request("POST", "/orders");
        when(request.getParameter("csrfToken")).thenReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN,
                "Invalid or missing CSRF token.");
        verifyNoInteractions(chain);
    }

    @Test
    void checkoutPostWithValidCsrfTokenPasses() throws Exception {
        request("POST", "/orders");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(AuthSession.CSRF_TOKEN)).thenReturn("token-1");
        when(request.getParameter("csrfToken")).thenReturn("token-1");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendError(HttpServletResponse.SC_FORBIDDEN,
                "Invalid or missing CSRF token.");
    }
}
