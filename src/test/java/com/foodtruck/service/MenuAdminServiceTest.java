package com.foodtruck.service;

import com.foodtruck.entity.Category;
import com.foodtruck.entity.MenuItem;
import com.foodtruck.repository.CategoryRepository;
import com.foodtruck.repository.MenuItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MenuAdminServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private MenuItemRepository menuItemRepository;

    private MenuAdminService service;

    @BeforeEach
    void setUp() {
        service = new MenuAdminService(categoryRepository, menuItemRepository);
    }

    private static Category category(long id, String name, int displayOrder) {
        Category category = new Category();
        category.setId(id);
        category.setName(name);
        category.setDisplayOrder(displayOrder);
        return category;
    }

    private static MenuItem item(long id, String name, BigDecimal price, boolean available) {
        MenuItem item = new MenuItem();
        item.setId(id);
        item.setName(name);
        item.setPrice(price);
        item.setAvailable(available);
        return item;
    }

    @Test
    void saveCategoryRejectsBlankNameAndNegativeDisplayOrder() {
        ValidationException error = assertThrows(ValidationException.class,
                () -> service.saveCategory(null, "   ", "-1"));

        assertEquals("Category name is required.", error.getErrors().get("name"));
        assertEquals("Display order must be 0 or more.", error.getErrors().get("displayOrder"));
        verifyNoInteractions(categoryRepository, menuItemRepository);
    }

    @Test
    void saveCategoryRejectsNonNumericDisplayOrder() {
        when(categoryRepository.findByName("Desserts")).thenReturn(null);

        ValidationException error = assertThrows(ValidationException.class,
                () -> service.saveCategory(null, " Desserts ", "abc"));

        assertEquals("Display order must be a whole number.", error.getErrors().get("displayOrder"));
        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void saveCategoryRejectsDuplicateName() {
        when(categoryRepository.findByName("Drinks")).thenReturn(category(3L, "Drinks", 3));

        ValidationException error = assertThrows(ValidationException.class,
                () -> service.saveCategory(null, " Drinks ", "4"));

        assertEquals("A category with this name already exists.", error.getErrors().get("name"));
        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void saveCategoryCreatesTrimmedCategoryWithParsedDisplayOrder() {
        when(categoryRepository.findByName("Desserts")).thenReturn(null);
        when(categoryRepository.save(any(Category.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Category saved = service.saveCategory(null, "  Desserts  ", " 4 ");

        assertEquals("Desserts", saved.getName());
        assertEquals(4, saved.getDisplayOrder());
        verify(categoryRepository).save(saved);
    }

    @Test
    void saveCategoryEditKeepsItsOwnNameAndUpdatesDisplayOrder() {
        Category sides = category(2L, "Sides", 2);
        when(categoryRepository.findById(2L)).thenReturn(sides);
        when(categoryRepository.findByName("Sides")).thenReturn(sides);
        when(categoryRepository.save(sides)).thenReturn(sides);

        Category saved = service.saveCategory(2L, "Sides", "5");

        assertEquals("Sides", saved.getName());
        assertEquals(5, saved.getDisplayOrder());
        verify(categoryRepository).save(sides);
    }

    @Test
    void saveMenuItemRejectsEveryInvalidPrice() {
        Category burgers = category(1L, "Burgers", 1);
        when(categoryRepository.findById(1L)).thenReturn(burgers);

        String[][] cases = {
                {"", "Price is required."},
                {"abc", "Price must be a valid amount (for example 8.50)."},
                {"0", "Price must be at least 0.01."},
                {"-1.00", "Price must be at least 0.01."},
                {"0.001", "Price must be at least 0.01."},
                {"1.999", "Price can have at most 2 decimal places."},
                {"100000000.00", "Price must be at most 99999999.99."}
        };
        for (String[] value : cases) {
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.saveMenuItem(null, "1", "Test item", "desc", value[0], true));
            assertEquals(value[1], error.getErrors().get("price"), "For price: " + value[0]);
        }
        verify(menuItemRepository, never()).save(any(MenuItem.class));
    }

    @Test
    void saveMenuItemRejectsBlankNameMissingCategoryAndLongDescription() {
        when(categoryRepository.findById(999L)).thenReturn(null);

        ValidationException error = assertThrows(ValidationException.class,
                () -> service.saveMenuItem(null, "999", "   ", "x".repeat(256), "3.00", true));

        assertEquals("Choose a valid category.", error.getErrors().get("categoryId"));
        assertEquals("Item name is required.", error.getErrors().get("name"));
        assertNotNull(error.getErrors().get("description"));
        verify(menuItemRepository, never()).save(any(MenuItem.class));
    }

    @Test
    void saveMenuItemRejectsNonNumericCategoryId() {
        ValidationException error = assertThrows(ValidationException.class,
                () -> service.saveMenuItem(null, "abc", "Brownie", "", "3.00", true));

        assertEquals("Choose a valid category.", error.getErrors().get("categoryId"));
        verifyNoInteractions(categoryRepository, menuItemRepository);
    }

    @Test
    void saveMenuItemCreatesItemAndNormalizesPriceAndText() {
        Category desserts = category(100L, "Desserts", 4);
        when(categoryRepository.findById(100L)).thenReturn(desserts);
        when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MenuItem saved = service.saveMenuItem(null, "100", "  Brownie  ", "  Warm chocolate  ", " 3.5 ", true);

        assertEquals(desserts, saved.getCategory());
        assertEquals("Brownie", saved.getName());
        assertEquals("Warm chocolate", saved.getDescription());
        assertEquals(new BigDecimal("3.50"), saved.getPrice());
        assertTrue(saved.isAvailable());
        verify(menuItemRepository).save(saved);
    }

    @Test
    void setAvailabilityChangesAndSavesTheItem() {
        MenuItem fries = item(4L, "Fries", new BigDecimal("3.50"), true);
        when(menuItemRepository.findById(4L)).thenReturn(fries);
        when(menuItemRepository.save(fries)).thenReturn(fries);

        MenuItem saved = service.setAvailability(4L, false);

        assertFalse(saved.isAvailable());
        verify(menuItemRepository).save(fries);
    }

    @Test
    void setAvailabilityRejectsUnknownItem() {
        assertThrows(IllegalArgumentException.class, () -> service.setAvailability(null, false));
        when(menuItemRepository.findById(99L)).thenReturn(null);
        assertThrows(IllegalArgumentException.class, () -> service.setAvailability(99L, false));
        verify(menuItemRepository, never()).save(any(MenuItem.class));
    }

    @Test
    void deleteMenuItemDisablesAnItemUsedByPastOrders() {
        MenuItem burger = item(1L, "Classic Burger", new BigDecimal("8.50"), true);
        when(menuItemRepository.findById(1L)).thenReturn(burger);
        when(menuItemRepository.countOrderReferences(1L)).thenReturn(2L);
        when(menuItemRepository.save(burger)).thenReturn(burger);

        String message = service.deleteMenuItem(1L);

        assertTrue(message.contains("used by past orders"));
        assertTrue(message.contains("disabled instead of deleted"));
        assertFalse(burger.isAvailable());
        verify(menuItemRepository).save(burger);
        verify(menuItemRepository, never()).delete(any(MenuItem.class));
    }

    @Test
    void deleteMenuItemDeletesAnUnusedItem() {
        MenuItem water = item(8L, "Water", new BigDecimal("1.50"), true);
        when(menuItemRepository.findById(8L)).thenReturn(water);
        when(menuItemRepository.countOrderReferences(8L)).thenReturn(0L);

        String message = service.deleteMenuItem(8L);

        assertTrue(message.contains("was deleted"));
        verify(menuItemRepository).delete(water);
        verify(menuItemRepository, never()).save(any(MenuItem.class));
    }

    @Test
    void deleteMenuItemRejectsUnknownItem() {
        assertThrows(IllegalArgumentException.class, () -> service.deleteMenuItem(null));
        when(menuItemRepository.findById(99L)).thenReturn(null);
        assertThrows(IllegalArgumentException.class, () -> service.deleteMenuItem(99L));
        verify(menuItemRepository, never()).delete(any(MenuItem.class));
    }
}
