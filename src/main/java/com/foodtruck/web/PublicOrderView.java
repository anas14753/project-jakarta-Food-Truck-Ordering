package com.foodtruck.web;

import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderItem;
import com.foodtruck.entity.OrderStatus;

import java.util.List;

/**
 * Public status page view. Only pickup number, status and item snapshots are
 * available to the JSP; customer name and internal id are intentionally absent.
 */
public class PublicOrderView {

    private final String pickupNumber;
    private final OrderStatus status;
    private final List<OrderItem> items;

    public PublicOrderView(Order order) {
        this.pickupNumber = order.getPickupNumber();
        this.status = order.getStatus();
        this.items = order.getItems();
    }

    public String getPickupNumber() {
        return pickupNumber;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public List<OrderItem> getItems() {
        return items;
    }
}
