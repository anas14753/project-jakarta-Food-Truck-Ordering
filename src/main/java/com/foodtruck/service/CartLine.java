package com.foodtruck.service;

import java.math.BigDecimal;

/**
 * One line of the cart as shown to the customer: current name and price from
 * the database, quantity chosen by the customer, and the computed line total.
 */
public class CartLine {

    private final Long itemId;
    private final String name;
    private final BigDecimal unitPrice;
    private final int quantity;
    private final BigDecimal lineTotal;

    public CartLine(Long itemId, String name, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
        this.itemId = itemId;
        this.name = name;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.lineTotal = lineTotal;
    }

    public Long getItemId() {
        return itemId;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }
}
