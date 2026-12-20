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

        if (path.startsWith(WebPaths.API_PREFIX)) {
            if (isPathOrSubpath(path, WebPaths.API_KITCHEN)) {
                if (!allowApi(request, response, Role.KITCHEN)) {
                    return;
                }
            } else if (isPathOrSubpath(path, WebPaths.API_ADMIN)) {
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

        boolean kitchenPage = isPathOrSubpath(path, WebPaths.KITCHEN);
        boolean adminPage = isPathOrSubpath(path, WebPaths.ADMIN);
        boolean logout = path.equals(WebPaths.LOGOUT);
        boolean cartPage = path.equals(WebPaths.CART);
        boolean orderPage = path.equals(WebPaths.ORDERS);
        boolean requiresAuth = kitchenPage || adminPage || logout;
        if (!requiresAuth && !cartPage && !orderPage) {
            chain.doFilter(request, response);
            return;
        }

        if (requiresAuth) {
            if (!AuthSession.isAuthenticated(request)) {
                response.sendRedirect(contextPath + WebPaths.LOGIN);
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
            JsonErrorWriter.write(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Authentication required.");
            return false;
        }
        if (!AuthSession.hasAnyRole(request, allowedRoles)) {
            JsonErrorWriter.write(response, HttpServletResponse.SC_FORBIDDEN,
                    "Insufficient role.");
            return false;
        }
        return true;
    }

    private static boolean isPathOrSubpath(String path, String base) {
        return path.equals(base) || path.startsWith(base + "/");
    }

    private static boolean isOrderStatusPatch(String path, String method) {
        return "PATCH".equalsIgnoreCase(method)
                && path.startsWith(WebPaths.API_ORDERS_PREFIX)
                && path.endsWith(WebPaths.ORDER_STATUS_SEGMENT);
    }

    private static boolean isStateChanging(String method) {
        return "POST".equalsIgnoreCase(method)
                || "PUT".equalsIgnoreCase(method)
                || "PATCH".equalsIgnoreCase(method)
                || "DELETE".equalsIgnoreCase(method);
    }
}
