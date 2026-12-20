package com.foodtruck.api;

import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderStatus;

import java.util.List;

/**
 * Unauthenticated pickup status lookup. Exposes only the pickup number,
 * current status and item snapshots; never the customer name or internal id.
 */
public class PublicOrderDto {

    private String pickupNumber;
    private OrderStatus status;
    private List<OrderItemDto> items;

    public PublicOrderDto() {
    }

    private PublicOrderDto(Order order) {
        this.pickupNumber = order.getPickupNumber();
        this.status = order.getStatus();
        this.items = order.getItems().stream()
                .map(OrderItemDto::from)
                .toList();
    }

    public static PublicOrderDto from(Order order) {
        return new PublicOrderDto(order);
    }

    public String getPickupNumber() {
        return pickupNumber;
    }

    public void setPickupNumber(String pickupNumber) {
        this.pickupNumber = pickupNumber;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public List<OrderItemDto> getItems() {
        return items;
    }

    public void setItems(List<OrderItemDto> items) {
        this.items = items;
    }
}
