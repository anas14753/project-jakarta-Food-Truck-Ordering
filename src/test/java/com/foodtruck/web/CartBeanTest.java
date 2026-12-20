package com.foodtruck.web;

import com.foodtruck.service.Cart;
import jakarta.enterprise.context.SessionScoped;
import org.junit.jupiter.api.Test;

import java.io.Serializable;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The cart is a real CDI session-scoped bean, not a plain object stored under
 * an HttpSession attribute. Session-scoped beans must also be serializable
 * because the scope is passivating.
 */
class CartBeanTest {

    @Test
    void cartIsASerializableSessionScopedCdiBean() {
        assertTrue(Cart.class.isAnnotationPresent(SessionScoped.class));
        assertTrue(Serializable.class.isAssignableFrom(Cart.class));
    }
}
