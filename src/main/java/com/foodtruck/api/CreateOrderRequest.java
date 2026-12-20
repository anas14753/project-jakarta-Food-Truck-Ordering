package com.foodtruck.api;

import java.util.List;

/** JSON body for POST /api/orders. */
public class CreateOrderRequest {

    private String customerName;
    private List<CreateOrderItemRequest> items;

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public List<CreateOrderItemRequest> getItems() {
        return items;
    }

    public void setItems(List<CreateOrderItemRequest> items) {
        this.items = items;
    }
}
