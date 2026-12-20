package com.foodtruck.web;

import com.foodtruck.entity.Role;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Central security gate.
 *
 * <ul>
 *   <li>Pages: {@code /kitchen/*} needs KITCHEN or ADMIN; {@code /admin/*}
 *       needs ADMIN. Anonymous users are redirected to {@code /login}; a
 *       logged-in user without the required role gets HTTP 403.</li>
 *   <li>API paths: {@code /api/kitchen/*} and PATCH order-status need
 *       KITCHEN; {@code /api/admin/*} needs ADMIN. Failures return JSON with
 *       401 (not logged in) or 403 (wrong role).</li>
 *   <li>CSRF: protected page requests that change state (POST/PUT/PATCH/DELETE)
 *       must send the session token as the {@code csrfToken} form parameter.</li>
 * </ul>
 */
@WebFilter(filterName = "AuthFilter", urlPatterns = "/*")
public class AuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse,
                         FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;

        String contextPath = request.getContextPath();
        String path = request.getRequestURI().substring(contextPath.length());
        String method = request.getMethod();

        if (path.startsWith("/api/")) {
            if (isPathOrSubpath(path, "/api/kitchen")) {
                if (!allowApi(request, response, Role.KITCHEN)) {
                    return;
                }
            } else if (isPathOrSubpath(path, "/api/admin")) {
                if (!allowApi(request, response, Role.ADMIN)) {
                    return;
                }
            } else if (isOrderStatusPatch(path, method)) {
                if (!allowApi(request, response, Role.KITCHEN)) {
                    return;
                }
            }
            chain.doFilter(request, response);
            return;
        }

        boolean kitchenPage = isPathOrSubpath(path, "/kitchen");
        boolean adminPage = isPathOrSubpath(path, "/admin");
        boolean logout = path.equals("/logout");
        boolean cartPage = path.equals("/cart");
        boolean orderPage = path.equals("/orders");
        boolean requiresAuth = kitchenPage || adminPage || logout;
        if (!requiresAuth && !cartPage && !orderPage) {
            chain.doFilter(request, response);
            return;
        }

        if (requiresAuth) {
            if (!AuthSession.isAuthenticated(request)) {
                response.sendRedirect(contextPath + "/login");
                return;
            }
            if (adminPage && !AuthSession.hasAnyRole(request, Role.ADMIN)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Administrator role required.");
                return;
            }
            if (kitchenPage && !AuthSession.hasAnyRole(request, Role.KITCHEN, Role.ADMIN)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Kitchen role required.");
                return;
            }
        }
        if (isStateChanging(method) && !AuthSession.isValidCsrf(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing CSRF token.");
            return;
        }
        chain.doFilter(request, response);
    }

    private static boolean allowApi(HttpServletRequest request, HttpServletResponse response,
                                    Role... allowedRoles) throws IOException {
        if (!AuthSession.isAuthenticated(request)) {
            writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
            return false;
        }
        if (!AuthSession.hasAnyRole(request, allowedRoles)) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN, "Insufficient role.");
            return false;
        }
        return true;
    }

    private static void writeJsonError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }

    private static boolean isPathOrSubpath(String path, String base) {
        return path.equals(base) || path.startsWith(base + "/");
    }

    private static boolean isOrderStatusPatch(String path, String method) {
        return "PATCH".equalsIgnoreCase(method)
                && path.startsWith("/api/orders/")
                && path.endsWith("/status");
    }

    private static boolean isStateChanging(String method) {
        return "POST".equalsIgnoreCase(method)
                || "PUT".equalsIgnoreCase(method)
                || "PATCH".equalsIgnoreCase(method)
                || "DELETE".equalsIgnoreCase(method);
    }
}
