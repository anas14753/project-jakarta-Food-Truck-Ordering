package com.foodtruck.web;

import com.foodtruck.AppConstants;
import com.foodtruck.entity.User;
import com.foodtruck.service.AuthService;
import com.foodtruck.service.LoginAttemptService;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Staff login page and credential check. On success the old session is
 * invalidated and a brand-new session (new JSESSIONID) is created so a
 * session id fixed before login cannot be reused after login.
 */
@WebServlet(name = "LoginServlet", urlPatterns = {WebPaths.LOGIN})
public class LoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String VIEW = "/WEB-INF/views/login.jsp";
    static final int TOO_MANY_REQUESTS = AppConstants.TOO_MANY_REQUESTS;

    @Inject
    private AuthService authService;

    @Inject
    private LoginAttemptService loginAttemptService;

    void setAuthService(AuthService authService) {
        this.authService = authService;
    }

    void setLoginAttemptService(LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (AuthSession.isAuthenticated(request)) {
            response.sendRedirect(request.getContextPath() + WebPaths.KITCHEN);
            return;
        }
        request.setAttribute(AuthSession.CSRF_TOKEN, AuthSession.csrfToken(request, true));
        if (request.getParameter("loggedOut") != null) {
            request.setAttribute("message", "You have been logged out.");
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!AuthSession.isValidCsrf(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Invalid or missing CSRF token.");
            return;
        }
        String username = request.getParameter("username");
        String password = request.getParameter("password");
        if (loginAttemptService.isLocked(username)) {
            response.setStatus(TOO_MANY_REQUESTS);
            response.setHeader("Retry-After", String.valueOf(AppConstants.LOGIN_LOCK_SECONDS));
            request.setAttribute("error", "Too many failed login attempts. Please try again later.");
            request.setAttribute("username", username == null ? "" : username.trim());
            request.setAttribute(AuthSession.CSRF_TOKEN, AuthSession.csrfToken(request, true));
            request.getRequestDispatcher(VIEW).forward(request, response);
            return;
        }
        User user = authService.authenticate(username, password);
        if (user == null) {
            loginAttemptService.recordFailure(username);
            request.setAttribute("error", "Invalid username or password.");
            request.setAttribute("username", username == null ? "" : username.trim());
            request.setAttribute(AuthSession.CSRF_TOKEN, AuthSession.csrfToken(request, true));
            request.getRequestDispatcher(VIEW).forward(request, response);
            return;
        }
        loginAttemptService.reset(username);

        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(AuthSession.USER_ID, user.getId());
        session.setAttribute(AuthSession.USERNAME, user.getUsername());
        session.setAttribute(AuthSession.ROLE, user.getRole().name());
        AuthSession.csrfToken(request, true);
        response.sendRedirect(request.getContextPath() + WebPaths.KITCHEN);
    }
}
