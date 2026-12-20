package com.foodtruck.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Entry point for the application. Exposes the welcome page at the context
 * root and at {@code /home}.
 */
@WebServlet(name = "HomeServlet", urlPatterns = {"", WebPaths.HOME})
public class HomeServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** View rendered by this servlet. */
    static final String VIEW = "/WEB-INF/views/home.jsp";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("appName", "Food Truck Ordering");
        request.getRequestDispatcher(VIEW).forward(request, response);
    }
}
