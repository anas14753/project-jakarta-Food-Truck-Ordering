package com.foodtruck.web;

/**
 * Application URL paths used by servlet mappings, redirects and AuthFilter.
 * Kept in one place so the filter and servlets cannot drift apart.
 */
final class WebPaths {

    static final String HOME = "/home";
    static final String LOGIN = "/login";
    static final String LOGOUT = "/logout";
    static final String MENU = "/menu";
    static final String CART = "/cart";
    static final String ORDERS = "/orders";
    static final String ORDER_STATUS = "/orders/status";
    static final String ORDER_CONFIRMATION = "/orders/confirmation";
    static final String KITCHEN = "/kitchen";
    static final String ADMIN = "/admin";
    static final String ADMIN_CATEGORIES_NEW = "/admin/categories/new";
    static final String ADMIN_CATEGORIES_EDIT = "/admin/categories/edit";
    static final String ADMIN_ITEMS_NEW = "/admin/items/new";
    static final String ADMIN_ITEMS_EDIT = "/admin/items/edit";
    static final String ADMIN_ITEMS_AVAILABILITY = "/admin/items/availability";
    static final String ADMIN_ITEMS_DELETE = "/admin/items/delete";
    static final String ERROR = "/error";

    static final String API_ROOT = "/api";
    static final String API_PREFIX = "/api/";
    static final String API_KITCHEN = "/api/kitchen";
    static final String API_ADMIN = "/api/admin";
    static final String API_ORDERS_PREFIX = "/api/orders/";
    static final String ORDER_STATUS_SEGMENT = "/status";

    private WebPaths() {
    }
}
