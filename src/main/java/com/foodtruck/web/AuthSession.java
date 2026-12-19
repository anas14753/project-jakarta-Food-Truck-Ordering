package com.foodtruck.web;

import com.foodtruck.entity.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/**
 * Session attribute names and small helpers shared by the login, logout,
 * filter, and kitchen servlets. The CSRF token is a random value stored in the
 * session and echoed in every protected POST form.
 */
final class AuthSession {

    static final String USER_ID = "currentUserId";
    static final String USERNAME = "currentUsername";
    static final String ROLE = "currentRole";
    static final String CSRF_TOKEN = "csrfToken";

    private AuthSession() {
    }

    static String role(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(ROLE);
        return value == null ? null : value.toString();
    }

    static boolean isAuthenticated(HttpServletRequest request) {
        return role(request) != null;
    }

    static boolean hasAnyRole(HttpServletRequest request, Role... allowed) {
        String current = role(request);
        if (current == null) {
            return false;
        }
        for (Role candidate : allowed) {
            if (candidate.name().equals(current)) {
                return true;
            }
        }
        return false;
    }

    static String csrfToken(HttpServletRequest request, boolean create) {
        HttpSession session = request.getSession(create);
        if (session == null) {
            return null;
        }
        Object existing = session.getAttribute(CSRF_TOKEN);
        if (existing instanceof String token && !token.isBlank()) {
            return token;
        }
        if (!create) {
            return null;
        }
        String token = UUID.randomUUID().toString();
        session.setAttribute(CSRF_TOKEN, token);
        return token;
    }

    static boolean isValidCsrf(HttpServletRequest request) {
        String formToken = request.getParameter("csrfToken");
        if (formToken == null || formToken.isBlank()) {
            return false;
        }
        String sessionToken = csrfToken(request, false);
        if (sessionToken == null) {
            return false;
        }
        return MessageDigest.isEqual(
                sessionToken.getBytes(StandardCharsets.UTF_8),
                formToken.getBytes(StandardCharsets.UTF_8));
    }
}
