package com.foodtruck.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Single container error page for uncaught errors and {@code sendError} calls.
 *
 * <p>The container maps 400, 401, 403, 404, 405, 500 and {@link Throwable} to
 * this servlet through {@code web.xml}. It always shows a fixed generic
 * message (never an exception message, stack trace or server detail). API
 * paths get a JSON body {@code {"error":"..."}}; web pages get a small HTML
 * page. Exception details are written only to the server log.</p>
 */
@WebServlet(name = "ErrorServlet", urlPatterns = {WebPaths.ERROR})
public class ErrorServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final int MAX_ERROR_STATUS = 599;
    private static final Logger LOG = Logger.getLogger(ErrorServlet.class.getName());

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
            LOG.log(Level.SEVERE, "Request failed with HTTP " + status + " for " + uri, throwable);
        }

        if (isApiPath(request, uri)) {
            JsonErrorWriter.write(response, status, message);
            return;
        }

        response.setStatus(status);
        request.setAttribute(STATUS_ATTRIBUTE, status);
        request.setAttribute(MESSAGE_ATTRIBUTE, message);
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    private static int resolveStatus(HttpServletRequest request) {
        Object value = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        if (value instanceof Integer status
                && status >= HttpServletResponse.SC_BAD_REQUEST
                && status <= MAX_ERROR_STATUS) {
            return status;
        }
        return HttpServletResponse.SC_NOT_FOUND;
    }

    private static String messageFor(int status) {
        return switch (status) {
            case HttpServletResponse.SC_BAD_REQUEST -> "Bad request.";
            case HttpServletResponse.SC_UNAUTHORIZED -> "Authentication required.";
            case HttpServletResponse.SC_FORBIDDEN -> "Access denied.";
            case HttpServletResponse.SC_NOT_FOUND -> "Not found.";
            case HttpServletResponse.SC_METHOD_NOT_ALLOWED -> "Method not allowed.";
            case HttpServletResponse.SC_CONFLICT -> "Conflict.";
            default -> status >= HttpServletResponse.SC_INTERNAL_SERVER_ERROR
                    ? "Something went wrong." : "Request failed.";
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
        return path.equals(WebPaths.API_ROOT) || path.startsWith(WebPaths.API_PREFIX);
    }
}
