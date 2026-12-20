package com.foodtruck.repository;

import com.foodtruck.entity.Category;
import com.foodtruck.entity.MenuItem;
import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderItem;
import com.foodtruck.entity.OrderStatus;
import com.foodtruck.entity.Role;
import com.foodtruck.entity.User;
import com.foodtruck.service.Cart;
import com.foodtruck.service.CartService;
import com.foodtruck.service.ConflictException;
import com.foodtruck.service.MenuAdminService;
import com.foodtruck.service.OrderReadyEvent;
import com.foodtruck.service.OrderService;
import com.foodtruck.service.PasswordHasher;
import com.foodtruck.service.PickupNumberGenerator;
import com.foodtruck.service.ValidationException;
import jakarta.enterprise.event.Event;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.Persistence;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Integration tests against a real in-memory H2 database. Each test gets a
 * fresh database so seed data and inserted rows cannot leak between tests.
 */
class PersistenceIntegrationTest {

    private static final AtomicInteger DB_COUNTER = new AtomicInteger();

    private EntityManagerFactory emf;
    private EntityManager em;

    private UserRepository users;
    private CategoryRepository categories;
    private MenuItemRepository menuItems;
    private OrderRepository orders;

    @BeforeEach
    void setUp() {
        String url = "jdbc:h2:mem:foodtruck_test_" + DB_COUNTER.incrementAndGet() + ";DB_CLOSE_DELAY=-1";
        emf = Persistence.createEntityManagerFactory("foodtruckTestPU",
                Map.of("jakarta.persistence.jdbc.url", url));
        em = emf.createEntityManager();

        users = new UserRepository();
        users.setEntityManager(em);
        categories = new CategoryRepository();
        categories.setEntityManager(em);
        menuItems = new MenuItemRepository();
        menuItems.setEntityManager(em);
        orders = new OrderRepository();
        orders.setEntityManager(em);
    }

    @AfterEach
    void tearDown() {
        if (em != null && em.isOpen()) {
            em.close();
        }
        if (emf != null && emf.isOpen()) {
            emf.close();
        }
    }

    private void inTransaction(Runnable action) {
        em.getTransaction().begin();
        try {
            action.run();
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        }
    }

    @Test
    void importSqlSeedsThreeCategoriesAndEightMenuItems() {
        List<Category> all = categories.findAllOrdered();
        assertEquals(3, all.size());
        assertEquals(List.of("Burgers", "Sides", "Drinks"),
                all.stream().map(Category::getName).toList());

        List<MenuItem> items = menuItems.findAllWithCategory();
        assertEquals(8, items.size());
        assertTrue(items.stream().anyMatch(item -> !item.isAvailable()));
        assertTrue(items.stream().allMatch(item -> item.getCategory() != null));

        Long burgersId = categories.findByName("Burgers").getId();
        assertEquals(3, menuItems.findByCategoryId(burgersId).size());
        assertEquals(7, menuItems.findAvailable().size());
    }

    @Test
    void findAllWithItemsOrderedEagerlyLoadsAllCategoriesAndItems() {
        List<Category> all = categories.findAllWithItemsOrdered();

        assertEquals(3, all.size());
        assertEquals(List.of("Burgers", "Sides", "Drinks"),
                all.stream().map(Category::getName).toList());
        assertEquals(8, all.stream().mapToInt(category -> category.getItems().size()).sum());

        em.clear();

        int itemCount = 0;
        boolean hasUnavailableVeggieBurger = false;
        for (Category category : all) {
            for (MenuItem item : category.getItems()) {
                itemCount++;
                if ("Veggie Burger".equals(item.getName())) {
                    assertFalse(item.isAvailable());
                    hasUnavailableVeggieBurger = true;
                }
            }
        }
        assertEquals(8, itemCount);
        assertTrue(hasUnavailableVeggieBurger);
    }

    @Test
    void newCategoryAndMenuItemGetIdsAtLeastOneHundred() {
        Category desserts = new Category();
        desserts.setName("Desserts");
        desserts.setDisplayOrder(4);
        inTransaction(() -> categories.save(desserts));

        assertNotNull(desserts.getId());
        assertTrue(desserts.getId() >= 100);

        MenuItem brownie = new MenuItem();
        brownie.setCategory(desserts);
        brownie.setName("Brownie");
        brownie.setDescription("Chocolate brownie");
        brownie.setPrice(new BigDecimal("3.75"));
        brownie.setAvailable(true);
        inTransaction(() -> menuItems.save(brownie));

        assertNotNull(brownie.getId());
        assertTrue(brownie.getId() >= 100);
        assertNotNull(categories.findByName("Desserts"));
    }

    @Test
    void orderItemKeepsSnapshotWhenMenuItemIsRenamedAndRepriced() {
        MenuItem burger = menuItems.findById(1L);
        String originalName = burger.getName();
        BigDecimal originalPrice = burger.getPrice();

        Order order = new Order();
        order.setPickupNumber("P-1001");
        order.setCustomerName("Alice");
        order.setStatus(OrderStatus.RECEIVED);
        OrderItem item = new OrderItem(burger, 2);
        order.addItem(item);
        order.setTotalAmount(item.getLineTotal());
        inTransaction(() -> orders.save(order));

        assertNotNull(order.getId());

        inTransaction(() -> {
            MenuItem managed = menuItems.findById(1L);
            managed.setName("Renamed Burger");
            managed.setPrice(new BigDecimal("99.99"));
        });

        em.clear();
        Order reloaded = orders.findByPickupNumber("P-1001");
        assertNotNull(reloaded);
        OrderItem stored = reloaded.getItems().get(0);
        assertEquals(originalName, stored.getItemName());
        assertEquals(0, originalPrice.compareTo(stored.getUnitPrice()));
        assertEquals(0, originalPrice.multiply(BigDecimal.valueOf(2)).compareTo(stored.getLineTotal()));
        assertEquals("Renamed Burger", menuItems.findById(1L).getName());
    }

    @Test
    void orderVersionStartsAtZeroAndIncrementsOnUpdate() {
        MenuItem fries = menuItems.findById(4L);
        Order order = new Order();
        order.setPickupNumber("P-2002");
        order.setCustomerName("Bob");
        order.setStatus(OrderStatus.RECEIVED);
        OrderItem item = new OrderItem(fries, 1);
        order.addItem(item);
        order.setTotalAmount(item.getLineTotal());
        inTransaction(() -> orders.save(order));

        assertEquals(0L, order.getVersion());

        Long orderId = order.getId();
        inTransaction(() -> orders.findById(orderId).setStatus(OrderStatus.PREPARING));

        em.clear();
        Order reloaded = orders.findById(orderId);
        assertEquals(1L, reloaded.getVersion());
        assertEquals(OrderStatus.PREPARING, reloaded.getStatus());
    }

    @SuppressWarnings("unchecked")
    @Test
    void orderServicePlacesOrderWithServerTotalAndEagerlyLoadsItems() {
        OrderService orderService = new OrderService(orders, menuItems,
                new PickupNumberGenerator(orders), Mockito.mock(Event.class));
        CartService cartService = new CartService(menuItems);
        Cart cart = new Cart();
        cartService.addItem(cart, 1L, 2);
        cartService.addItem(cart, 4L, 3);

        Order[] placed = new Order[1];
        inTransaction(() -> placed[0] = orderService.placeOrder(cart, "  Alice  "));

        Order order = placed[0];
        assertNotNull(order.getId());
        assertEquals("P-0001", order.getPickupNumber());
        assertEquals(0, new BigDecimal("27.50").compareTo(order.getTotalAmount()));
        assertEquals("Alice", order.getCustomerName());
        assertEquals(OrderStatus.RECEIVED, order.getStatus());
        assertEquals(2, order.getItems().size());

        String pickupNumber = order.getPickupNumber();
        em.clear();
        Order reloaded = orderService.findByPickupNumber(pickupNumber.toLowerCase(Locale.ROOT));
        em.clear();
        assertNotNull(reloaded);
        assertEquals(2, reloaded.getItems().size());
        assertEquals("Classic Burger", reloaded.getItems().get(0).getItemName());
        assertEquals("Fries", reloaded.getItems().get(1).getItemName());
    }

    @SuppressWarnings("unchecked")
    @Test
    void orderServiceAssignsDistinctPickupNumbers() {
        OrderService orderService = new OrderService(orders, menuItems,
                new PickupNumberGenerator(orders), Mockito.mock(Event.class));
        CartService cartService = new CartService(menuItems);
        Cart cart = new Cart();
        cartService.addItem(cart, 4L, 1);
        Order[] placed = new Order[2];
        inTransaction(() -> placed[0] = orderService.placeOrder(cart, null));
        inTransaction(() -> placed[1] = orderService.placeOrder(cart, null));

        assertNotNull(placed[0].getPickupNumber());
        assertNotNull(placed[1].getPickupNumber());
        assertFalse(placed[0].getPickupNumber().equals(placed[1].getPickupNumber()));
    }

    @SuppressWarnings("unchecked")
    @Test
    void orderServiceChangeStatusPersistsThroughTransitionsAndFiresReadyEventOnce() {
        Event<OrderReadyEvent> readyEvents = Mockito.mock(Event.class);
        OrderService orderService = new OrderService(orders, menuItems,
                new PickupNumberGenerator(orders), readyEvents);
        CartService cartService = new CartService(menuItems);
        Cart cart = new Cart();
        cartService.addItem(cart, 4L, 1);
        Order[] placed = new Order[1];
        inTransaction(() -> placed[0] = orderService.placeOrder(cart, null));
        Long orderId = placed[0].getId();
        String pickupNumber = placed[0].getPickupNumber();

        inTransaction(() -> orderService.changeStatus(orderId, OrderStatus.PREPARING, 0L));
        em.clear();
        Order preparing = orders.findById(orderId);
        assertEquals(OrderStatus.PREPARING, preparing.getStatus());
        assertEquals(1L, preparing.getVersion());
        verifyNoInteractions(readyEvents);

        inTransaction(() -> orderService.changeStatus(orderId, OrderStatus.READY, 1L));
        em.clear();
        Order ready = orders.findById(orderId);
        assertEquals(OrderStatus.READY, ready.getStatus());
        assertEquals(2L, ready.getVersion());
        assertEquals(1, ready.getItems().size());
        verify(readyEvents).fire(new OrderReadyEvent(orderId, pickupNumber));

        inTransaction(() -> orderService.changeStatus(orderId, OrderStatus.COLLECTED, 2L));
        em.clear();
        Order collected = orders.findById(orderId);
        assertEquals(OrderStatus.COLLECTED, collected.getStatus());
        assertEquals(3L, collected.getVersion());
    }

    @SuppressWarnings("unchecked")
    @Test
    void orderServiceTurnsRealOptimisticLockRaceIntoConflictException() {
        Event<OrderReadyEvent> readyEvents = Mockito.mock(Event.class);
        OrderService orderService = new OrderService(orders, menuItems,
                new PickupNumberGenerator(orders), readyEvents);
        CartService cartService = new CartService(menuItems);
        Cart cart = new Cart();
        cartService.addItem(cart, 4L, 1);
        Order[] placed = new Order[1];
        inTransaction(() -> placed[0] = orderService.placeOrder(cart, null));
        Long orderId = placed[0].getId();
        em.clear();

        EntityManager otherEm = emf.createEntityManager();
        try {
            OrderRepository otherOrders = new OrderRepository();
            otherOrders.setEntityManager(otherEm);
            MenuItemRepository otherMenuItems = new MenuItemRepository();
            otherMenuItems.setEntityManager(otherEm);
            OrderService otherService = new OrderService(otherOrders, otherMenuItems,
                    new PickupNumberGenerator(otherOrders), readyEvents);

            // The second kitchen screen starts a transaction and loads version 0.
            otherEm.getTransaction().begin();
            Order staleCopy = otherOrders.findById(orderId);
            assertEquals(0L, staleCopy.getVersion());
            assertEquals(OrderStatus.RECEIVED, staleCopy.getStatus());

            // The first kitchen screen moves RECEIVED -> PREPARING and commits.
            inTransaction(() -> orderService.changeStatus(orderId, OrderStatus.PREPARING, 0L));

            // The second screen tries to use its old copy; the versioned UPDATE
            // fails at flush and must surface as the same ConflictException.
            ConflictException error = assertThrows(ConflictException.class,
                    () -> otherService.changeStatus(orderId, OrderStatus.CANCELLED, 0L));
            assertTrue(error.getMessage().contains("Reload"));
            assertTrue(error.getCause() instanceof OptimisticLockException);
            if (otherEm.getTransaction().isActive()) {
                otherEm.getTransaction().rollback();
            }

            em.clear();
            Order reloaded = orders.findById(orderId);
            assertEquals(OrderStatus.PREPARING, reloaded.getStatus());
            assertEquals(1L, reloaded.getVersion());
            verifyNoInteractions(readyEvents);
        } finally {
            if (otherEm.getTransaction().isActive()) {
                otherEm.getTransaction().rollback();
            }
            otherEm.close();
        }
    }

    private void saveOrder(String pickupNumber, OrderStatus status, String createdAt,
                           long itemId, int quantity) {
        MenuItem item = menuItems.findById(itemId);
        Order order = new Order();
        order.setPickupNumber(pickupNumber);
        order.setStatus(status);
        order.setCreatedAt(LocalDateTime.parse(createdAt));
        OrderItem line = new OrderItem(item, quantity);
        order.addItem(line);
        order.setTotalAmount(line.getLineTotal());
        orders.save(order);
    }

    @SuppressWarnings("unchecked")
    @Test
    void kitchenQueueReturnsActiveOrdersOldestFirstWithLoadedItems() {
        inTransaction(() -> saveOrder("P-3001", OrderStatus.RECEIVED, "2026-01-01T10:03:00", 4L, 1));
        inTransaction(() -> saveOrder("P-3002", OrderStatus.PREPARING, "2026-01-01T10:01:00", 4L, 2));
        inTransaction(() -> saveOrder("P-3003", OrderStatus.READY, "2026-01-01T10:02:00", 4L, 3));
        inTransaction(() -> saveOrder("P-3004", OrderStatus.COLLECTED, "2026-01-01T10:00:00", 4L, 1));
        inTransaction(() -> saveOrder("P-3005", OrderStatus.CANCELLED, "2026-01-01T10:04:00", 4L, 1));
        em.clear();

        OrderService orderService = new OrderService(orders, menuItems,
                new PickupNumberGenerator(orders), Mockito.mock(Event.class));
        List<Order> queue = orderService.findKitchenQueue();
        em.clear();

        assertEquals(List.of("P-3002", "P-3003", "P-3001"),
                queue.stream().map(Order::getPickupNumber).toList());
        assertEquals(3, queue.stream().mapToInt(order -> order.getItems().size()).sum());
        assertEquals(2, queue.get(0).getItems().get(0).getQuantity());
    }

    @Test
    void importSqlSeedsKitchenAndAdminUsersWithBcryptHashes() {
        PasswordHasher hasher = new PasswordHasher();

        User chef = users.findByUsername("chef");
        assertNotNull(chef);
        assertEquals(Role.KITCHEN, chef.getRole());
        assertTrue(chef.getPasswordHash().startsWith("$2a$12$"));
        assertTrue(hasher.matches("kitchen123", chef.getPasswordHash()));
        assertFalse(hasher.matches("wrong", chef.getPasswordHash()));

        User admin = users.findByUsername("admin");
        assertNotNull(admin);
        assertEquals(Role.ADMIN, admin.getRole());
        assertTrue(admin.getPasswordHash().startsWith("$2a$12$"));
        assertTrue(hasher.matches("admin123", admin.getPasswordHash()));

        Object storedRole = em.createNativeQuery("SELECT role FROM users WHERE username = 'chef'")
                .getSingleResult();
        assertEquals("KITCHEN", storedRole);
    }

    @Test
    void userPersistsAndIsFoundByUsernameWithStringRole() {
        User user = new User();
        user.setUsername("linecook");
        user.setPasswordHash("hashed-password");
        user.setRole(Role.KITCHEN);
        inTransaction(() -> users.save(user));

        assertNotNull(user.getId());
        assertTrue(user.getId() >= 100);
        em.clear();

        User found = users.findByUsername("linecook");
        assertNotNull(found);
        assertEquals(Role.KITCHEN, found.getRole());

        Object storedRole = em.createNativeQuery("SELECT role FROM users WHERE username = :username")
                .setParameter("username", "linecook")
                .getSingleResult();
        assertEquals("KITCHEN", storedRole);
        assertFalse(found.getCreatedAt() == null);
    }

    @Test
    void adminServiceRejectsInvalidPriceAndLeavesMenuUnchanged() {
        MenuAdminService admin = new MenuAdminService(categories, menuItems);

        ValidationException error = assertThrows(ValidationException.class, () ->
                inTransaction(() -> admin.saveMenuItem(null, "1", "Bad Price", "desc", "-1.00", true)));

        assertEquals("Price must be at least 0.01.", error.getErrors().get("price"));
        em.clear();
        assertEquals(8, menuItems.findAllWithCategory().size());
    }

    @Test
    void adminAvailabilityToggleChangesPublicMenu() {
        MenuAdminService admin = new MenuAdminService(categories, menuItems);

        inTransaction(() -> admin.setAvailability(4L, false));
        em.clear();
        assertEquals(false, menuItems.findById(4L).isAvailable());
        assertFalse(menuPublicItem(4L).isAvailable());

        inTransaction(() -> admin.setAvailability(4L, true));
        em.clear();
        assertTrue(menuItems.findById(4L).isAvailable());
        assertTrue(menuPublicItem(4L).isAvailable());
    }

    @SuppressWarnings("unchecked")
    @Test
    void adminMenuEditKeepsOldOrderPriceAndName() {
        MenuAdminService admin = new MenuAdminService(categories, menuItems);
        OrderService orderService = new OrderService(orders, menuItems,
                new PickupNumberGenerator(orders), Mockito.mock(Event.class));
        CartService cartService = new CartService(menuItems);
        Cart cart = new Cart();
        cartService.addItem(cart, 1L, 2);
        Order[] placed = new Order[1];
        inTransaction(() -> placed[0] = orderService.placeOrder(cart, "Alice"));
        String pickupNumber = placed[0].getPickupNumber();
        assertEquals(0, new BigDecimal("17.00").compareTo(placed[0].getTotalAmount()));

        inTransaction(() -> admin.saveMenuItem(
                1L, "1", "Deluxe Burger", "New recipe", "10.25", true));
        em.clear();

        Order reloaded = orderService.findByPickupNumber(pickupNumber);
        assertNotNull(reloaded);
        assertEquals(0, new BigDecimal("17.00").compareTo(reloaded.getTotalAmount()));
        OrderItem line = reloaded.getItems().get(0);
        assertEquals("Classic Burger", line.getItemName());
        assertEquals(0, new BigDecimal("8.50").compareTo(line.getUnitPrice()));
        assertEquals(0, new BigDecimal("17.00").compareTo(line.getLineTotal()));

        MenuItem updated = menuItems.findById(1L);
        assertEquals("Deluxe Burger", updated.getName());
        assertEquals(0, new BigDecimal("10.25").compareTo(updated.getPrice()));
    }

    @SuppressWarnings("unchecked")
    @Test
    void adminDeleteDisablesUsedItemAndDeletesUnusedItem() {
        MenuAdminService admin = new MenuAdminService(categories, menuItems);
        OrderService orderService = new OrderService(orders, menuItems,
                new PickupNumberGenerator(orders), Mockito.mock(Event.class));
        CartService cartService = new CartService(menuItems);
        Cart cart = new Cart();
        cartService.addItem(cart, 4L, 1);
        Order[] placed = new Order[1];
        inTransaction(() -> placed[0] = orderService.placeOrder(cart, null));

        String[] messages = new String[1];
        inTransaction(() -> messages[0] = admin.deleteMenuItem(4L));
        assertTrue(messages[0].contains("disabled instead of deleted"));
        em.clear();
        MenuItem fries = menuItems.findById(4L);
        assertNotNull(fries);
        assertFalse(fries.isAvailable());
        Order reloaded = orderService.findByPickupNumber(placed[0].getPickupNumber());
        assertEquals("Fries", reloaded.getItems().get(0).getItemName());

        inTransaction(() -> messages[0] = admin.deleteMenuItem(8L));
        assertTrue(messages[0].contains("was deleted"));
        em.clear();
        assertNull(menuItems.findById(8L));
    }

    @Test
    void adminServiceCreatesCategoryAndItemAndRejectsDuplicateCategoryName() {
        MenuAdminService admin = new MenuAdminService(categories, menuItems);
        Category[] savedCategory = new Category[1];
        inTransaction(() -> savedCategory[0] = admin.saveCategory(null, " Desserts ", "4"));
        assertEquals("Desserts", savedCategory[0].getName());
        assertEquals(4, savedCategory[0].getDisplayOrder());
        assertTrue(savedCategory[0].getId() >= 100);

        ValidationException duplicate = assertThrows(ValidationException.class, () ->
                inTransaction(() -> admin.saveCategory(null, "Desserts", "5")));
        assertEquals("A category with this name already exists.", duplicate.getErrors().get("name"));

        em.clear();
        Category desserts = categories.findByName("Desserts");
        assertNotNull(desserts);
        MenuItem[] savedItem = new MenuItem[1];
        inTransaction(() -> savedItem[0] = admin.saveMenuItem(
                null, String.valueOf(desserts.getId()), "Brownie", " Chocolate ", "3.5", true));
        assertEquals("Brownie", savedItem[0].getName());
        assertEquals("Chocolate", savedItem[0].getDescription());
        assertEquals(new BigDecimal("3.50"), savedItem[0].getPrice());
        assertTrue(savedItem[0].getId() >= 100);
        assertTrue(savedItem[0].isAvailable());
    }

    private MenuItem menuPublicItem(long id) {
        return categories.findAllWithItemsOrdered().stream()
                .flatMap(category -> category.getItems().stream())
                .filter(item -> Long.valueOf(id).equals(item.getId()))
                .findFirst()
                .orElseThrow();
    }
}
