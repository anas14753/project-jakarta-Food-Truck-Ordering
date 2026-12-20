package com.foodtruck.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Single container error page for uncaught errors and {@code sendError} calls.
 *
 * <p>The container maps 400, 401, 403, 404, 405, 500 and {@link Throwable} to
 * this servlet through {@code web.xml}. It always shows a fixed generic
 * message (never an exception message, stack trace or server detail). API
 * paths get a JSON body {@code {"error":"..."}}; web pages get a small HTML
 * page. Exception details are written only to the server log.</p>
 */
@WebServlet(name = "ErrorServlet", urlPatterns = {"/error"})
public class ErrorServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String VIEW = "/WEB-INF/views/error.jsp";
    static final String STATUS_ATTRIBUTE = "errorStatus";
    static final String MESSAGE_ATTRIBUTE = "errorMessage";

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        int status = resolveStatus(request);
        String message = messageFor(status);
        String uri = originalUri(request);

        Object exception = request.getAttribute(RequestDispatcher.ERROR_EXCEPTION);
        if (exception instanceof Throwable throwable) {
            ServletContext context = request.getServletContext();
            if (context != null) {
                context.log("Request failed with HTTP " + status + " for " + uri, throwable);
            }
        }

        response.setStatus(status);
        if (isApiPath(request, uri)) {
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"error\":\"" + message + "\"}");
            return;
        }

        request.setAttribute(STATUS_ATTRIBUTE, status);
        request.setAttribute(MESSAGE_ATTRIBUTE, message);
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    private static int resolveStatus(HttpServletRequest request) {
        Object value = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        if (value instanceof Integer status && status >= 400 && status <= 599) {
            return status;
        }
        return HttpServletResponse.SC_NOT_FOUND;
    }

    private static String messageFor(int status) {
        return switch (status) {
            case 400 -> "Bad request.";
            case 401 -> "Authentication required.";
            case 403 -> "Access denied.";
            case 404 -> "Not found.";
            case 405 -> "Method not allowed.";
            case 409 -> "Conflict.";
            default -> status >= 500 ? "Something went wrong." : "Request failed.";
        };
    }

    private static String originalUri(HttpServletRequest request) {
        Object value = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        if (value instanceof String uri && !uri.isBlank()) {
            return uri;
        }
        return request.getRequestURI();
    }

    private static boolean isApiPath(HttpServletRequest request, String uri) {
        if (uri == null) {
            return false;
        }
        String contextPath = request.getContextPath();
        String path = uri;
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            path = uri.substring(contextPath.length());
        }
        return path.equals("/api") || path.startsWith("/api/");
    }
}
