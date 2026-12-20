package com.foodtruck.api;

import com.foodtruck.entity.OrderItem;

import java.math.BigDecimal;

/** Public API view of one order line, using the snapshot stored at order time. */
public class OrderItemDto {

    private String itemName;
    private BigDecimal unitPrice;
    private int quantity;
    private BigDecimal lineTotal;

    public OrderItemDto() {
    }

    private OrderItemDto(OrderItem item) {
        this.itemName = item.getItemName();
        this.unitPrice = item.getUnitPrice();
        this.quantity = item.getQuantity();
        this.lineTotal = item.getLineTotal();
    }

    static OrderItemDto from(OrderItem item) {
        return new OrderItemDto(item);
    }

    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(BigDecimal lineTotal) {
        this.lineTotal = lineTotal;
    }
}
