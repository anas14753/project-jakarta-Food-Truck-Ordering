# Design Note: Food Truck Ordering System

> **Note for student:** Review this one-page design note and rewrite it in your own words before moving on.

## 1. Problem
A busy food truck takes orders at the window, creating a sidewalk queue and confusion about what to cook next. Customers need to browse the menu, order ahead with a pickup number, and check when their food is ready without crowding the counter. Kitchen staff need a live queue showing active orders in arrival order and a safe way to update order statuses.

## 2. Users
- **Customers:** Walk-up or ahead-of-time diners using the web UI (or public REST endpoints) with no account required.
- **Kitchen Staff:** Cooks/expediters working the truck screen who prepare orders and advance order statuses.
- **Admin:** Truck owner/manager who maintains menu categories, items, prices, and availability.

## 3. Roles
- **Anonymous Customer:** Browse public menu, manage a session-scoped shopping cart, place an order, and track order status by pickup number.
- **`KITCHEN`:** Authenticated staff role. Views the active kitchen queue (`RECEIVED`, `PREPARING`, `READY`) oldest-first and performs legal status transitions.
- **`ADMIN`:** Authenticated manager role. Creates/edits categories and menu items, toggles item availability (never deletes items referenced by past orders), and can view/manage kitchen operations if needed.

## 4. User Stories
1. **Browse menu:** As a customer, I want to view menu items grouped by category with prices and availability so I only select items currently on sale.
2. **Manage session cart:** As a customer, I want to add, update (quantity 1–20), and remove items in my session cart so I can see an accurate server-computed total before checkout.
3. **Place order:** As a customer, I want to submit my cart and receive a unique pickup number so I can wait away from the sidewalk queue.
4. **Track order:** As a customer, I want to check my order status by pickup number so I know when it moves from `RECEIVED` to `PREPARING` to `READY`.
5. **Work kitchen queue:** As a kitchen staff member, I want to view active orders oldest-first and click only valid next-status buttons so I never skip a step or move an order backwards.
6. **Prevent concurrent double-updates:** As a kitchen staff member, I want a conflicting status update from another screen to fail cleanly (HTTP 409 / conflict message) so two screens never advance the same order twice or send duplicate notifications.
7. **Manage menu safely:** As an admin, I want to add/edit categories and menu items and toggle availability so menu updates appear immediately without altering prices on past orders.

## 5. ER Diagram

```mermaid
erDiagram
    users {
        BIGINT id PK
        VARCHAR username UK
        VARCHAR password_hash
        VARCHAR role
        TIMESTAMP created_at
    }
    category {
        BIGINT id PK
        VARCHAR name UK
        INT display_order
    }
    menu_item {
        BIGINT id PK
        BIGINT category_id FK
        VARCHAR name
        VARCHAR description
        DECIMAL price
        BOOLEAN available
    }
    orders {
        BIGINT id PK
        VARCHAR pickup_number UK
        VARCHAR customer_name
        VARCHAR status
        DECIMAL total_amount
        BIGINT version
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }
    order_item {
        BIGINT id PK
        BIGINT order_id FK
        BIGINT menu_item_id FK
        VARCHAR item_name
        DECIMAL unit_price
        INT quantity
        DECIMAL line_total
    }

    category ||--o{ menu_item : "contains"
    orders ||--|{ order_item : "has lines"
    menu_item ||--o{ order_item : "referenced by"
```

## 6. The Hard Part: Order State Machine & Optimistic Concurrency
An order follows a strict directed lifecycle:
- `RECEIVED` -> `PREPARING` -> `READY` -> `COLLECTED`
- `RECEIVED` -> `CANCELLED`
- All other transitions (backwards, skipping steps, or cancelling after `RECEIVED`) are illegal.

This rule lives in **one place**: `canTransitionTo(OrderStatus target)` on the `OrderStatus` enum, enforced exclusively inside `OrderService.changeStatus(Long orderId, OrderStatus target, long expectedVersion)`.
- Illegal transitions or version mismatches throw a `ConflictException` (mapped to HTTP `409` in JAX-RS and a clear conflict message in the JSP dashboard) and roll back the transaction.
- `Order` carries a JPA `@Version` field. If two kitchen screens both try to move the same order from `PREPARING` to `READY` at the same time, the first commits and fires a CDI event observed with `TransactionPhase.AFTER_SUCCESS` (logging one notification); the second fails with `OptimisticLockException`, which is converted into `ConflictException` (HTTP `409`), rolls back, and emits **no** second notification.

## 7. Two Risks
1. **Race condition & duplicate notifications on kitchen tablets:** Two kitchen staff clicking "Mark Ready" simultaneously could both pass a naive Java status check and send two "Order Ready" notifications. *Mitigation:* enforce `@Version` optimistic locking on `Order`, validate `expectedVersion` in `OrderService.changeStatus`, translate `OptimisticLockException` to `ConflictException` (HTTP 409), and fire notifications only via `@Observes(during = TransactionPhase.AFTER_SUCCESS)`.
2. **Stale prices, unavailable items, or broken order history:** If cart totals relied on browser-submitted prices or if an admin deleted an item used in past orders, totals could be tampered with or historical receipts corrupted. *Mitigation:* `OrderService.placeOrder` re-reads prices and availability from the database inside one transaction, snapshots `item_name` and `unit_price` into `order_item`, and blocks deletion of any `menu_item` referenced by existing orders (using the `available` flag instead).
