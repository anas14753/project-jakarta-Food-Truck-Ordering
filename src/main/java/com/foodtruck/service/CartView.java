package com.foodtruck.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Everything the cart page needs: priced lines in cart order and the grand total.
 */
public class CartView {

    private final List<CartLine> lines;
    private final BigDecimal total;

    public CartView(List<CartLine> lines, BigDecimal total) {
        this.lines = List.copyOf(lines);
        this.total = total;
    }

    public List<CartLine> getLines() {
        return lines;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }
}
