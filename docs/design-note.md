# Design Note: Food Truck Ordering System

## 1. Problem
At a food truck, the queue blocks the sidewalk. Customers want to order ahead and know when their food is ready. The kitchen wants one screen that shows what to cook next. So I built a small ordering system with a clear status flow.

## 2. Users
There are three kinds of users: customers, kitchen staff and the admin (the owner who manages the menu). Customers do not need an account.

## 3. Roles
A customer can browse the menu, fill a cart, place an order and check the status with a pickup number, without logging in. The kitchen role can see the active orders, oldest first, and move an order to the next status or cancel it only when it is still RECEIVED. The admin can manage categories and menu items, change prices and switch availability, but items used in past orders are disabled, never deleted.

## 4. User Stories
1. As a customer, I want to see the menu by category so that I can choose what to eat.
2. As a customer, I want to change quantities in my cart so that my order is correct.
3. As a customer, I want a pickup number so that I can follow my order.
4. As a kitchen worker, I want the oldest orders first so that I cook in the right order.
5. As a kitchen worker, I want illegal status changes refused so that the queue stays reliable.
6. As an admin, I want to mark an item unavailable so that nobody can order it.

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
An order moves RECEIVED, PREPARING, READY, COLLECTED. It can be cancelled only from RECEIVED. It cannot go backwards, skip a step or be cancelled after it is collected. The rule lives in one place in the service layer (OrderStatus.canTransitionTo and OrderService.changeStatus), not in the JSP or the servlets. An illegal change is refused with a clear message and HTTP 409. I use optimistic locking (@Version) so that two kitchen screens cannot both move the same order from PREPARING to READY and send two notifications.

## 7. Two Risks
1. Two kitchen screens change the same order at the same time. I handle it with @Version, a version check in the service, and the notification sent only after the commit.
2. The cart in the session can be out of date (the price changed or an item became unavailable). I handle it by reading every item and price from the database when the order is placed.
