package com.foodtruck.service;

import com.foodtruck.entity.Category;
import com.foodtruck.repository.CategoryRepository;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;

import java.util.List;

/**
 * Public menu query used by the menu page and the read-only menu API. Loads
 * categories and their items eagerly in display order so the view can render
 * after the transaction ends.
 */
@Stateless
public class MenuService {

    @Inject
    private CategoryRepository categoryRepository;

    public MenuService() {
    }

    MenuService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    /** Returns categories in display order with their menu items loaded. */
    public List<Category> getMenuByCategory() {
        return categoryRepository.findAllWithItemsOrdered();
    }
}
