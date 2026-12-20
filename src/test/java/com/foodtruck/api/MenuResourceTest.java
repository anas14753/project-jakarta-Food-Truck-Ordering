package com.foodtruck.api;

import com.foodtruck.entity.Category;
import com.foodtruck.entity.MenuItem;
import com.foodtruck.service.MenuService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MenuResourceTest {

    @Mock
    private MenuService menuService;

    @Test
    void menuReturnsCategoriesAndAllItemsIncludingUnavailableOnes() {
        Category burgers = new Category();
        burgers.setId(1L);
        burgers.setName("Burgers");
        burgers.setDisplayOrder(1);

        MenuItem classic = new MenuItem();
        classic.setId(1L);
        classic.setName("Classic Burger");
        classic.setDescription("Beef patty");
        classic.setPrice(new BigDecimal("8.50"));
        classic.setAvailable(true);
        burgers.getItems().add(classic);

        MenuItem veggie = new MenuItem();
        veggie.setId(3L);
        veggie.setName("Veggie Burger");
        veggie.setDescription("Plant-based patty");
        veggie.setPrice(new BigDecimal("8.00"));
        veggie.setAvailable(false);
        burgers.getItems().add(veggie);

        when(menuService.getMenuByCategory()).thenReturn(List.of(burgers));

        List<CategoryDto> result = new MenuResource(menuService).getMenu();

        assertEquals(1, result.size());
        CategoryDto category = result.get(0);
        assertEquals(1L, category.getId());
        assertEquals("Burgers", category.getName());
        assertEquals(1, category.getDisplayOrder());
        assertEquals(2, category.getItems().size());

        MenuItemDto available = category.getItems().get(0);
        assertEquals(1L, available.getId());
        assertEquals("Classic Burger", available.getName());
        assertEquals(new BigDecimal("8.50"), available.getPrice());
        assertTrue(available.isAvailable());

        MenuItemDto unavailable = category.getItems().get(1);
        assertEquals("Veggie Burger", unavailable.getName());
        assertFalse(unavailable.isAvailable());
    }
}
