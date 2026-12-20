package com.foodtruck.service;

import com.foodtruck.entity.Category;
import com.foodtruck.entity.MenuItem;
import com.foodtruck.repository.CategoryRepository;
import com.foodtruck.repository.MenuItemRepository;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin menu management: create/edit categories and menu items, toggle item
 * availability, and remove items without breaking past orders.
 *
 * <p>All form input is validated on the server. Prices are stored as
 * BigDecimal with two decimal places. Editing or disabling a menu item never
 * changes past orders because {@code OrderItem} keeps its own name and price
 * snapshot.</p>
 */
@Stateless
public class MenuAdminService {

    public static final int MAX_CATEGORY_NAME = 80;
    public static final int MAX_ITEM_NAME = 100;
    public static final int MAX_DESCRIPTION = 255;
    public static final BigDecimal MIN_PRICE = new BigDecimal("0.01");
    public static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    @Inject
    private CategoryRepository categoryRepository;

    @Inject
    private MenuItemRepository menuItemRepository;

    public MenuAdminService() {
    }

    public MenuAdminService(CategoryRepository categoryRepository,
                            MenuItemRepository menuItemRepository) {
        this.categoryRepository = categoryRepository;
        this.menuItemRepository = menuItemRepository;
    }

    public List<Category> listCategories() {
        return categoryRepository.findAllOrdered();
    }

    public List<MenuItem> listItems() {
        return menuItemRepository.findAllWithCategory();
    }

    public Category findCategory(Long id) {
        return id == null ? null : categoryRepository.findById(id);
    }

    public MenuItem findMenuItem(Long id) {
        return id == null ? null : menuItemRepository.findById(id);
    }

    /**
     * Validates and saves a category: required unique name up to 80
     * characters and a non-negative whole display order.
     */
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public Category saveCategory(Long id, String rawName, String rawDisplayOrder) {
        Category category = null;
        if (id != null) {
            category = categoryRepository.findById(id);
            if (category == null) {
                throw new IllegalArgumentException("Category not found.");
            }
        }

        Map<String, String> errors = new LinkedHashMap<>();
        String name = normalize(rawName);
        if (name == null) {
            errors.put("name", "Category name is required.");
        } else if (name.length() > MAX_CATEGORY_NAME) {
            errors.put("name", "Category name must be at most " + MAX_CATEGORY_NAME + " characters.");
        } else {
            Category duplicate = categoryRepository.findByName(name);
            if (duplicate != null && !duplicate.getId().equals(id)) {
                errors.put("name", "A category with this name already exists.");
            }
        }

        Integer displayOrder = parseDisplayOrder(rawDisplayOrder, errors);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }

        Category target = category == null ? new Category() : category;
        target.setName(name);
        target.setDisplayOrder(displayOrder);
        return categoryRepository.save(target);
    }

    /**
     * Validates and saves a menu item: existing category, required name up to
     * 100 characters, optional description up to 255, and a price from 0.01
     * to 99999999.99 with at most two decimal places.
     */
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public MenuItem saveMenuItem(Long id, String rawCategoryId, String rawName,
                                 String rawDescription, String rawPrice, boolean available) {
        MenuItem item = null;
        if (id != null) {
            item = menuItemRepository.findById(id);
            if (item == null) {
                throw new IllegalArgumentException("Menu item not found.");
            }
        }

        Map<String, String> errors = new LinkedHashMap<>();
        Category category = resolveCategory(rawCategoryId, errors);

        String name = normalize(rawName);
        if (name == null) {
            errors.put("name", "Item name is required.");
        } else if (name.length() > MAX_ITEM_NAME) {
            errors.put("name", "Item name must be at most " + MAX_ITEM_NAME + " characters.");
        }

        String description = normalize(rawDescription);
        if (description != null && description.length() > MAX_DESCRIPTION) {
            errors.put("description", "Description must be at most " + MAX_DESCRIPTION + " characters.");
        }

        BigDecimal price = parsePrice(rawPrice, errors);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }

        MenuItem target = item == null ? new MenuItem() : item;
        target.setCategory(category);
        target.setName(name);
        target.setDescription(description);
        target.setPrice(price);
        target.setAvailable(available);
        return menuItemRepository.save(target);
    }

    /** Turns an existing menu item on or off for future orders. */
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public MenuItem setAvailability(Long itemId, boolean available) {
        MenuItem item = itemId == null ? null : menuItemRepository.findById(itemId);
        if (item == null) {
            throw new IllegalArgumentException("Menu item not found.");
        }
        item.setAvailable(available);
        return menuItemRepository.save(item);
    }

    /**
     * Deletes an item only when no order ever referenced it. An item used by
     * past orders is disabled instead, so order history stays valid.
     */
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public String deleteMenuItem(Long itemId) {
        MenuItem item = itemId == null ? null : menuItemRepository.findById(itemId);
        if (item == null) {
            throw new IllegalArgumentException("Menu item not found.");
        }
        if (menuItemRepository.countOrderReferences(itemId) > 0) {
            item.setAvailable(false);
            menuItemRepository.save(item);
            return "Item \"" + item.getName()
                    + "\" is used by past orders and was disabled instead of deleted.";
        }
        menuItemRepository.delete(item);
        return "Item \"" + item.getName() + "\" was deleted.";
    }

    private Category resolveCategory(String rawCategoryId, Map<String, String> errors) {
        if (rawCategoryId == null || rawCategoryId.isBlank()) {
            errors.put("categoryId", "Category is required.");
            return null;
        }
        Long categoryId;
        try {
            categoryId = Long.valueOf(rawCategoryId.trim());
        } catch (NumberFormatException e) {
            errors.put("categoryId", "Choose a valid category.");
            return null;
        }
        Category category = categoryRepository.findById(categoryId);
        if (category == null) {
            errors.put("categoryId", "Choose a valid category.");
        }
        return category;
    }

    private static Integer parseDisplayOrder(String raw, Map<String, String> errors) {
        if (raw == null || raw.isBlank()) {
            errors.put("displayOrder", "Display order is required.");
            return null;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 0) {
                errors.put("displayOrder", "Display order must be 0 or more.");
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            errors.put("displayOrder", "Display order must be a whole number.");
            return null;
        }
    }

    private static BigDecimal parsePrice(String raw, Map<String, String> errors) {
        if (raw == null || raw.isBlank()) {
            errors.put("price", "Price is required.");
            return null;
        }
        BigDecimal value;
        try {
            value = new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            errors.put("price", "Price must be a valid amount (for example 8.50).");
            return null;
        }
        if (value.compareTo(MIN_PRICE) < 0) {
            errors.put("price", "Price must be at least 0.01.");
            return null;
        }
        if (value.compareTo(MAX_PRICE) > 0) {
            errors.put("price", "Price must be at most " + MAX_PRICE.toPlainString() + ".");
            return null;
        }
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            errors.put("price", "Price can have at most 2 decimal places.");
            return null;
        }
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
