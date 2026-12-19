package com.foodtruck.service;

import com.foodtruck.entity.Category;
import com.foodtruck.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MenuServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Test
    void getMenuByCategoryReturnsCategoriesFromRepository() {
        List<Category> categories = List.of(new Category(), new Category());
        when(categoryRepository.findAllWithItemsOrdered()).thenReturn(categories);

        MenuService menuService = new MenuService(categoryRepository);

        assertSame(categories, menuService.getMenuByCategory());
    }
}
