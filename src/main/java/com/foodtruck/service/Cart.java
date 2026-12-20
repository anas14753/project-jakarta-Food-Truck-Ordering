package com.foodtruck.service;

import jakarta.enterprise.context.SessionScoped;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * CDI session-scoped cart bean. The container creates one instance per browser
 * session, so two browsers never share quantities. It stores only menu item
 * ids and quantities; names and prices are always read from the database when
 * the cart is displayed or priced.
 */
@SessionScoped
public class Cart implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Map<Long, Integer> quantities = new LinkedHashMap<>();

    public Map<Long, Integer> getQuantities() {
        return Collections.unmodifiableMap(quantities);
    }

    public Integer getQuantity(Long itemId) {
        return quantities.get(itemId);
    }

    public boolean isEmpty() {
        return quantities.isEmpty();
    }

    public void setQuantity(Long itemId, int quantity) {
        quantities.put(itemId, quantity);
    }

    public void remove(Long itemId) {
        quantities.remove(itemId);
    }

    public void clear() {
        quantities.clear();
    }
}
