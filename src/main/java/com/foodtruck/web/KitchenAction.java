package com.foodtruck.web;

import com.foodtruck.entity.OrderStatus;

public class KitchenAction {

    private final OrderStatus target;
    private final String label;

    public KitchenAction(OrderStatus target, String label) {
        this.target = target;
        this.label = label;
    }

    public OrderStatus getTarget() {
        return target;
    }

    public String getLabel() {
        return label;
    }
}
