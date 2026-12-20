package com.foodtruck.api;

import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderStatus;

import java.math.BigDecimal;
import java.util.List;

/** Public API view of an order, including the version needed for PATCH. */
public class OrderDto {

    private Long id;
    private String pickupNumber;
    private String customerName;
    private OrderStatus status;
    private BigDecimal totalAmount;
    private Long version;
    private List<OrderItemDto> items;

    public OrderDto() {
    }

    private OrderDto(Order order) {
        this.id = order.getId();
        this.pickupNumber = order.getPickupNumber();
        this.customerName = order.getCustomerName();
        this.status = order.getStatus();
        this.totalAmount = order.getTotalAmount();
        this.version = order.getVersion();
        this.items = order.getItems().stream()
                .map(OrderItemDto::from)
                .toList();
    }

    public static OrderDto from(Order order) {
        return new OrderDto(order);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPickupNumber() {
        return pickupNumber;
    }

    public void setPickupNumber(String pickupNumber) {
        this.pickupNumber = pickupNumber;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public List<OrderItemDto> getItems() {
        return items;
    }

    public void setItems(List<OrderItemDto> items) {
        this.items = items;
    }
}
