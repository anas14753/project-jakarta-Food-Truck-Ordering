package com.foodtruck.service;

import com.foodtruck.entity.Category;
import com.foodtruck.repository.CategoryRepository;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;

import java.util.List;

@Stateless
public class MenuService {

    @Inject
    private CategoryRepository categoryRepository;

    public MenuService() {
    }

    MenuService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public List<Category> getMenuByCategory() {
        return categoryRepository.findAllWithItemsOrdered();
    }
}
