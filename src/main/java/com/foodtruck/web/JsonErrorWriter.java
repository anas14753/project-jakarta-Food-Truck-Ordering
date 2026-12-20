package com.foodtruck.web;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Writes the uniform {@code {"error":"..."}} JSON response for the servlet
 * filter and the container error page. Only fixed application messages are
 * passed in, never raw exception text or request input.
 */
final class JsonErrorWriter {

    static final String CONTENT_TYPE = "application/json";

    private JsonErrorWriter() {
    }

    static void write(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(CONTENT_TYPE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
