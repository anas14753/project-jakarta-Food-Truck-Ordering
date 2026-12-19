package com.foodtruck.web;

import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderItem;
import com.foodtruck.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * View data for one order row on the kitchen dashboard. The action buttons are
 * built from {@link OrderStatus#canTransitionTo(OrderStatus)}, so the dashboard
 * never offers an illegal status change.
 */
public class KitchenOrderView {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Long id;
    private final String pickupNumber;
    private final String customerName;
    private final OrderStatus status;
    private final Long version;
    private final BigDecimal totalAmount;
    private final String placedAt;
    private final List<OrderItem> items;
    private final List<KitchenAction> actions;

    public KitchenOrderView(Order order) {
        this.id = order.getId();
        this.pickupNumber = order.getPickupNumber();
        this.customerName = order.getCustomerName();
        this.status = order.getStatus();
        this.version = order.getVersion();
        this.totalAmount = order.getTotalAmount();
        this.placedAt = order.getCreatedAt() == null ? "" : TIME_FORMAT.format(order.getCreatedAt());
        this.items = order.getItems();
        this.actions = new ArrayList<>();
        for (OrderStatus target : OrderStatus.values()) {
            if (order.getStatus().canTransitionTo(target)) {
                actions.add(new KitchenAction(target, labelFor(target)));
            }
        }
    }

    private static String labelFor(OrderStatus target) {
        return switch (target) {
            case PREPARING -> "Start preparing";
            case READY -> "Mark ready";
            case COLLECTED -> "Mark collected";
            case CANCELLED -> "Cancel order";
            case RECEIVED -> "Received";
        };
    }

    public Long getId() {
        return id;
    }

    public String getPickupNumber() {
        return pickupNumber;
    }

    public String getCustomerName() {
        return customerName;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getPlacedAt() {
        return placedAt;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public List<KitchenAction> getActions() {
        return actions;
    }
}
