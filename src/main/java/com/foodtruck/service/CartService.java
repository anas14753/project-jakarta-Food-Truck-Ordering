package com.foodtruck.service;

import com.foodtruck.AppConstants;
import com.foodtruck.entity.MenuItem;
import com.foodtruck.repository.MenuItemRepository;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Business rules for the session cart: quantities stay between 1 and 20
 * ({@link AppConstants}), only available items can be added, and all names
 * and prices come from the database at read time rather than from the
 * session or the browser.
 */
@Stateless
public class CartService {

    @Inject
    private MenuItemRepository menuItemRepository;

    public CartService() {
    }

    public CartService(MenuItemRepository menuItemRepository) {
        this.menuItemRepository = menuItemRepository;
    }

    /**
     * Adds a quantity of an available item to the cart, rejecting unknown or
     * unavailable items and a combined quantity above the limit.
     */
    public void addItem(Cart cart, Long itemId, int quantity) {
        validateQuantity(quantity);
        if (itemId == null) {
            throw new IllegalArgumentException("Please choose a menu item.");
        }
        MenuItem item = menuItemRepository.findById(itemId);
        if (item == null) {
            throw new IllegalArgumentException("That item is no longer on the menu.");
        }
        if (!item.isAvailable()) {
            throw new IllegalArgumentException(item.getName() + " is currently unavailable.");
        }
        Integer current = cart.getQuantity(itemId);
        int newQuantity = (current == null ? 0 : current) + quantity;
        if (newQuantity > AppConstants.MAX_QUANTITY) {
            throw new IllegalArgumentException(
                    "You can order at most " + AppConstants.MAX_QUANTITY + " of each item.");
        }
        cart.setQuantity(itemId, newQuantity);
    }

    /**
     * Changes the quantity of an item already in the cart within the allowed
     * range.
     */
    public void updateQuantity(Cart cart, Long itemId, int quantity) {
        validateQuantity(quantity);
        if (itemId == null || cart.getQuantity(itemId) == null) {
            throw new IllegalArgumentException("That item is not in your cart.");
        }
        cart.setQuantity(itemId, quantity);
    }

    /** Removes an item from the cart when its id is present. */
    public void removeItem(Cart cart, Long itemId) {
        if (itemId != null) {
            cart.remove(itemId);
        }
    }

    /**
     * Builds the priced cart view from current database rows: name, unit price,
     * line total and grand total are always read fresh. Missing items are skipped.
     */
    public CartView getCart(Cart cart) {
        List<CartLine> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : cart.getQuantities().entrySet()) {
            MenuItem item = menuItemRepository.findById(entry.getKey());
            if (item == null) {
                continue;
            }
            int quantity = entry.getValue();
            BigDecimal unitPrice = item.getPrice();
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
            lines.add(new CartLine(item.getId(), item.getName(), unitPrice, quantity, lineTotal));
            total = total.add(lineTotal);
        }
        return new CartView(lines, total);
    }

    private static void validateQuantity(int quantity) {
        if (quantity < AppConstants.MIN_QUANTITY || quantity > AppConstants.MAX_QUANTITY) {
            throw new IllegalArgumentException(AppConstants.QUANTITY_RANGE_MESSAGE);
        }
    }
}
