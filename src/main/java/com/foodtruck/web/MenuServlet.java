package com.foodtruck.web;

import com.foodtruck.service.MenuService;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebServlet(name = "MenuServlet", urlPatterns = {WebPaths.MENU})
public class MenuServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    static final String VIEW = "/WEB-INF/views/menu.jsp";

    @Inject
    private MenuService menuService;

    void setMenuService(MenuService menuService) {
        this.menuService = menuService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("categories", menuService.getMenuByCategory());
        AuthSession.csrfToken(request, true);
        request.getRequestDispatcher(VIEW).forward(request, response);
    }
}
