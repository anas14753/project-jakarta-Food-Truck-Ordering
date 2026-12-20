package com.foodtruck.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ErrorServletTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private RequestDispatcher dispatcher;

    private final ErrorServlet servlet = new ErrorServlet();

    @Test
    void apiErrorWritesGenericJsonWithoutForwarding() throws Exception {
        StringWriter body = new StringWriter();
        when(request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE)).thenReturn(404);
        when(request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI))
                .thenReturn("/foodtruck/api/does-not-exist");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(response.getWriter()).thenReturn(new PrintWriter(body));

        servlet.service(request, response);

        verify(response).setStatus(HttpServletResponse.SC_NOT_FOUND);
        verify(response).setContentType("application/json");
        verify(response).setCharacterEncoding("UTF-8");
        verify(request, never()).getRequestDispatcher(ErrorServlet.VIEW);
        assertTrue(body.toString().matches("^\\{\"error\":\"[^\"]+\"}$"),
                "Expected JSON error body but was: " + body);
    }

    @Test
    void apiErrorForWrongMethodReturnsJson405() throws Exception {
        StringWriter body = new StringWriter();
        when(request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE)).thenReturn(405);
        when(request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI)).thenReturn("/foodtruck/api/menu");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(response.getWriter()).thenReturn(new PrintWriter(body));

        servlet.service(request, response);

        verify(response).setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        verify(response).setContentType("application/json");
        assertTrue(body.toString().contains("\"error\":"), "Expected JSON error body");
    }

    @Test
    void htmlErrorForwardsToGenericErrorPage() throws Exception {
        when(request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE)).thenReturn(404);
        when(request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI)).thenReturn("/foodtruck/missing-page");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getRequestDispatcher(ErrorServlet.VIEW)).thenReturn(dispatcher);

        servlet.service(request, response);

        verify(response).setStatus(HttpServletResponse.SC_NOT_FOUND);
        verify(request).setAttribute(ErrorServlet.STATUS_ATTRIBUTE, 404);
        verify(request).setAttribute(ErrorServlet.MESSAGE_ATTRIBUTE, "Not found.");
        verify(dispatcher).forward(request, response);
        verify(response, never()).getWriter();
    }

    @Test
    void internalErrorDoesNotExposeExceptionMessageOrStack() throws Exception {
        when(request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE)).thenReturn(500);
        when(request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI)).thenReturn("/foodtruck/admin");
        when(request.getAttribute(RequestDispatcher.ERROR_EXCEPTION))
                .thenReturn(new IllegalStateException("database password secret"));
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getRequestDispatcher(ErrorServlet.VIEW)).thenReturn(dispatcher);

        servlet.service(request, response);

        verify(response).setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        verify(request).setAttribute(ErrorServlet.STATUS_ATTRIBUTE, 500);
        verify(request).setAttribute(ErrorServlet.MESSAGE_ATTRIBUTE, "Something went wrong.");
        verify(dispatcher).forward(request, response);
        verify(response, never()).getWriter();
    }

    @Test
    void directAccessWithoutErrorStatusReturnsGeneric404() throws Exception {
        when(request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE)).thenReturn(null);
        when(request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI)).thenReturn(null);
        when(request.getRequestURI()).thenReturn("/foodtruck/error");
        when(request.getContextPath()).thenReturn("/foodtruck");
        when(request.getRequestDispatcher(ErrorServlet.VIEW)).thenReturn(dispatcher);

        servlet.service(request, response);

        verify(response).setStatus(HttpServletResponse.SC_NOT_FOUND);
        verify(request).setAttribute(ErrorServlet.STATUS_ATTRIBUTE, 404);
        verify(request).setAttribute(ErrorServlet.MESSAGE_ATTRIBUTE, "Not found.");
        verify(dispatcher).forward(request, response);
    }
}
