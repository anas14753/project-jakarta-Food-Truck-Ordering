# Viva Preparation — Food Truck Ordering (Jakarta EE)

> Study guide only. It is untracked and is **not** part of the submitted repository.
> Every answer below is based on the real code at `main` (`92e048c`, tag `final-submission`), `README.md`, `docs/`, and the course PDF text (`Section 8`, `Section 9`, `Appendix C`). Line numbers are from the current files.

---

## 1. Design and ER diagram (Q1–Q4)

### Q1. What problem does the application solve, who uses it, and what roles exist?
A food truck wants customers to order ahead and the kitchen to see what to cook next. Customers do not create accounts: they browse `/menu`, build a session cart, place an order, and get a sequential pickup number such as `P-0001`. `KITCHEN` staff log in at `/kitchen` to see active orders oldest first and move each order through the legal statuses. `ADMIN` staff log in at `/admin` to manage categories, items, prices and availability. See `docs/design-note.md` (6 user stories) and `README.md`.

### Q2. What are the five entities, their relationships and cardinalities?
The five entities are `User`, `Category`, `MenuItem`, `Order` and `OrderItem` (all in `com.foodtruck.entity`):

- `Category` **1 — many** `MenuItem`: `MenuItem.category` is `@ManyToOne(fetch = LAZY, optional = false)` with `@JoinColumn(name = "category_id")`; `Category.items` is `@OneToMany(mappedBy = "category")` with `@OrderBy("name ASC")`.
- `Order` **1 — many** `OrderItem`: `Order.items` is `@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)` with `@OrderBy("id ASC")`; `OrderItem.order` is the `@ManyToOne` inverse (`order_id`).
- `MenuItem` **1 — many** `OrderItem`: `OrderItem.menuItem` is `@ManyToOne(fetch = LAZY, optional = false)` (`menu_item_id`). This is a snapshot reference: the `OrderItem(MenuItem, int)` constructor copies `menuItem.getName()` and `menuItem.getPrice()` into `itemName` and `unitPrice` and computes `lineTotal = unitPrice * quantity`. Therefore editing or disabling a menu item does not change old orders. `docs/erd.md` has the matching Mermaid diagram.

There are three relationships: `category → menu_item`, `orders → order_item`, and `menu_item → order_item`.

### Q3. What is the hard part and what were your two main risks?
The hard part is the **order state machine plus concurrency**. `OrderStatus.canTransitionTo(OrderStatus)` is the single rule: `RECEIVED → PREPARING` or `CANCELLED`, `PREPARING → READY`, `READY → COLLECTED`, and nothing else (no backwards, no skipping, no cancelling after `RECEIVED`). `OrderService.changeStatus(Long, OrderStatus, Long)` is the only method that changes an existing order's status; it checks the caller's expected version and the transition rule, uses JPA `@Version` optimistic locking, throws `ConflictException` (HTTP 409) for stale/illegal changes, and fires a `READY` CDI event observed `AFTER_SUCCESS`.

The two risks from `docs/design-note.md`: (1) two kitchen screens changing the same order at once and sending two notifications — handled by `@Version`, the version check, `flush()` inside `changeStatus`, and `AFTER_SUCCESS`; (2) the session cart becoming stale when a price changes or an item becomes unavailable — handled by storing only item ids/quantities in `Cart` and re-reading `MenuItem` rows from the database in `CartService.getCart` and `OrderService.placeOrder`.

### Q4. Why `BigDecimal`, enums as `STRING`, and bean validation annotations?
Money uses `BigDecimal` everywhere (`MenuItem.price`, `Order.totalAmount`, `OrderItem.unitPrice`, `OrderItem.lineTotal`, `CartLine` totals) so there is no floating-point rounding error. Enums `OrderStatus` and `Role` use `@Enumerated(EnumType.STRING)` (`Order.java:45`, `User.java:37`), so the database stores readable names (`RECEIVED`, `KITCHEN`) rather than ordinal numbers that could shift if enum order changes. Entities carry Jakarta Bean Validation constraints (`@NotBlank`, `@Size`, `@NotNull`, `@DecimalMin("0.01")`, `@Min`/`@Max` using `AppConstants.MIN_QUANTITY`/`MAX_QUANTITY`), and the service layer also validates input explicitly (`OrderService.placeOrder`, `CartService`, `MenuAdminService`).

---

## 2. Layers, CDI and EJB (Q5–Q8)

### Q5. What are the layers and which direction do dependencies point?
Packages under `com.foodtruck`:

- **web** (`com.foodtruck.web`) — servlets, `AuthFilter`, view helpers such as `KitchenOrderView`/`PublicOrderView`, JSPs under `WEB-INF/views`.
- **api** (`com.foodtruck.api`) — JAX-RS resources, DTOs and exception mappers.
- **service** (`com.foodtruck.service`) — business rules (`OrderService`, `CartService`, `MenuService`, `MenuAdminService`, `AuthService`, `PasswordHasher`, `LoginAttemptService`, `PickupNumberGenerator`, `Cart`).
- **repository** (`com.foodtruck.repository`) — JPA data access; this is the only production layer containing `EntityManager` (`@PersistenceContext(unitName = "foodtruckPU")`).
- **entity** (`com.foodtruck.entity`) — JPA entities and enums.

Dependencies point inward: `web/api → service → repository → entity`. Servlets and JAX-RS resources call services, never repositories; services call repositories; entities do not depend on services (shared limits live in root `com.foodtruck.AppConstants`). `beans.xml` uses `bean-discovery-mode="annotated"`.

### Q6. Which beans use `@Stateless`, `@Singleton` and `@SessionScoped`, and why?
- `@Stateless` (EJB, pooled, no conversational state): `OrderService`, `CartService`, `MenuService`, `MenuAdminService`, `AuthService`.
- `@Singleton` (EJB, one shared instance): `PickupNumberGenerator` (`jakarta.ejb.Singleton`). It must hold one counter for the whole application, and `nextPickupNumber()` is `synchronized`.
- `@SessionScoped` (CDI, one per browser session): `Cart` (`jakarta.enterprise.context.SessionScoped` and `Serializable`). Each browser needs its own quantities.
- `@ApplicationScoped` (CDI, one per application): `PasswordHasher`, `LoginAttemptService`, `OrderReadyNotifier`, and the four repositories (`CategoryRepository`, `MenuItemRepository`, `OrderRepository`, `UserRepository`). `OrderReadyNotifier` is the CDI observer for `OrderReadyEvent`.

This satisfies the course requirement of at least one `@Stateless` service, one `@SessionScoped` (or `@Stateful`) bean, and one `@Singleton`.

### Q7. Why is `Cart` session-scoped and why must it be `Serializable`?
`@SessionScoped` is a passivating CDI scope: the container may serialize the bean when a session is idle or moved between nodes, so `Cart implements Serializable` (and `serialVersionUID = 1L`). The container creates one `Cart` per HTTP session; `CartServlet` and `OrderServlet` receive it with `@Inject private Cart cart` rather than using a manually stored `HttpSession` attribute. `CartBeanTest.cartIsASerializableSessionScopedCdiBean` checks both the annotation and `Serializable`. `Cart` holds only `LinkedHashMap<Long, Integer> quantities`; flash messages (`cartFlash`, `kitchenFlash`) and the CSRF token stay in `HttpSession`, because they are servlet concerns.

### Q8. Which transaction annotations are used, and is there a difference from the PDF wording?
Write operations on EJB services are explicitly marked `@TransactionAttribute(TransactionAttributeType.REQUIRED)`: `OrderService.placeOrder`, `OrderService.changeStatus`, and the write methods in `MenuAdminService` (`saveCategory`, `saveMenuItem`, `setAvailability`, `deleteMenuItem`). `CartService` has no explicit annotation, but as a `@Stateless` EJB its business methods get container-managed `REQUIRED` by default. Servlets and repositories have no transaction annotations; the EJB container opens/commits the JTA transaction around the service call and rolls back when an exception such as `ConflictException` or `ValidationException` leaves the method (`@ApplicationException(rollback = true)`).

**Be honest:** the PDF evidence line mentions `@Transactional`, while this project uses the EJB equivalent `@TransactionAttribute`. The boundary is still declared at the service layer, not in the web layer or repositories. Also, the project uses a central servlet filter with explicit session checks rather than Jakarta Security / `@RolesAllowed`; the PDF allows "a security filter" and explicit checks as evidence.

---

## 3. JPA and transactions (Q9–Q13)

### Q9. How is the persistence unit configured and why is `EntityManager` only in repositories?
`src/main/resources/META-INF/persistence.xml` defines one JTA persistence unit `foodtruckPU`:

```xml
<persistence-unit name="foodtruckPU" transaction-type="JTA">
    <jta-data-source>${db.jndi}</jta-data-source>
```

Maven resource filtering substitutes the profile values: `dev` uses `java:jboss/datasources/ExampleDS`, `hibernate.hbm2ddl.auto=create-drop`, `hibernate.show_sql=true`; `prod` uses `java:jboss/datasources/FoodTruckPostgresDS`, `hibernate.hbm2ddl.auto=validate`, `hibernate.show_sql=false`. Each repository gets a container-managed `EntityManager` with `@PersistenceContext(unitName = "foodtruckPU")`; `EntityManager` never appears in servlets, resources or services. The repository integration test uses a separate `RESOURCE_LOCAL` test persistence unit `foodtruckTestPU` against H2 (`src/test/resources/META-INF/persistence.xml`).

### Q10. Walk through `OrderService.placeOrder(Cart, String)`. What is guaranteed by one transaction?
`placeOrder` is `@TransactionAttribute(REQUIRED)` (`OrderService.java:73–106`):

1. Rejects a null or empty cart: `IllegalArgumentException("Your cart is empty.")`.
2. Normalizes the optional customer name (`normalizeCustomerName`): trims it, blank becomes `null`, rejects names over `MAX_CUSTOMER_NAME_LENGTH = 100`.
3. Creates an `Order` in status `RECEIVED`.
4. For every `(itemId, quantity)` in `cart.getQuantities()`: checks quantity is within `AppConstants.MIN_QUANTITY` (1) to `MAX_QUANTITY` (20), loads the `MenuItem` from `menuItemRepository.findById(itemId)`, rejects a missing item ("no longer on the menu") or an unavailable item, constructs `new OrderItem(item, quantity)` (which snapshots name, unit price and line total), adds it to the order, and adds the line total to a `BigDecimal total`.
5. Sets the server-computed `totalAmount`, asks `pickupNumberGenerator.nextPickupNumber()` for the pickup number, and calls `orderRepository.save(order)`.

Because all of this runs inside one container-managed JTA transaction, the order and all its `OrderItem`s commit together or none do. The **servlet** (`OrderServlet.doPost`) calls `cart.clear()` only after `placeOrder` returns successfully; if it throws `IllegalArgumentException`, the cart is untouched and a flash message is shown. The client cannot send a price or total; prices always come from the database.

### Q11. How are transaction rollbacks and service exceptions handled?
`ConflictException` (`@ApplicationException(rollback = true)`) is thrown for stale versions, illegal transitions, and optimistic-lock failures; when it leaves the EJB method the current transaction is rolled back. `ValidationException` (`@ApplicationException(rollback = true)`) is thrown by `MenuAdminService` with a field-to-message map and also rolls back. `NotFoundException` extends `IllegalArgumentException` and is used by `OrderService.changeStatus` and `OrderResource.getOrder`; the REST mappers turn it into 404. `IllegalArgumentException` is used for bad client input and maps to 400. No partial change is intentionally kept: `changeStatus` checks version and transition before calling `order.setStatus`, and admin saves validate everything before saving. Note that `ConflictException` is checked by `OrderServiceTest.conflictExceptionIsMarkedToRollBackTheTransaction`.

### Q12. Show the JPA/JPQL style: relationships, fetching and named parameters.
Examples from the repositories:

- `CategoryRepository.findAllWithItemsOrdered()`: `SELECT DISTINCT c FROM Category c LEFT JOIN FETCH c.items ORDER BY c.displayOrder ASC, c.name ASC`. The `LEFT JOIN FETCH` loads items inside the service transaction so the JSP can render them after the transaction; `DISTINCT` avoids duplicate categories.
- `OrderRepository.findById(Long)` and `findByPickupNumber(String)` use `SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE ... = :id/:pickupNumber` with `.setParameter(...)`.
- `OrderRepository.findByStatusesOldestFirst(Collection<OrderStatus>)`: `WHERE o.status IN :statuses ORDER BY o.createdAt ASC, o.id ASC`, with `.setParameter("statuses", statuses)`.
- `MenuItemRepository.findByCategoryId`, `findAvailable`, `countOrderReferences`, `CategoryRepository.findByName`, `UserRepository.findByUsername` all use JPQL named parameters.

No request value is concatenated into a query. `Order.items` is `@OrderBy("id ASC")`, so line order is stable. `OrderService.ACTIVE_STATUSES` is `List.of(RECEIVED, PREPARING, READY)`; completed (`COLLECTED`) and `CANCELLED` orders are not in the kitchen queue.

### Q13. How does `@Version` optimistic locking work in this code?
`Order.version` is annotated `@Version` (`Order.java:54–56`), so Hibernate increments the version on each update and includes the old version in the `UPDATE ... WHERE version = ?`. New orders start at version `0`; the integration test `PersistenceIntegrationTest.orderVersionStartsAtZeroAndIncrementsOnUpdate` (and `orderServiceChangeStatusPersistsThroughTransitionsAndFiresReadyEventOnce`) verifies `0 → 1 → 2 → 3` across `RECEIVED → PREPARING → READY → COLLECTED`.

`OrderService.changeStatus` calls `orderRepository.flush()` after `order.setStatus(target)`. Flushing forces the versioned `UPDATE` to run inside the method, so if another transaction committed first, JPA throws `OptimisticLockException` there. The `catch` converts it to `ConflictException` with the same "already updated by someone else. Reload it and try again." message and the original exception as cause (`OrderService.java:157–162`). `ConflictException` is annotated `@ApplicationException(rollback = true)`, so the failed change rolls back. This is why a stale second kitchen screen gets HTTP 409 and no duplicate `READY` notification.

---

## 4. Session cart (Q14–Q16)

### Q14. What exactly is stored in the session cart, and why not prices or names?
`Cart` stores only a `LinkedHashMap<Long, Integer> quantities` (item id → quantity); `getQuantities()` returns `Collections.unmodifiableMap`. Names and prices are never trusted from the session or browser: `CartService.getCart(Cart)` calls `menuItemRepository.findById` for each id and builds `CartLine`/`CartView` with fresh names, unit prices, line totals and total. If a menu item was removed, `getCart` skips it; if an item is no longer available, `OrderService.placeOrder` rejects the order. The same design keeps the session small and avoids stale prices.

### Q15. What are the cart rules in `CartService` and where do the limits come from?
`CartService` is `@Stateless` and uses `AppConstants`:

- `MIN_QUANTITY = 1`, `MAX_QUANTITY = 20`, `QUANTITY_RANGE_MESSAGE = "Quantity must be between 1 and 20."`.
- `addItem(Cart, Long, int)`: calls `validateQuantity(quantity)`; rejects null item id; loads `MenuItem`; rejects missing or unavailable items; rejects if existing quantity + added quantity > 20 ("You can order at most 20 of each item."); otherwise `cart.setQuantity(itemId, newQuantity)`.
- `updateQuantity(Cart, Long, int)`: validates 1–20 and requires the item to already be in the cart.
- `removeItem(Cart, Long)`: removes if the id is non-null.
- `getCart(Cart)`: reads every `MenuItem` from the database, computes `unitPrice.multiply(BigDecimal.valueOf(quantity))`, sums into a `BigDecimal` total, and returns `CartView`.

`CartServiceTest` covers DB prices/totals, price freshness, limits 1 and 20 accepted / 0 and 21 rejected, combined quantity over 20, unavailable item rejection, update membership and remove/recalculate. `OrderItem` also carries `@Min(1)`/`@Max(20)` using the same constants, and `OrderService.placeOrder` re-checks the range at checkout.

### Q16. How do Post/Redirect/Get, flash messages and browser isolation work?
`CartServlet.doPost` handles `action=add|update|remove`, calls `CartService`, stores a one-time `cartFlash` message in the `HttpSession`, and always redirects to `GET /cart` (`CartServlet.java:62–87`). `doGet` creates/reads the session CSRF token, sets `cartView` from `cartService.getCart(cart)`, forwards to `/WEB-INF/views/cart.jsp`, and removes the flash message after reading it. This is Post/Redirect/Get, so refreshing after a POST does not repeat the change. `OrderServlet` does the same pattern after checkout, redirecting to the confirmation page with the pickup number, or back to `/cart` with an error flash on failure.

Two browsers have separate sessions, so the CDI container gives them separate `Cart` instances; `CartSessionIsolationTest.twoBrowsersKeepSeparateCarts` checks this, and the live check with two curl cookie jars showed browser A's 2 burgers total `$17.00` while browser B's 3 burgers total `$25.50`. The cart is not shared and is not keyed by user account because customers do not log in.

---

## 5. Order placement and pickup numbers (Q17–Q20)

### Q17. What happens when a customer places an order from the web page?
`POST /orders` goes through `AuthFilter` (CSRF check because `OrderServlet` receives the session `csrfToken`), then `OrderServlet.doPost`:

1. Gets the injected `@SessionScoped Cart`.
2. Calls `orderService.placeOrder(cart, request.getParameter("customerName"))`.
3. On success clears the cart (`cart.clear()`), URL-encodes the pickup number and redirects to `/orders/confirmation?number=...` (PRG).
4. On `IllegalArgumentException` stores the message as `cartFlash` and redirects back to `/cart`; the cart is not cleared.

`GET /orders` redirects to the public status page (`OrderStatusServlet`, `/orders/status`). The confirmation and status pages use `PublicOrderView`, which exposes only pickup number, status and item snapshots.

### Q18. How does `PickupNumberGenerator` make pickup numbers safe under concurrency?
`PickupNumberGenerator` is a `@Singleton` EJB (`PickupNumberGenerator.java:16`). `nextPickupNumber()` is `public synchronized String nextPickupNumber()`:

- On the first call (`lastNumber < 0`), `findHighestExistingNumber()` asks `orderRepository.findAllPickupNumbers()`, parses the digits after the last `-`, and keeps the highest.
- Each call increments `lastNumber` and returns `String.format(Locale.ROOT, "P-%04d", lastNumber)`.
- Because the method is synchronized inside one JVM and the bean is a singleton, concurrent checkouts in this deployment receive distinct numbers; `PickupNumberGeneratorTest.concurrentCallsReceiveDistinctPickupNumbers` checks concurrent calls.
- `Order.pickupNumber` is `unique = true` in JPA and `UNIQUE` in `db/prod/schema.sql`, the final database guard.

**Honest limits:** this is single-node in-memory state. On restart it re-seeds from the database; a rolled-back transaction can leave a gap in the sequence; multiple WildFly nodes could each hold their own counter and the unique constraint would reject a duplicate insert, but the code has no retry for that case. The current design and tests are for one WildFly node.

### Q19. How does public lookup work, and what information is hidden?
`OrderService.findByPickupNumber(String)` calls `normalizePickupNumber(pickupNumber)`: null/blank becomes `null`; otherwise it trims and uppercases (`P-0001`). If normalized is null, it returns null without querying; otherwise it calls `orderRepository.findByPickupNumber(normalized)`. `OrderRepository.findByPickupNumber` uses the named parameter `:pickupNumber` and `LEFT JOIN FETCH o.items`.

On the web, `OrderStatusServlet.doGet` handles `?number=...`: a missing/blank number shows the lookup form with no query; an unknown number sets a clean error message (`No order found for pickup number "..."`) and still renders the page; a known order is wrapped in `PublicOrderView` (`pickupNumber`, `status`, `items` only). `OrderConfirmationServlet` redirects to the status page for a blank/unknown number. In the API, `OrderResource.getOrder` returns `PublicOrderDto` with only `pickupNumber`, `status`, `items` (`itemName`, `unitPrice`, `quantity`, `lineTotal`), or throws `NotFoundException` → 404 JSON. Customer name, internal id, version and total are deliberately not exposed on public lookup.

### Q20. Why is pickup-number privacy a limitation even though fields are hidden?
Pickup numbers are sequential (`P-0001`, `P-0002`, ...), so an unauthenticated caller can enumerate them via `/api/orders/{number}` or `/orders/status?number=...`. The application limits what is returned (no customer name, internal id, total or version), but someone can still learn how many orders exist, their statuses and their item snapshots. There is no per-order secret lookup token and no rate limiting on public lookups. This is documented in `README.md` and `docs/security.md` as a known limitation; the security tests check the field restriction (`IDOR-02`/`IDOR-03`) rather than claiming enumeration is impossible.

---

## 6. State machine, optimistic locking and notifications (Q21–Q25)

### Q21. What are the exact allowed transitions, and where is the rule enforced?
`OrderStatus` has five values: `RECEIVED`, `PREPARING`, `READY`, `COLLECTED`, `CANCELLED`. `OrderStatus.canTransitionTo(OrderStatus target)` (`OrderStatus.java:23–33`) returns false for a null target, then uses an exhaustive switch:

- `RECEIVED` → `PREPARING` or `CANCELLED`
- `PREPARING` → `READY`
- `READY` → `COLLECTED`
- `COLLECTED`, `CANCELLED` → nothing (false)

`OrderStatusTest.canTransitionToAllowsOnlyTheLifecycleEdges` is a parameterized test that loops over all 5 × 5 = 25 status pairs and checks the expected result; `nullTargetIsNeverAllowed` checks null for every status. The rule is not duplicated in a JSP or servlet: `OrderService.changeStatus` calls `current.canTransitionTo(target)`, `KitchenServlet` and `OrderResource.updateStatus` both call `changeStatus`, and `KitchenOrderView` builds kitchen buttons by iterating statuses and keeping only `order.getStatus().canTransitionTo(target)`. The JSP only renders those buttons, so hidden buttons are presentation, not security.

### Q22. Walk through `OrderService.changeStatus(Long, OrderStatus, Long)` in order and explain each failure.
`changeStatus` is `@TransactionAttribute(REQUIRED)` (`OrderService.java:137–168`):

1. If `orderId`, `target` or `expectedVersion` is null → `IllegalArgumentException` (400 in the API; flash error on the page).
2. `orderRepository.findById(orderId)`; if missing → `NotFoundException` (404 in the API).
3. If `!expectedVersion.equals(order.getVersion())` → `ConflictException("Order <pickup> was already updated by someone else. Reload it and try again.")`.
4. If `!current.canTransitionTo(target)` → `ConflictException("Order <pickup> cannot change status from <current> to <target>.")`.
5. Only now sets `order.setStatus(target)` and calls `orderRepository.flush()`.
6. If `flush()` throws `OptimisticLockException` (another transaction committed after step 2) → catches it and throws the same `ConflictException` with the original as cause.
7. If `target == READY`, fires `readyEvents.fire(new OrderReadyEvent(order.getId(), order.getPickupNumber()))`.
8. Returns the changed `Order`; `KitchenServlet` puts a success/conflict flash in the session and redirects; `OrderResource` maps it to `OrderDto`.

No status change, flush or event happens before the checks. `OrderServiceTest` covers stale version, illegal transition, optimistic-lock conversion, unknown order, null arguments, flush-before-fire and the rollback annotation; `PersistenceIntegrationTest` verifies real `@Version` increments and the race.

### Q23. Explain the race between two kitchen screens and why only one wins.
Both requests load the same order, for example `PREPARING` with version `1`. Each passes the initial `expectedVersion.equals(order.getVersion())` check because both read version 1 before either commits. Each asks for `READY` and calls `flush()`. The database update includes `WHERE id = ? AND version = 1`; the first transaction updates the row and commits version `2`. The second transaction's update matches zero rows, so Hibernate/JPA throws `OptimisticLockException` at `flush()`. `OrderService.changeStatus` converts that into `ConflictException` with HTTP 409 (JSON `{"error":"..."}` through `ApiConflictExceptionMapper`), and because `ConflictException` is `@ApplicationException(rollback = true)`, the failed transaction rolls back and its `READY` event is not fired. The `AFTER_SUCCESS` observer is a second guard: even if the event were fired inside a transaction, it is only delivered after commit, so a rollback produces no notification.

The integration test `PersistenceIntegrationTest.orderServiceTurnsRealOptimisticLockRaceIntoConflictException` reproduces this with two separate `EntityManager`s: the second holds a stale copy, the first moves `RECEIVED → PREPARING`, and the second's `changeStatus(..., CANCELLED, 0L)` becomes `ConflictException` and leaves the database at `PREPARING` version 1. This is stronger than a unit test with a mocked `flush()`.

### Q24. How does the `READY` notification use CDI events and `AFTER_SUCCESS`?
`OrderService` injects `Event<OrderReadyEvent> readyEvents`. `OrderReadyEvent` is a record `(Long orderId, String pickupNumber)`. In `changeStatus`, only when `target == OrderStatus.READY` and after the `flush()` succeeds, it calls `readyEvents.fire(new OrderReadyEvent(order.getId(), order.getPickupNumber()))`.

`OrderReadyNotifier` is `@ApplicationScoped` and has:

```java
public void onOrderReady(@Observes(during = TransactionPhase.AFTER_SUCCESS) OrderReadyEvent event) {
    LOG.info("Pickup notification: order " + event.pickupNumber() + " is READY for pickup.");
}
```

Because the observer is `AFTER_SUCCESS`, CDI calls it only after the status transaction commits; if the transaction rolls back, the observer is never called. `OrderReadyNotifierTest.logsExactlyOneNotificationForTheReadyOrder` captures the log record and verifies the observer annotation uses `AFTER_SUCCESS`. This is a simulated notification (one server-log line), not email or SMS; that matches the PDF's "simulate them and say so".

### Q25. How did you prove the concurrency behavior live?
`docs/concurrency-proof.ps1` is a PowerShell script against `http://localhost:8080/foodtruck` and the WildFly log (`C:\wildfly-41\standalone\log\console.log`):

1. Logs in as `chef` through `GET /login` and `POST /login` with the form CSRF token and cookie jar.
2. Creates an order with `POST /api/orders` and moves it `RECEIVED → PREPARING` (version 0 → 1), recording the version.
3. Sends two simultaneous `PATCH /api/orders/{id}/status` requests with the same body `{"status":"READY","version":1}` using `HttpClient.SendAsync` for both before awaiting either.
4. Counts only log lines appended after the requests began that contain `Pickup notification: order <pickupNumber> is READY for pickup.`
5. Fails unless exactly one response is 200, one is 409, and the notification count is 1.

`PROGRESS.md` records 10 runs against orders `P-0003` through `P-0012`: all 10 had exactly one HTTP 200, one HTTP 409, and one READY notification per order (10 total notifications), with 0 recent `ERROR`/`Exception` lines. The 200/409 order varied between runs, showing both requests really raced. Remember this proof is **one WildFly node and one JVM**.

---

## 7. Security (Q26–Q33)

### Q26. How are passwords stored and verified? Why BCrypt?
`PasswordHasher` (`@ApplicationScoped`) uses `org.mindrot:jbcrypt:0.4`. `hash(String)` checks the password is non-null and non-empty and at most `MAX_PASSWORD_BYTES = 72` UTF-8 bytes (BCrypt truncates after 72 bytes, so longer passwords are rejected rather than silently cut), then returns `BCrypt.hashpw(password, BCrypt.gensalt(COST))` with `COST = 12`, above the course minimum of 10. `matches(String password, String storedHash)` returns false for a null/empty password, a >72-byte password, a stored value that does not start with `$2a$` or is not 60 characters, and any `IllegalArgumentException` from `BCrypt.checkpw`; this rejects legacy/malformed hashes safely.

`AuthService.authenticate(String, String)` uses `UserRepository.findByUsername(username.trim())` (JPQL named parameter `:username`) and `PasswordHasher.matches`; blank input, unknown username and wrong password all return `null`, so `LoginServlet` shows the same `Invalid username or password.` message and does not reveal whether the username exists. Seed users in `src/main/resources/import.sql` and `db/prod/seed.sql` store `$2a$12$` BCrypt hashes (for `kitchen123` and `admin123`); no plaintext password is stored. `PasswordHasherTest` checks cost/format, correct/wrong password, different salts for the same password, null/empty/over-72-byte rejection and malformed-hash false.

### Q27. Walk through login, session fixation protection and login throttling.
`LoginServlet.doGet` redirects already-authenticated users to `/kitchen`; otherwise it creates the session CSRF token and forwards `login.jsp` (with a "logged out" message when `?loggedOut=1`). `LoginServlet.doPost`:

1. Checks `AuthSession.isValidCsrf(request)` first; missing/wrong token → 403 before authenticating.
2. Reads `username`/`password`.
3. Checks `loginAttemptService.isLocked(username)` before calling `AuthService`. If locked, returns HTTP 429 with `Retry-After: 60`, the generic message "Too many failed login attempts. Please try again later.", and reloads the form; the password is not checked.
4. Calls `authService.authenticate(username, password)`. If null, calls `loginAttemptService.recordFailure(username)`, sets the generic error and forwards the login view (HTTP 200).
5. On success calls `loginAttemptService.reset(username)`, then **invalidates the old session** (`oldSession.invalidate()`) and creates a **brand-new session** (`request.getSession(true)`), stores `currentUserId`, `currentUsername`, `currentRole` (`USER_ID`, `USERNAME`, `ROLE` constants in `AuthSession`) and a fresh CSRF token, then redirects to `/kitchen`.

So a session id fixed before login cannot be reused after login: the old id was invalidated and a new `JSESSIONID` is issued. The role is stored server-side in the session, never in a cookie. `LoginServletTest.successfulLoginInvalidatesOldSessionAndStartsNewSessionWithRoleAndCsrf` verifies the rotation, and `LoginAttemptService` (`@ApplicationScoped`, `ConcurrentHashMap`) tracks failures per trimmed/lowercased username, including unknown usernames: `recordFailure` increments and at `MAX_FAILED_LOGIN_ATTEMPTS = 5` sets `lockedUntil = now + 60s`; `isLocked` returns true while before `lockedUntil` and removes expired attempts; `reset` clears on success. `LoginAttemptServiceTest` covers 5 failures → lock, 1-minute expiry, reset, and per-username case-insensitive isolation.

### Q28. Where is authorization enforced, and what is the full role matrix on web and API paths?
One central `@WebFilter("/*")` class, `AuthFilter`, enforces authorization on every request; servlets and resources do not rely on hidden buttons for access. Its logic (`AuthFilter.java:38–105`):

- Takes `path = request.getRequestURI().substring(contextPath.length())` and the HTTP method.
- **API paths** (`/api/...`):
  - `/api/kitchen` or `/api/kitchen/...` → `allowApi(request, response, Role.KITCHEN)` only.
  - `/api/admin` or `/api/admin/...` → `Role.ADMIN` only.
  - `PATCH` whose path starts `/api/orders/` and ends `/status` → `Role.KITCHEN` only.
  - All other API paths fall through (public `GET /api/menu`, `POST /api/orders`, `GET /api/orders/{number}`).
- `allowApi` returns JSON via `JsonErrorWriter`: no session/role attribute → `401 {"error":"Authentication required."}`; logged in but wrong role → `403 {"error":"Insufficient role."}`. The filter returns immediately after writing the error.
- **Pages**:
  - `/kitchen` or `/kitchen/...` requires an authenticated session and `KITCHEN` **or** `ADMIN` (this is a known design point: `ADMIN` can open the HTML kitchen page).
  - `/admin` or `/admin/...` requires `ADMIN`.
  - `/logout` requires authentication.
  - Anonymous access to those requires-auth paths is redirected (302) to `/login`; an authenticated user with the wrong role gets `403`.
- `/cart` and `/orders` are public for `GET`, but are included in the filter so state-changing methods require the CSRF token (see Q29). Other paths such as `/menu`, `/login`, `/orders/status` and `/orders/confirmation` pass through; `/login` has its own CSRF check in `LoginServlet`.

`AuthSession.isAuthenticated` checks that the session `currentRole` attribute is non-null; `AuthSession.hasAnyRole` compares `Role.name()` against that value, never a request parameter. `AuthFilterTest` has 24 tests covering anonymous redirects, KITCHEN blocked from `/admin`, ADMIN allowed `/admin`, 401/403 JSON on the API, ADMIN blocked from the kitchen API, CSRF on kitchen/admin/cart/checkout, and public paths allowed. `docs/security-results.txt` records the same checks live: **35 passed, 0 failed**.

### Q29. How is CSRF protection implemented, and why is logout POST-only?
`AuthSession.csrfToken(request, true)` stores a random `UUID.randomUUID().toString()` in the session under `csrfToken` and returns it to the JSP; `MenuServlet` and `CartServlet` create the token for public forms, `LoginServlet` creates one, and `LoginServlet` creates a fresh one after session rotation. Every state-changing HTML form includes a hidden `<input type="hidden" name="csrfToken" value="${csrfToken}"/>`: add-to-cart, cart update/remove/checkout, login, kitchen status buttons, admin forms and logout.

`AuthSession.isValidCsrf(request)` reads only the `csrfToken` request parameter, reads the session token without creating a session, and compares the UTF-8 bytes with `MessageDigest.isEqual` (constant-time). A null/blank token or no session token is false. `AuthFilter` runs this check for every `POST`, `PUT`, `PATCH`, `DELETE` on `/cart`, `/orders`, `/kitchen`, `/admin` and `/logout`; missing/invalid returns 403 `Invalid or missing CSRF token.` before the servlet runs, so no state changes. `LoginServlet.doPost` also checks the token itself because `/login` is not one of those filter pages. `AuthFilterTest` covers missing and wrong tokens on kitchen/admin/cart/checkout and valid tokens passing; the first live security run found cart/checkout missing (CSRF-01/02) and they were fixed.

`LogoutServlet.doGet` returns `405 Method Not Allowed` and does **not** touch the session. Only `POST /logout` (which `AuthFilter` requires to be authenticated and CSRF-valid) calls `session.invalidate()` and redirects to `/login?loggedOut=1`. This prevents an image/link/GET from logging a user out.

**Trade-off / limit:** the REST API uses the session cookie `JSESSIONID` as its credential and does **not** require a CSRF token or custom header on `PATCH /api/orders/{id}/status`. Because JSON `PATCH` is not a simple cross-site HTML form request and no CORS `Access-Control-Allow-Origin` headers are configured, a browser cross-origin page cannot read/send it normally; however a same-site script or a stolen cookie can call it, and the API has no separate CSRF header. This is documented in `docs/api.md` and `docs/security.md`.

### Q30. How do you prevent XSS, and what personal data is shown on public pages?
All JSPs are under `src/main/webapp/WEB-INF/views/` and use JSTL/EL only, with **no scriptlets**. Untrusted text is rendered through `<c:out value="${...}"/>` or `fn:escapeXml`, including item names/descriptions, pickup numbers, flash/error messages and the kitchen `customerName`. The public status and confirmation pages use `PublicOrderView`, which has only `pickupNumber`, `status` and `items`; they do not render `customerName`, internal `id`, `totalAmount` or `version`. `GET /api/orders/{number}` uses `PublicOrderDto` with the same narrow fields. The kitchen page and `OrderDto`/`OrderResource` responses include `customerName` because staff need it, but it is escaped in HTML and JSON-serialized with `Content-Type: application/json`.

The first security script run stored an XSS marker in `customerName` through `POST /api/orders` and checked the public pages and kitchen page; the public pages omitted the name and the kitchen page showed literal escaped text. The API returns DTOs via JSON-B, never raw request input in an HTML context. **Limit:** the application does not set `Content-Security-Policy` or `X-Content-Type-Options` headers; output escaping is the primary defense (documented as a defense-in-depth gap). Direct `/WEB-INF/views/...` requests return 404 (AUTH-05).

### Q31. How do you prevent SQL injection and validate input on web and API paths?
All production database access is through JPA repositories using JPQL with named parameters via `.setParameter(...)`; no request value is concatenated into a query. Dynamic-looking inputs are parsed before use or treated as literal values: `OrderResource.parseOrderId` uses `Long.valueOf` and catches `NumberFormatException` → 400 "Order id must be a whole number."; `OrderResource.parseStatus` uses `OrderStatus.valueOf` and catches invalid values → 400; `CartServlet` parses item id with `Long.valueOf` and quantity with `Integer.parseInt`; `MenuAdminService` parses price with `new BigDecimal`, checks min/max and `setScale(2, RoundingMode.UNNECESSARY)`.

`OrderService.findByPickupNumber` calls `normalizePickupNumber`, which trims and uppercases; blank becomes null. **Honest correction:** `docs/security-details.md` says pickup numbers are validated against a "strict pattern", but the actual `normalizePickupNumber` code does **not** apply a regex; it only trims/uppercases. The actual protection is that the value is passed as a bound JPQL parameter, so payloads such as `P-0001' OR '1'='1` are just an unknown literal string and return 404/clean "not found" with no SQL/H2/Hibernate error. The first security run's SQLi probes all passed, and `docs/security-results.txt` records the results.

### Q32. How do error pages and API errors avoid leaking stack traces or server details?
`web.xml` maps status codes `400`, `401`, `403`, `404`, `405`, `500` and `java.lang.Throwable` to `/error`, handled by `web/ErrorServlet`. `ErrorServlet.service` resolves the status (`resolveStatus`, default 404), maps it to a fixed generic message via `messageFor` (`Bad request.`, `Authentication required.`, `Access denied.`, `Not found.`, `Method not allowed.`, `Conflict.`, `Something went wrong.`, `Request failed.`), and logs exception details only on the server with `java.util.logging.Logger` (`LOG.log(Level.SEVERE, ...)`). If the original request URI was an API path (`isApiPath` checks `/api` or `/api/...`), it writes JSON `{"error":"<generic>"}` via `JsonErrorWriter`; otherwise it forwards to `WEB-INF/views/error.jsp` (`session="false"`) and sets the status. Direct `/error` without an error status returns generic 404 (`ErrorServletTest.directAccessWithoutErrorStatusReturnsGeneric404`).

For JAX-RS, `@Provider` mappers convert exceptions to JSON: `ApiIllegalArgumentExceptionMapper` and `ApiValidationExceptionMapper` → 400; `ApiNotFoundExceptionMapper` → 404; `ApiConflictExceptionMapper` → 409; `ApiBadRequestExceptionMapper` (`BadRequestException`) and `ApiProcessingExceptionMapper` (`ProcessingException`) → 400 "Request body is not valid JSON."; `ApiJaxrsNotFoundExceptionMapper` → 404 generic for unknown API paths; `ApiJaxrsNotAllowedExceptionMapper` → 405 for wrong methods. `ApiErrors.response` always sets `application/json`, `ErrorDto`, and falls back to `"Request failed."` for blank messages; `JsonErrorWriter` writes fixed messages only. Tests: `ErrorServletTest` (5), `ApiExceptionMapperTest` (7), plus live security checks `ERR-01`–`ERR-05` all passed. **Limit:** the error handling for unusual unhandled internal API exceptions relies on the container error-page mapping; there is no separate generic `ExceptionMapper<Throwable>`.

### Q33. What did the security tests cover, what failed at first, and what limits remain?
The script `docs/security-tests.ps1` (curl against `http://localhost:8080/foodtruck`) covers: authentication bypass on `/kitchen`, `/admin`, `/api/kitchen/*`, PATCH status and direct `/WEB-INF/` access; pickup-number IDOR/public field exposure (IDOR-01–04, not a full sequential enumeration scan); SQL injection probes; stored customer-name XSS probes on kitchen and public pages; CSRF on cart, checkout, kitchen, admin and logout; session fixation (login rotates `JSESSIONID`); error-page stack-trace probes; and login brute force/lockout. The first run passed **30** and failed **5**: `IDOR-03` (public lookup exposed too much), `CSRF-01`/`CSRF-02` (cart/checkout POST lacked token), `CSRF-05` (`GET /logout` logged out), `BRUTE-02` (no lockout). Fixes were: narrow `PublicOrderDto`/`PublicOrderView`; add CSRF checks/fields to cart and checkout; make logout POST-only with token; add `LoginAttemptService` + 429. The rerun passed **35, 0 failed** (`docs/security-results.txt`).

**Honest limits:** the tests were run locally from Windows PowerShell against localhost, not from Kali (the Kali/Burp/ZAP/sqlmap checklist is in `AGENTS.md` and was not the environment used for the recorded run); pickup numbers remain enumerable with no per-order lookup secret or rate limit; lockout is in-memory per username and can lock a real staff account for 60s; no HTTPS/Secure/SameSite, no CSP/nosniff, demo passwords are published and not disabled in production, and failed-login audit logging is absent.

---

## 8. REST API and status codes (Q34–Q36)

### Q34. What are the REST endpoints, how is JAX-RS configured, and why DTOs only?
`FoodTruckApplication` is annotated `@ApplicationPath("/api")` and extends `jakarta.ws.rs.core.Application`; WildFly/RESTEasy discovers the `@Path` resources and `@Provider` mappers. The five endpoints are:

| Method and path | Access | Resource and service used | Success |
|---|---|---|---|
| `GET /api/menu` | Public | `MenuResource.getMenu()` → `MenuService.getMenuByCategory()` → `CategoryDto`/`MenuItemDto` | 200 JSON |
| `POST /api/orders` | Public | `OrderResource.placeOrder()` → `CartService.addItem` then `OrderService.placeOrder` → `OrderDto` | 201 + `Location` |
| `GET /api/orders/{number}` | Public | `OrderResource.getOrder()` → `OrderService.findByPickupNumber` → `PublicOrderDto` | 200 JSON; 404 if unknown |
| `PATCH /api/orders/{id}/status` | `KITCHEN` only | `OrderResource.updateStatus()` → `OrderService.changeStatus` → `OrderDto` | 200; 409 conflict |
| `GET /api/kitchen/queue` | `KITCHEN` only | `KitchenResource.getQueue()` → `OrderService.findKitchenQueue` → `List<OrderDto>` | 200 JSON |

The API reuses the exact same service layer as the JSP pages; resources only translate HTTP/JSON to DTOs and delegate business rules. No JPA entity is serialized: `CategoryDto`, `MenuItemDto`, `OrderDto`, `OrderItemDto`, `PublicOrderDto`, request DTOs and `ErrorDto` are plain classes. All responses use `Content-Type: application/json`; error shape is `{"error":"..."}`. Authorization for `/api/kitchen/*` and PATCH is in `AuthFilter` (see Q28/Q29), not in the resource methods.

### Q35. Explain `POST /api/orders` and its 201 response.
`OrderResource.placeOrder(CreateOrderRequest request)` is `@POST @Consumes(MediaType.APPLICATION_JSON)`:

- Null body → `IllegalArgumentException("Request body is required.")` → 400.
- Creates `new Cart()`. If `request.getItems()` is non-null, loops over each `CreateOrderItemRequest`: null line → 400 "Each order item is required."; null quantity → 400 "Quantity is required."; calls `cartService.addItem(cart, line.getItemId(), line.getQuantity())` (so unknown/unavailable items and quantities outside 1–20 are rejected by the same rules as the web cart).
- Calls `orderService.placeOrder(cart, request.getCustomerName())`; an empty/null items list reaches the service's empty-cart rule and returns 400 "Your cart is empty.".
- Builds the `Location` URI with `locationFor(order.getPickupNumber())` (`UriInfo.getBaseUriBuilder().path("orders").path(pickupNumber)`), and returns `Response.created(location).entity(OrderDto.from(order)).build()` — HTTP **201 Created**, `Location: .../foodtruck/api/orders/P-0001`, body `OrderDto` with `id`, `pickupNumber`, `customerName`, `status`, `totalAmount`, `version`, `items`.

`OrderDto` is deliberately the fuller DTO here because the creator needs the internal `id` and `version` to call PATCH; the public GET lookup uses the narrower `PublicOrderDto`. Malformed JSON is caught before the resource by `ApiBadRequestExceptionMapper`/`ApiProcessingExceptionMapper` and becomes 400 `{"error":"Request body is not valid JSON."}`. `docs/api.md` and `docs/api.http` show runnable examples for every case.

### Q36. Explain `PATCH /api/orders/{id}/status`, the public GET, and how errors map to status codes.
`OrderResource.updateStatus(String rawOrderId, StatusUpdateRequest request)` is `@PATCH @Path("/{id}/status") @Consumes(JSON)`:

- `parseOrderId(rawOrderId)` rejects blank → 400 "Order id is required." and non-numeric → 400 "Order id must be a whole number.".
- Null body → 400 "Request body is required."; `parseStatus` rejects blank → "Status is required." and invalid enum → "Unknown status. Use RECEIVED, PREPARING, READY, COLLECTED or CANCELLED."; null version → 400 "Version is required.".
- Calls `orderService.changeStatus(orderId, target, request.getVersion())`; returns `OrderDto.from(changed)` with 200. Unknown id → `NotFoundException` → 404; stale version or illegal transition → `ConflictException` → 409 with the service's clear message.

`GET /api/orders/{number}` calls `orderService.findByPickupNumber`; null → `NotFoundException("Order <number> was not found.")` → 404; otherwise `PublicOrderDto.from(order)`. `GET /api/kitchen/queue` returns `OrderDto` values oldest first.

Status/error mapping summary: 200 success reads/status changes; 201 `POST /api/orders` with `Location`; 400 `IllegalArgumentException`, `ValidationException`, malformed JSON (`BadRequestException`/`ProcessingException`); 401 and 403 are written by `AuthFilter` via `JsonErrorWriter` (no/incorrect role before JAX-RS); 404 `NotFoundException` / unknown API path (`ApiJaxrsNotFoundExceptionMapper`); 405 wrong method (`ApiJaxrsNotAllowedExceptionMapper`); 409 `ConflictException` (`ApiConflictExceptionMapper`). `ApiErrors.response` always emits `ErrorDto` with JSON content type; `ApiExceptionMapperTest` covers 400/404/409/malformed/405/unknown path/blank-message fallback.

---

## 9. Profiles, PostgreSQL and deployment (Q37–Q38)

### Q37. How do the dev and prod profiles differ?
`pom.xml` declares two Maven profiles and filters `src/main/resources` so `persistence.xml` placeholders (`${db.jndi}`, `${hibernate.hbm2ddl.auto}`, `${hibernate.show_sql}`) are replaced at build time.

| | `dev` (default) | `prod` (`-Pprod`) |
|---|---|---|
| Datasource | `java:jboss/datasources/ExampleDS` (WildFly built-in H2) | `java:jboss/datasources/FoodTruckPostgresDS` (PostgreSQL JNDI) |
| `hibernate.hbm2ddl.auto` | `create-drop` | `validate` |
| `hibernate.show_sql` | `true` | `false` |
| Data/schema | H2 schema recreated on deployment; `import.sql` seeds 3 categories, 8 items, 2 users | `db/prod/schema.sql` owns schema; `db/prod/seed.sql` seeds initial rows; Hibernate only validates |
| Verify | `mvn clean package`, deploy WAR to WildFly | `mvn clean package -Pprod`, PostgreSQL + Docker + CLI datasource, deploy WAR |

`dev` H2 data resets on each deployment (a known limitation). `prod` never uses `update`; the PDF explicitly requires `validate` or migrations, and `pom.xml` sets `validate`. `db/prod/schema.sql` has the five tables, identity columns, FKs and indexes (`idx_menu_item_category`, `idx_orders_status_created`, `idx_order_item_order`, `idx_order_item_menu_item`); `import.sql`/`seed.sql` use explicit ids 1–8/1–2 and restart identities at 100 to avoid seed collisions.

### Q38. What was verified for production, and what gaps are honestly still open?
Production setup: `docker-compose.yml` runs pinned `postgres:16.4-alpine`, named volume `foodtruck_pgdata`, healthcheck, and publishes `127.0.0.1:5432:5432` only (host loopback, not LAN). Credentials come from `.env` (`POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`; `.env` is gitignored, `.env.example` has placeholders). `deploy/wildfly-postgres.cli` installs the PostgreSQL JDBC driver as module `org.postgresql` from `${env.POSTGRES_JDBC_JAR}` and creates `FoodTruckPostgresDS` from `${env.DB_URL}`, `${env.DB_USER}`, `${env.DB_PASSWORD}`; it must be run with `jboss-cli --resolve-parameter-values`. The recorded proof in `docs/production-results.txt`: clean WildFly 41, `WFLYSRV0010` deploy, log shows PostgreSQL JDBC URL/Dialect, `/menu` 200, `POST /api/orders` 201 (`P-0001`), status/kitchen pages 200, PostgreSQL rows queried, backup/restore into a scratch DB tested, 0 `ERROR`/`Exception` lines. Final clean-clone builds: dev `mvn clean package` and `mvn clean package -Pprod` both **205 tests, 0 failures/errors/skipped**.

`PRODUCTION_CHECKLIST.md` is deliberately honest:

- **DONE:** env credentials, PostgreSQL prod PU, `validate`, clean server deploy + main flow, `HttpOnly` + logout invalidation, BCrypt cost 12, generic error pages, backup/restore steps tested.
- **NOT DONE / open:** HTTPS/TLS, cookie `Secure`/`SameSite`; demo accounts not disabled/rotated for production; failed-login/security audit logging; least-privilege DB role (currently container superuser); scheduled encrypted backups/monitoring. Also the app is HTTP-only demo and single-node in-memory lockout/generator. Understand and state these gaps before the examiner asks.

---

## 10. Testing and AI policy (Q39–Q42)

### Q39. What does the test suite contain and how do you run it?
Run `mvn test` or `mvn clean package` from the repo root with JDK 17+ and Maven 3.9+ (verified with JDK 25 and Maven 3.9.16; Surefire sets `net.bytebuddy.experimental=true` for Mockito on newer JDKs). The final verified build was **205 tests, 0 failures, 0 errors, 0 skipped across 33 test classes**. Layers/tools:

- **Entity:** `entity.OrderStatusTest` — parameterized all 25 from/to pairs + null target.
- **Service unit tests (JUnit 5 + Mockito):** `OrderServiceTest`, `CartServiceTest`, `MenuAdminServiceTest`, `MenuServiceTest`, `AuthServiceTest`, `PasswordHasherTest`, `LoginAttemptServiceTest`, `PickupNumberGeneratorTest`, `OrderReadyNotifierTest`.
- **Repository integration:** `repository.PersistenceIntegrationTest` boots a real H2 `foodtruckTestPU` (`RESOURCE_LOCAL`, `create-drop`, `hibernate.query.jpaql_strict_compliance=true`) and covers seed data, eager loading, snapshots, version increments, real optimistic-lock race, kitchen queue order, BCrypt seed users, admin price validation/availability/delete rules.
- **Web tests (Mockito servlet mocks):** `AuthFilterTest` (24 tests), `CartServletTest`, `CartBeanTest`, `CartSessionIsolationTest`, `OrderServletTest`, `OrderStatusServletTest`, `OrderConfirmationServletTest`, `KitchenServletTest`, `KitchenOrderViewTest`, `LoginServletTest`, `LogoutServletTest`, `MenuServletTest`, `MenuImagesTest`, `HomeServletTest`, `ErrorServletTest`, admin servlet tests.
- **REST tests:** `MenuResourceTest`, `OrderResourceTest`, `KitchenResourceTest`, `ApiExceptionMapperTest` (RESTEasy core test dependency supplies `Response`).
- **Non-Maven scripts:** `docs/security-tests.ps1` (final **35 passed, 0 failed**, `docs/security-results.txt`) and `docs/concurrency-proof.ps1` (10/10 runs one 200, one 409, one READY log).

`README.md` has one sentence per test class.

### Q40. Which tests would fail if the hard part were removed or weakened?
The hard-part evidence is layered:

- `OrderStatusTest.canTransitionToAllowsOnlyTheLifecycleEdges` checks every legal and illegal status pair, and `nullTargetIsNeverAllowed`; removing or changing `canTransitionTo` fails it.
- `OrderServiceTest.changeStatusRejectsStaleExpectedVersion`, `changeStatusRejectsIllegalTransitionAndLeavesStatusUnchanged`, `changeStatusTurnsOptimisticLockFailureIntoConflictAndFiresNoEvent`, `changeStatusToReadyFlushesThenFiresOneReadyEvent` (uses Mockito `InOrder` to verify `flush()` before `fire`), and `conflictExceptionIsMarkedToRollBackTheTransaction` check the service behavior.
- `PersistenceIntegrationTest.orderServiceTurnsRealOptimisticLockRaceIntoConflictException` uses two real `EntityManager`s against H2 to prove a stale concurrent status change becomes `ConflictException` and the winner's status/version survives.
- `PersistenceIntegrationTest.orderServiceChangeStatusPersistsThroughTransitionsAndFiresReadyEventOnce` checks the real `0 → 1 → 2 → 3` version progression and event firing.
- `OrderReadyNotifierTest` checks exactly one notification log and that the observer uses `TransactionPhase.AFTER_SUCCESS`.
- `OrderResourceTest.updateStatusPropagatesConflict` checks the API surfaces conflict to the mapper; `ApiExceptionMapperTest.conflictBecomes409` checks 409 JSON; `KitchenOrderViewTest.onlyLegalActionsAreOfferedForEveryStatus` checks only legal buttons.
- `AuthFilterTest` checks the REST path enforcement (401/403 JSON for anonymous/ADMIN/wrong role) so removing `AuthFilter` role checks fails tests.

### Q41. What was the clean-build proof, and what are the test limitations?
Final clean-clone proof at the tag: both `mvn clean package` (dev) and `mvn clean package -Pprod` passed `Tests run: 205, Failures: 0, Errors: 0, Skipped: 0` and `BUILD SUCCESS`; the dev WAR is 712,401 bytes and the prod WAR is 712,408 bytes (final clean-clone check). Live runtime evidence for the dev and prod setups is recorded in `PROGRESS.md` and `docs/production-results.txt`; do not claim a live run you did not perform yourself.

**Limits to admit:** these are not Arquillian/real-WildFly integration tests; Mockito servlet/service tests isolate dependencies, and H2 is embedded `RESOURCE_LOCAL`, not the JTA container datasource. The security script was run from Windows locally, not from Kali; the recorded 35/0 covers its probes but not a full Burp/ZAP/sqlmap campaign. Concurrency/lockout tests and the proof are single-JVM; there are no load tests, no DB-down/failover tests, no HTTPS/cookie `Secure` test, and no multi-node cluster test. `MenuAdminService` and `OrderService` validate manually rather than through a Bean Validation `Validator`; entity annotations are a second line, not a substitute for service checks.

### Q42. What does the course AI policy require, and how should you answer questions about AI use?
From the PDF Section 9 (short version): **Green** — setup/environment issues, compiler errors after reading them, boilerplate HTML/CSS, sample data, reviewing code you already wrote. **Amber** — completing a method you already designed, refactoring your own code, a first draft of a test you then review, translating a comment; every amber use gets a row in `AI_USAGE.md` with date, task, prompt summary, what the AI gave, what you changed, what you learned. **Red** — the first attempt at a new concept, unassisted checkpoints, the viva, and any task described as "from memory". You may use AI to help build, but not to avoid understanding what you built; if you cannot explain a line, remove it or learn it; the examiner may ask you to reproduce a small piece without AI; copying code or submitting a repo you did not write is an academic-integrity violation.

Our `AI_USAGE.md` has **20 rows**, reviewed by the student, with the "What I did or changed" and "What I learned" columns in the student's own words; it records that Claude in chat helped with the plan/prompts/security commands/errors, OpenCode and Antigravity coding agents wrote code, and free-licence menu photos were added with credits in `docs/IMAGE_CREDITS.md`. Be straightforward: say AI-assisted code was reviewed and tested by you; you can explain the design, methods and trade-offs without AI; in the viva, notes and AI tools are not allowed, but the code is open. Do not claim you wrote lines you cannot explain.

---

## 11. Ten "What if…?" questions

1. **What if two kitchen screens click "Mark ready" on the same order at the same time?**
   Both load the same `version`; both pass the expected-version check; both call `flush()`. The database versioned `UPDATE` lets only the first commit (`version` increments). The second gets `OptimisticLockException` at `flush()`, caught and rethrown as `ConflictException` (`OrderService.java:157–162`), which is `@ApplicationException(rollback = true)`; the API returns 409 and the page shows the conflict message. The `AFTER_SUCCESS` observer (`OrderReadyNotifier.onOrderReady`) runs only after the winner commits, so exactly one notification is logged. Live proof: `docs/concurrency-proof.ps1`, 10/10 runs one 200, one 409, one notification.

2. **What if an item becomes unavailable or its price changes while it is sitting in a customer's cart?**
   `Cart` stores only item ids and quantities. `CartService.getCart` re-reads each `MenuItem` and computes fresh prices/totals, and `OrderService.placeOrder` re-checks every item against the database, rejects a missing/unavailable item with `IllegalArgumentException`, and snapshots the current name/price into a new `OrderItem`. The servlet keeps the cart on failure and shows the flash error. Already-saved orders keep their own `item_name`/`unit_price` snapshots, so later edits do not change them (`PersistenceIntegrationTest.adminMenuEditKeepsOldOrderPriceAndName`).

3. **What if an admin tries to delete a menu item that appears in old orders?**
   `MenuAdminService.deleteMenuItem(Long)` calls `menuItemRepository.countOrderReferences(itemId)` (JPQL `SELECT COUNT(oi) FROM OrderItem oi WHERE oi.menuItem.id = :menuItemId`). If the count is > 0, it does not delete: it sets `available = false`, saves, and returns the message that the item is used by past orders and was disabled instead. Only an item with zero references is removed with `menuItemRepository.delete(item)`. Past orders are still safe anyway because `OrderItem` copied the name/price at order time.

4. **What if the database is down or a query fails during a request?**
   The service's JTA transaction cannot run; JPA/container throws an exception, and the mapped container error handling (`web.xml` maps `Throwable` to `/error`; `ErrorServlet` logs the exception server-side and returns generic HTML or JSON `{"error":"..."}`) avoids exposing SQL/H2/Hibernate details or a stack trace. For JAX-RS resource exceptions there are specific mappers for validation/not-found/conflict/malformed JSON; there is no generic `ExceptionMapper<Throwable>`, so unusual unhandled API errors rely on container error-page mapping. Be honest: the app has no retry/circuit-breaker or health endpoint, and DB-down behavior was not live-tested. During deployment with a missing datasource, startup fails in WildFly's log; production uses `validate` and a configured datasource.

5. **What if an anonymous user or an `ADMIN` tries to call `PATCH /api/orders/1/status` or `GET /api/kitchen/queue`?**
   `AuthFilter` intercepts `/api/kitchen` and the status PATCH before JAX-RS: no authenticated session → `allowApi` writes `401 {"error":"Authentication required."}`; wrong role → `403 {"error":"Insufficient role."}`. The filter returns immediately, so the resource/service is never called. `KITCHEN` is the only role allowed on those API paths; `ADMIN` receives 403 on the API even though the filter currently lets `ADMIN` open the `/kitchen` HTML page. `AuthFilterTest.adminCannotReadKitchenQueue`, `adminCannotPatchOrderStatus`, `anonymousApiKitchenReturns401Json` and `anonymousPatchOrderStatusReturns401Json` cover this; live `AUTH`/`API` checks in `docs/security-results.txt` passed.

6. **What if someone guesses or enumerates pickup numbers (`P-0001`, `P-0002`, …)?**
   They can enumerate them, because numbers are sequential and public lookup requires only the number. The mitigation is data minimisation: `PublicOrderDto` and `PublicOrderView` return only `pickupNumber`, `status` and item snapshots, never `customerName`, internal `id`, `totalAmount` or `version`; unknown numbers return 404 JSON or a clean HTML message. There is no per-order lookup secret/token, no ownership check (customers have no accounts), and no rate limit. This is a documented privacy limitation, not a claim that enumeration is blocked.

7. **What if a customer enters `<script>alert(1)</script>` or SQL payloads in the name, login or pickup number?**
   For XSS, JSP output uses `<c:out>`/`fn:escapeXml` (and no scriptlets); `customerName` is escaped on the kitchen page and omitted from public views/DTOs, and API responses are JSON DTOs. For SQL injection, repositories use JPQL named parameters (`setParameter`), ids are parsed with `Long.valueOf`, and pickup numbers are bound as a parameter; payloads become literal invalid values and return 404/400/clean message, with no SQL/H2/Hibernate errors. Live probes in `docs/security-results.txt` passed. Limit: no CSP/`X-Content-Type-Options` headers; `normalizePickupNumber` does not regex-validate (see Q31).

8. **What if an attacker fixes a session ID before login, or steals a session cookie?**
   Session fixation: `LoginServlet.doPost` invalidates the old session and creates a new one (`request.getSession(true)`) on successful login, stores role/username server-side and issues a fresh CSRF token; a pre-login ID cannot access protected pages after login. `web.xml` sets `tracking-mode` to `COOKIE` so `;jsessionid=` URL rewriting is not used, and `HttpOnly` protects the cookie from JavaScript. Cookie theft: a stolen `JSESSIONID` is a bearer credential until logout/expiry, because the app stores no per-request token and has no server-side revocation list; there is no HTTPS in the demo, so `Secure`/`SameSite` are not set and no explicit session timeout is configured (container default). Logout is POST-only with CSRF and invalidates the session.

9. **What if someone hammers the login form or deliberately tries to lock out `chef`?**
   `LoginAttemptService` tracks failures per trimmed/lowercased username in a `ConcurrentHashMap`; after 5 failures the username is locked for 60 seconds, `LoginServlet` returns HTTP 429 with `Retry-After: 60` and a generic message before calling `AuthService` (so the password hash is not checked), and a successful login resets the count. Unknown usernames are tracked too, so the response does not reveal existence. Be honest about the trade-off: because the key is only the username, anyone can deliberately lock `chef`/`admin` for a minute (denial of service); the state is in memory, not shared across nodes, resets on WildFly restart, there is no per-IP throttle/CAPTCHA, and failed attempts are not written to an audit log.

10. **What if the application runs on multiple WildFly nodes, or restarts in the middle of orders?**
    `PickupNumberGenerator` is an EJB `@Singleton` with an in-memory `lastNumber`; on restart it re-seeds from `orderRepository.findAllPickupNumbers()`, so a single restarted node continues after the highest stored number, but a rolled-back transaction may leave a gap. Two nodes each have their own counter and can generate the same `P-xxxx`; the database `UNIQUE` constraint on `orders.pickup_number` rejects the duplicate, but `OrderService.placeOrder` has no retry on that constraint failure. `LoginAttemptService` is also per-JVM in-memory, so lockouts are not shared and reset on restart. Session state (`Cart` and session auth attributes) is local to the node unless sessions are replicated/sticky; the project was tested on one WildFly 41 instance and documents this as a known limit.

---

## 12. Five "Show me the exact line" questions

### 1. Show the single status-transition rule.
**File:** `src/main/java/com/foodtruck/entity/OrderStatus.java`, lines 23–33, method `canTransitionTo`:

```java
public boolean canTransitionTo(OrderStatus target) {
    if (target == null) {
        return false;
    }
    return switch (this) {
        case RECEIVED -> target == PREPARING || target == CANCELLED;
        case PREPARING -> target == READY;
        case READY -> target == COLLECTED;
        case COLLECTED, CANCELLED -> false;
    };
}
```

**Say:** "This exhaustive switch is the only transition rule. Null is never allowed. `OrderStatusTest` checks all 25 from/to pairs plus null. `OrderService.changeStatus` calls this, and the kitchen page builds buttons from it."

### 2. Show where optimistic locking and the stale-version conflict are handled.
**File:** `src/main/java/com/foodtruck/service/OrderService.java`, lines 146–162, inside `changeStatus`:

```java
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
```

**Also mention:** `src/main/java/com/foodtruck/entity/Order.java`, lines 54–56 (`@Version @Column(nullable = false) private Long version;`), and that `ConflictException` is `@ApplicationException(rollback = true)`. `flush()` makes the versioned `UPDATE` run inside the method so a simultaneous commit's `OptimisticLockException` is converted to the same 409 conflict.

### 3. Show where the READY notification is guaranteed to happen only once and after commit.
**File 1:** `src/main/java/com/foodtruck/service/OrderService.java`, lines 164–166:

```java
if (target == OrderStatus.READY) {
    readyEvents.fire(new OrderReadyEvent(order.getId(), order.getPickupNumber()));
}
```

**File 2:** `src/main/java/com/foodtruck/service/OrderReadyNotifier.java`, lines 18–20:

```java
public void onOrderReady(@Observes(during = TransactionPhase.AFTER_SUCCESS) OrderReadyEvent event) {
    LOG.info("Pickup notification: order " + event.pickupNumber() + " is READY for pickup.");
}
```

**Say:** "The event fires only for a `READY` target after `flush()`; the observer is `AFTER_SUCCESS`, so a rollback never calls it. Each order transitions to READY at most once because `OrderStatus.canTransitionTo` forbids going back to PREPARING/READY; the concurrency proof logs exactly one notification."

### 4. Show where authorization is enforced on the REST path, not just the web page.
**File:** `src/main/java/com/foodtruck/web/AuthFilter.java`, lines 42–58 in `doFilter`:

```java
if (path.startsWith(WebPaths.API_PREFIX)) {
    if (isPathOrSubpath(path, WebPaths.API_KITCHEN)) {
        if (!allowApi(request, response, Role.KITCHEN)) {
            return;
        }
    } else if (isPathOrSubpath(path, WebPaths.API_ADMIN)) {
        if (!allowApi(request, response, Role.ADMIN)) {
            return;
        }
    } else if (isOrderStatusPatch(path, method)) {
        if (!allowApi(request, response, Role.KITCHEN)) {
            return;
        }
    }
    chain.doFilter(request, response);
    return;
}
```

**Also show:** `AuthFilter.allowApi`, lines 92–105 (`!AuthSession.isAuthenticated` → 401 JSON; `!AuthSession.hasAnyRole(request, allowedRoles)` → 403 JSON) and `isOrderStatusPatch`, lines 111–115 (`"PATCH".equalsIgnoreCase(method)` and path starts `/api/orders/` and ends `/status`). The filter returns before `chain.doFilter`, so protected JAX-RS resources are never invoked for anonymous/wrong-role callers.

### 5. Show where login prevents session fixation.
**File:** `src/main/java/com/foodtruck/web/LoginServlet.java`, lines 88–97 in `doPost`:

```java
HttpSession oldSession = request.getSession(false);
if (oldSession != null) {
    oldSession.invalidate();
}
HttpSession session = request.getSession(true);
session.setAttribute(AuthSession.USER_ID, user.getId());
session.setAttribute(AuthSession.USERNAME, user.getUsername());
session.setAttribute(AuthSession.ROLE, user.getRole().name());
AuthSession.csrfToken(request, true);
response.sendRedirect(request.getContextPath() + WebPaths.KITCHEN);
```

**Say:** "The old session is invalidated and a new one is created, so a pre-login `JSESSIONID` is useless after login; role and username are server-side session attributes, not cookies, and a fresh CSRF token is issued. `LoginServletTest.successfulLoginInvalidatesOldSessionAndStartsNewSessionWithRoleAndCsrf` verifies it."

---

## 13. Honest limits and doc-vs-code points to know before the viva

Volunteer these clearly instead of hiding them; the PDF says a known limitation is worth more than a hidden one.

1. **Public pickup numbers are enumerable.** Sequential `P-0001`, `P-0002`, …; public lookup returns only `pickupNumber`, `status`, `items`; no per-order lookup token or rate limit. `README.md` and `docs/security.md` document this.
2. **Security testing was local Windows PowerShell, not Kali.** `docs/security-tests.ps1` final result is 35 passed / 0 failed; the Kali/Burp/ZAP/sqlmap checklist exists in `AGENTS.md`, but the recorded proof was run against `http://localhost:8080/foodtruck` on Windows.
3. **Lockout is in-memory per username, 60 seconds, after 5 failures.** Anyone can deliberately lock a real staff account briefly; state resets on WildFly restart and is not shared across nodes. No IP throttle, CAPTCHA or failed-login audit logging; unknown users return before BCrypt (timing difference possible).
4. **Single-node in-memory concurrency state.** `PickupNumberGenerator` (`@Singleton`) and `LoginAttemptService` (`@ApplicationScoped`) are one shared in-memory instance per JVM; unique `pickup_number` is the final DB guard, but multi-node collisions have no retry. No session replication/sticky-session config. Tested on one WildFly 41 node.
5. **HTTP-only demo.** `JSESSIONID` is `HttpOnly` with `COOKIE` tracking, but not `Secure`/`SameSite`; no HTTPS connector; no CSP/`X-Content-Type-Options`; demo passwords (`chef`/`kitchen123`, `admin`/`admin123`) are published and `db/prod/seed.sql` does not disable them. These are open `PRODUCTION_CHECKLIST.md` gaps.
6. **API PATCH has no CSRF token/header.** It relies on the staff session cookie and browser CORS/no wildcard CORS; documented in `docs/api.md` and `docs/security.md`. A stolen cookie can call it until logout/expiry.
7. **`ADMIN` can open the `/kitchen` HTML page.** `AuthFilter` allows `KITCHEN` or `ADMIN` for `/kitchen/*` (line 80), while the KITCHEN-only API rejects `ADMIN` (403). Known design point; if the policy requires kitchen-page exclusivity, change the page rule.
8. **No payment, email/SMS, customer accounts or order history.** READY is a CDI `AFTER_SUCCESS` event that writes one server log line via `OrderReadyNotifier`; "simulated notification" is the honest description. Stretch goals (daily specials, sales summary, estimated prep time) are not implemented.
9. **Dev H2 resets on every deployment.** `create-drop` + `import.sql`; production uses PostgreSQL `validate` with manual schema/seed scripts. Backup/restore was tested manually; no scheduled backup/monitoring/least-privilege DB role yet.
10. **Annotation/doc mismatches to state accurately:**
    - Transactions use EJB `@TransactionAttribute(TransactionAttributeType.REQUIRED)`, not `jakarta.transaction.Transactional` (PDF evidence wording says `@Transactional`; the boundary is still on services, not servlets/repositories).
    - `docs/security-details.md` says pickup numbers are regex-validated; actual `OrderService.normalizePickupNumber` only trims/uppercases, and SQL safety comes from bound JPQL parameters.
    - `OrderService` class Javadoc says "Pickup numbers come from sequence-generated order ids", but the actual code calls `PickupNumberGenerator.nextPickupNumber()` (synchronized singleton counter seeded from existing numbers); do not repeat the stale comment.
    - `docs/security-details.md` says `AuthFilter` inspects the "container-normalized path"; actual code computes `path = request.getRequestURI().substring(contextPath.length())` (`AuthFilter.java:38–39`) and matches only the exact base or base + `/` (`isPathOrSubpath`, lines 107–109). The recorded 35-check script did **not** test path-parameter variants such as `/kitchen;jsessionid=x` or `//kitchen`; be honest that the filter uses the raw request URI, and verify container normalization/those variants before claiming that class of bypass is closed.
11. **Testing limits.** Mockito unit tests + H2 `RESOURCE_LOCAL` integration (not Arquillian), no real-container JTA test, no DB-down/load/HTTPS/multi-node test, no generic `ExceptionMapper<Throwable>`; manual service validation rather than a Bean Validation executor. `mvn clean package` and `-Pprod` both passed 205 tests on a clean clone at the tag.
12. **AI policy and ownership.** `AI_USAGE.md` has 20 rows in the student's words; coding agents wrote code, and the student must be able to explain every part and reproduce a small piece without AI (Section 9). In the viva: code open, notes and AI tools not allowed; answer "why" and name trade-offs, not just what a line does.
