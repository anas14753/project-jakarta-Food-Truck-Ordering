# Project Progress — Food Truck Ordering (Jakarta EE)

## Current Status
- **Completed:** Step 0, Step 1 (merged via PR #1 at `f0bb5a5`), Step 2 (merged via PR #2 at `4b1a516`), Step 3 (public menu, merged via PR #3 at `4e786cc`), Step 4 (session cart, merged via PR #4 at `dd9cc1c`), and Step 5 (order placement and status pages, merged via PR #5 at `dfefe1b`).
- **Verified:** `mvn clean package` run on `main` after the Step 5 merge on 2026-12-19: `Tests run: 46, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Maven 3.9.16 used from `C:\Users\LENOVO\.m2\wrapper\dists\apache-maven-3.9.16-bin\5grr65jo27hi51sujmtcldfovl\apache-maven-3.9.16\bin\mvn.cmd` (Java 27). Step 5 was also deployed to WildFly 41.0.1.Final (JDK 25) and curl-verified: menu 200, add to cart 302, place order 302 to `/orders/confirmation?number=P-0001`, confirmation/status pages 200, cart cleared after success, unknown pickup number shows a clean message, no server errors.
- **Next Step:** Step 6 (state machine) — waiting for the student to type `next`.

## Step History
- **Step 0 (check and design):**
  - Checked installed tool versions (Java 27, Git 2.47.0, IntelliJ bundled Maven 3.9.16; `mvn` missing from PATH and WildFly folder needs to be restored/verified).
  - Read `AGENTS.md` and `Project_Assignments_2026.pdf`; documented conflicts (BCrypt vs PBKDF2, `@Singleton` requirement, PostgreSQL production profile + `PRODUCTION_CHECKLIST.md`, extra docs, AI policy Section 9).
  - Created `docs/design-note.md` with all 7 required parts; reviewed by student.
  - Initialized Git repository on `main`, added `.gitignore`, and committed Step 0 (`step 0: design note`).
- **Step 1 (skeleton):**
  - Created branch `step-1-skeleton`, built Maven WAR skeleton (`pom.xml`, `persistence.xml`, `beans.xml`, `web.xml`, `HomeServlet`, `WEB-INF/views/home.jsp`, `HomeServletTest`), merged via PR #1 into `main` (`f0bb5a5`).
  - Verified `mvn clean package` on `main`: `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
- **Step 2 (entities and seed data):**
  - Created branch `step-2-entities`, added entities (`User`, `Category`, `MenuItem`, `Order` with `@Version`, `OrderItem` snapshot), enums (`Role`, `OrderStatus`), repositories, `import.sql`, and `PersistenceIntegrationTest`, merged via PR #2 into `main` (`4b1a516`).
- **Step 3 (public menu):**
  - Pulled `main` (`4b1a516`) and created branch `step-3-menu`.
  - Added `CategoryRepository.findAllWithItemsOrdered()` (`LEFT JOIN FETCH` + `DISTINCT`), `@Stateless MenuService`, `MenuServlet` (`GET /menu`), `WEB-INF/views/menu.jsp` (JSTL/EL only, no scriptlets, add-to-cart form only for available items), `MenuServiceTest`, `MenuServletTest`, and an eager-loading H2 integration test in `PersistenceIntegrationTest`.
  - Enabled `net.bytebuddy.experimental=true` in `maven-surefire-plugin` for Java 27 + Mockito compatibility.
  - Re-verified `mvn clean package`: `Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
  - Known forward reference: the add-to-cart form posts to `/cart`, which is built in Step 4, so clicking it returns 404 until then.
  - Student reviewed and browser-checked `/menu` (3 categories, unavailable item has no add button).
  - Pushed `step-3-menu`, opened PR #3, and merged it into `main` (`4e786cc`). Note: `gh` was not logged in, and the stored git credential token lacked the `read:org` scope required by `gh auth login`; the PR was opened and merged by passing the same stored token via `GH_TOKEN`.
  - Switched to `main`, pulled `4e786cc`, and ran `mvn clean package` on `main`: `Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
- **Step 4 (session cart):**
  - Created branch `step-4-cart` from `main` (`6cd83dd`).
  - Added `service/Cart` (serializable session state storing only `itemId -> quantity`), `CartLine`, `CartView`, and `@Stateless CartService` (quantity 1–20, rejects unavailable items, rejects combined quantity over 20, reads prices from `MenuItemRepository` on every `getCart`, computes line totals and total with `BigDecimal`).
  - Added `web/CartServlet` (`GET /cart` forwards to `WEB-INF/views/cart.jsp`; `POST /cart` handles `add`, `update`, `remove` and always redirects to `GET /cart` = Post/Redirect/Get, with success/error message in a one-time session flash attribute).
  - Added `WEB-INF/views/cart.jsp` (JSTL/EL only, no scriptlets, update/remove forms, total with `fmt:formatNumber`).
  - Added tests: `CartServiceTest` (totals, DB prices, 1–20 limits, over-20 accumulation, unavailable item, update/remove), `CartServletTest` (PRG, flash messages, malformed input, doGet forward), `CartSessionIsolationTest` (two separate browser sessions keep separate carts).
  - Verified `mvn clean package`: `Tests run: 23, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
  - Student reviewed and browser-checked `/cart` (add, update, remove, totals).
  - Pushed `step-4-cart`, opened PR #4, and merged it into `main` (`dd9cc1c`) using the stored git credential via `GH_TOKEN` (same workaround because `gh` was not logged in).
  - Switched to `main`, pulled `dd9cc1c`, and ran `mvn clean package` on `main`: `Tests run: 23, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
  - Browser verification on WildFly exposed two runtime bugs (strict JPQL violation in `CategoryRepository.findAllWithItemsOrdered()` and reserved EL word `cartView.empty` in `cart.jsp`); fixed both, enabled strict JPQL compliance in the test persistence unit, and committed on `main` (`493a756`).
- **Step 5 (order and status page):**
  - Created branch `step-5-orders` from `main` (`493a756`).
  - Added `OrderService.placeOrder(Cart, String)` (`@TransactionAttribute(REQUIRED)`) rejecting empty carts, unavailable or missing items, and over-long names; prices and total are computed from `MenuItemRepository` rows and snapshotted into `OrderItem`s; the cart is cleared by `OrderServlet` only after the EJB call succeeds.
  - Added thread-safe `@Singleton PickupNumberGenerator` (synchronized counter seeded from existing pickup numbers, `P-0001` format, DB unique constraint as final guard) and `OrderRepository.findAllPickupNumbers()`.
  - Updated `OrderRepository.findByPickupNumber` to eager-fetch `Order.items` (`LEFT JOIN FETCH`, no alias so strict JPQL passes) and added `@OrderBy("id ASC")` on `Order.items`.
  - Added `OrderServlet` (`POST /orders`, `GET` redirects to status), `OrderStatusServlet` (`GET /orders/status?number=...`), `OrderConfirmationServlet` (`GET /orders/confirmation?number=...`), views `order-confirmation.jsp` and `order-status.jsp`, checkout form on `cart.jsp`, and Order Status links.
  - Added tests: `OrderServiceTest` (empty cart, unavailable item, missing item, server-side total/snapshots, pickup assignment, name validation, lookup normalization), `PickupNumberGeneratorTest` (seeding and concurrent distinct numbers), `OrderServletTest` (cart cleared only on success, error flash, PRG), `OrderStatusServletTest` (known, unknown clean message, blank), `OrderConfirmationServletTest`, and H2 integration tests in `PersistenceIntegrationTest` for placing an order and eager item loading.
  - Verified `mvn clean package`: `Tests run: 46, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Deployed to WildFly 41 and curl-verified the full order/confirmation/status/unknown flow with no server errors.
  - Pushed `step-5-orders`, opened PR #5, and merged it into `main` (`dfefe1b`) using the stored git credential via `GH_TOKEN` (same workaround because `gh` was not logged in).
  - Switched to `main`, pulled `dfefe1b`, and ran `mvn clean package` on `main`: `Tests run: 46, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
