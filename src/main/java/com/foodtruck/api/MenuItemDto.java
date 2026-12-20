package com.foodtruck.api;

import com.foodtruck.entity.MenuItem;

import java.math.BigDecimal;

/** Public API view of a menu item. Never exposes the JPA entity. */
public class MenuItemDto {

    private Long id;
    private String name;
    private String description;
    private BigDecimal price;
    private boolean available;

    public MenuItemDto() {
    }

    private MenuItemDto(MenuItem item) {
        this.id = item.getId();
        this.name = item.getName();
        this.description = item.getDescription();
        this.price = item.getPrice();
        this.available = item.isAvailable();
    }

    static MenuItemDto from(MenuItem item) {
        return new MenuItemDto(item);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }
}
