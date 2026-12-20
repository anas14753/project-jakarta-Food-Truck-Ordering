package com.foodtruck.api;

import com.foodtruck.entity.Category;

import java.util.ArrayList;
import java.util.List;

/** Public API view of a category with its menu items. */
public class CategoryDto {

    private Long id;
    private String name;
    private int displayOrder;
    private List<MenuItemDto> items = new ArrayList<>();

    public CategoryDto() {
    }

    private CategoryDto(Category category) {
        this.id = category.getId();
        this.name = category.getName();
        this.displayOrder = category.getDisplayOrder();
        this.items = category.getItems().stream()
                .map(MenuItemDto::from)
                .toList();
    }

    static CategoryDto from(Category category) {
        return new CategoryDto(category);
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

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public List<MenuItemDto> getItems() {
        return items;
    }

    public void setItems(List<MenuItemDto> items) {
        this.items = items;
    }
}
