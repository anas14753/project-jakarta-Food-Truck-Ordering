package com.foodtruck.service;

import com.foodtruck.AppConstants;
import com.foodtruck.entity.MenuItem;
import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderItem;
import com.foodtruck.entity.OrderStatus;
import com.foodtruck.repository.MenuItemRepository;
import com.foodtruck.repository.OrderRepository;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.persistence.OptimisticLockException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Order placement, lookup, and status changes.
 *
 * <p>{@link #placeOrder(Cart, String)} is the only way an order is created.
 * It validates the cart against current database rows, snapshots prices into
 * {@link OrderItem}s, and computes the total on the server inside a single
 * transaction. Pickup numbers come from sequence-generated order ids, so two
 * concurrent checkouts can never receive the same number.</p>
 *
 * <p>{@link #changeStatus(Long, OrderStatus, Long)} is the only method that
 * changes the status of an existing order.</p>
 */
@Stateless
public class OrderService {

    public static final int MAX_CUSTOMER_NAME_LENGTH = 100;

    private static final List<OrderStatus> ACTIVE_STATUSES =
            List.of(OrderStatus.RECEIVED, OrderStatus.PREPARING, OrderStatus.READY);

    @Inject
    private OrderRepository orderRepository;

    @Inject
    private MenuItemRepository menuItemRepository;

    @Inject
    private PickupNumberGenerator pickupNumberGenerator;

    @Inject
    private Event<OrderReadyEvent> readyEvents;

    public OrderService() {
    }

    public OrderService(OrderRepository orderRepository,
                        MenuItemRepository menuItemRepository,
                        PickupNumberGenerator pickupNumberGenerator,
                        Event<OrderReadyEvent> readyEvents) {
        this.orderRepository = orderRepository;
        this.menuItemRepository = menuItemRepository;
        this.pickupNumberGenerator = pickupNumberGenerator;
        this.readyEvents = readyEvents;
    }

    /**
     * Creates one order for the cart after validating quantities, current
     * menu availability and the customer name. Names, prices, line totals and
     * the grand total are computed on the server; the order is saved with a
     * new pickup number in the same transaction.
     */
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public Order placeOrder(Cart cart, String customerName) {
        if (cart == null || cart.isEmpty()) {
            throw new IllegalArgumentException("Your cart is empty.");
        }
        String cleanName = normalizeCustomerName(customerName);

        Order order = new Order();
        order.setStatus(OrderStatus.RECEIVED);
        order.setCustomerName(cleanName);

        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : cart.getQuantities().entrySet()) {
            Long itemId = entry.getKey();
            Integer rawQuantity = entry.getValue();
            int quantity = rawQuantity == null ? 0 : rawQuantity;
            if (quantity < AppConstants.MIN_QUANTITY || quantity > AppConstants.MAX_QUANTITY) {
                throw new IllegalArgumentException(AppConstants.QUANTITY_RANGE_MESSAGE);
            }
            MenuItem item = itemId == null ? null : menuItemRepository.findById(itemId);
            if (item == null) {
                throw new IllegalArgumentException("An item in your cart is no longer on the menu.");
            }
            if (!item.isAvailable()) {
                throw new IllegalArgumentException(item.getName() + " is currently unavailable.");
            }
            OrderItem orderItem = new OrderItem(item, quantity);
            order.addItem(orderItem);
            total = total.add(orderItem.getLineTotal());
        }
        order.setTotalAmount(total);
        order.setPickupNumber(pickupNumberGenerator.nextPickupNumber());
        return orderRepository.save(order);
    }

    public Order findByPickupNumber(String pickupNumber) {
        String normalized = normalizePickupNumber(pickupNumber);
        if (normalized == null) {
            return null;
        }
        return orderRepository.findByPickupNumber(normalized);
    }

    /**
     * Active kitchen queue (RECEIVED, PREPARING, READY), oldest first.
     * Items are fetched eagerly so the web layer can show what to cook after
     * the service transaction ends.
     */
    public List<Order> findKitchenQueue() {
        return orderRepository.findByStatusesOldestFirst(ACTIVE_STATUSES);
    }

    /**
     * The only method that changes the status of an existing order.
     *
     * <p>It checks the version the caller saw before touching anything, checks
     * the transition rule on {@link OrderStatus#canTransitionTo(OrderStatus)},
     * then sets the new status and flushes. Flushing runs the versioned UPDATE
     * inside this method, so an optimistic-lock failure from a simultaneous
     * commit is caught and reported as the same {@link ConflictException}.
     * When the new status is READY, a CDI event is fired; its observer runs
     * only after the transaction commits, and never if the transaction rolls
     * back.</p>
     */
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public Order changeStatus(Long orderId, OrderStatus target, Long expectedVersion) {
        if (orderId == null || target == null || expectedVersion == null) {
            throw new IllegalArgumentException("Order id, target status and expected version are required.");
        }
        Order order = orderRepository.findById(orderId);
        if (order == null) {
            throw new NotFoundException("Order " + orderId + " was not found.");
        }
        if (!expectedVersion.equals(order.getVersion())) {
            throw new ConflictException("Order " + order.getPickupNumber()
                    + " was already updated by someone else. Reload it and try again.");
        }
        OrderStatus current = order.getStatus();
        if (!current.canTransitionTo(target)) {
            throw new ConflictException("Order " + order.getPickupNumber()
                    + " cannot change status from " + current + " to " + target + ".");
        }

        order.setStatus(target);
        try {
            orderRepository.flush();
        } catch (OptimisticLockException e) {
            throw new ConflictException("Order " + order.getPickupNumber()
                    + " was already updated by someone else. Reload it and try again.", e);
        }

        if (target == OrderStatus.READY) {
            readyEvents.fire(new OrderReadyEvent(order.getId(), order.getPickupNumber()));
        }
        return order;
    }

    private static String normalizeCustomerName(String customerName) {
        if (customerName == null) {
            return null;
        }
        String trimmed = customerName.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > MAX_CUSTOMER_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Name must be at most " + MAX_CUSTOMER_NAME_LENGTH + " characters.");
        }
        return trimmed;
    }

    static String normalizePickupNumber(String pickupNumber) {
        if (pickupNumber == null) {
            return null;
        }
        String trimmed = pickupNumber.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.toUpperCase(Locale.ROOT);
    }
}
