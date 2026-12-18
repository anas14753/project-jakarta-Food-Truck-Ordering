# AGENTS.md: Food Truck Ordering (Jakarta EE)

You are helping a student build this individual project. He must defend it in an oral exam.

## How you must work
1. Do **one step at a time**, in order. Never start the next one until the student types `next`.
2. Before coding, say in 3 to 5 lines what you will do.
3. After coding, run the tests of the step. Report the real output. Never say a test passed if you did not run it. If you cannot run it, give the exact manual commands and wait.
4. If a test fails, find the root cause, fix it and test again.
5. Then explain the changed files in simple English and ask him 2 exam-style questions.
6. Tell him the commit message, update `PROGRESS.md`, and stop.
7. Read `PROGRESS.md` first in every new session.
8. If there is a course PDF in `docs/`, read it first. It overrides this file. Tell him about any conflict, and before writing code check its AI policy (Section 9) and tell him what it requires.

## Project brief
Customers order ahead from a food truck and the kitchen sees what to cook next.
- Menu with categories, prices, availability toggle.
- Cart with quantities, held in the session.
- Order placement with a pickup number; customer status page by number.
- Kitchen dashboard: queue and status changes.
- Admin role for menu management.
- REST API: `GET /api/menu`, `POST /api/orders`, `GET /api/orders/{number}`, `PATCH /api/orders/{id}/status`, `GET /api/kitchen/queue`.
- Status: RECEIVED -> PREPARING -> READY -> COLLECTED. CANCELLED only from RECEIVED. No going back, no skipping.
- The rule lives in one place in the service layer. Illegal transition: clear message and HTTP 409. Optimistic locking: two kitchen screens cannot both move an order to READY or send two notifications.
- Entities: User, Category, MenuItem, Order, OrderItem.
- Stretch (only at the end, if asked): daily specials, sales summary, estimated prep time.

## Technical rules
- Java 17+, Maven WAR, WildFly 41, Jakarta EE version supported by it, Servlets, JSP + JSTL, CDI, EJB, JPA with H2 (`java:jboss/datasources/ExampleDS`), JAX-RS, Bean Validation, JUnit 5, Mockito.
- `jakarta.*` only. No Spring, no Lombok, no scriptlets in JSP.
- Layers: web/api -> service -> repository -> entity. Base package `com.foodtruck`.
- Money is BigDecimal. Tables `users`, `orders`, `order_item`. Enums stored as STRING.
- Keep the code small and explainable.

## Steps

### Step 0: check and design
Check Java, Maven, WildFly and Git versions. Write `docs/design-note.md` (one page): problem, users, roles, user stories, ER diagram (Mermaid), the hard part, two risks. He must review and rewrite it in his own words.
**Test:** all tools answer with a version; the note has all seven parts.

### Step 1: skeleton
pom.xml, packages, persistence.xml, beans.xml, .gitignore, home page.
**Test:** `mvn clean package` succeeds; after deployment the home page returns 200.

### Step 2: entities and seed data
Entities with validation, `@Version` on Order, OrderItem copies name and price, repositories, `import.sql` (3 categories, 8 items, no id collisions).
**Test:** deploys with no JPA error; seeded rows can be read.

### Step 3: public menu
Items by category; unavailable items cannot be added.
**Test:** `/menu` shows 3 categories; an unavailable item has no add button.

### Step 4: session cart
Add, update, remove, total. Quantity 1 to 20. Prices read from the database. Post/Redirect/Get.
**Test:** unit tests for totals and limits; two browsers have separate carts.

### Step 5: order and status page
`OrderService.placeOrder` in one transaction: reject empty cart and unavailable items, compute total on the server, unique pickup number safe under concurrency, clear cart only on success. Confirmation and status pages.
**Test:** unit tests for empty cart, unavailable item, total; unknown number gives a clean message.

### Step 6: state machine
`canTransitionTo` on the enum. `changeStatus(id, target, expectedVersion)` is the only place that changes status. Illegal or stale throws a ConflictException that rolls back. Turn `OptimisticLockException` from a simultaneous commit into the same exception. READY fires a CDI event observed `AFTER_SUCCESS` that logs one notification.
**Test:** a unit test for every from/to pair and for a stale version.

### Step 7: login and kitchen dashboard
PBKDF2 salted hashes, roles KITCHEN and ADMIN, demo users, new session id at login, a filter protecting kitchen, admin and protected API paths (redirect for pages, 401/403 JSON for API). If the PDF requires Jakarta Security, use that. Dashboard: oldest first, only legal buttons, version and CSRF token in forms, auto refresh.
**Test:** anonymous is blocked; kitchen cannot open admin; two tabs on the same order, the second click shows a conflict.

### Step 8: admin
Create and edit categories and items, toggle availability, validation, CSRF. Never delete items used by past orders.
**Test:** invalid price is rejected; a toggled item changes on the public menu; old orders keep their price.

### Step 9: REST API
DTOs only. Same services as the web pages. PATCH body `{"status":"READY","version":2}`. Errors as `{"error":"..."}`: 400, 401, 403, 404, 409. POST returns 201. Write `docs/api.http`.
**Test:** call each endpoint with curl, including every error case.

### Step 10: concurrency proof
A script in `docs/` that logs in and sends two simultaneous PREPARING -> READY requests with the same version.
**Test:** one 200, one 409, exactly one notification in the log. Run it 10 times.

### Step 11: audit and README
Run all tests. If the PDF is present, check the technical requirements, rubric, Section 8 and Appendix C and list done / partly / missing. Fix after approval. Write README.md: setup, run, demo accounts, API, known limits, AI use.
**Test:** a fresh clone builds and runs by following the README only.

### Step 12: viva practice
Ask one question at a time about the code and correct the answers.
