# Food Truck Ordering (Jakarta EE)

Food Truck Ordering is a Jakarta EE 11 web application where customers browse a food truck menu and order ahead from a session cart without creating an account. Customers add available items in quantities of 1 to 20, place an order, receive the next pickup number (for example `P-0001`), and can check the order's status and items on public confirmation and status pages. Kitchen staff (`KITCHEN` role) log in to a `/kitchen` dashboard that lists active orders oldest first and lets them move each order only along `RECEIVED -> PREPARING -> READY -> COLLECTED` (or cancel it only while `RECEIVED`). Admins (`ADMIN` role) log in to `/admin` to create and edit categories and menu items, change prices and toggle availability, while old orders keep the item names and prices snapshotted when they were placed. The same service layer backs both the JSP pages and a JSON REST API under `/api`, and optimistic locking plus a single transition rule in `OrderService` prevent two kitchen screens from both moving an order to the same next status or sending duplicate READY notifications.

- Local URL: `http://localhost:8080/foodtruck`
- Demo staff accounts: `chef` / `kitchen123` (`KITCHEN`) and `admin` / `admin123` (`ADMIN`). There are no customer accounts.
- API request examples: `docs/api.http` · API reference: `docs/api.md`
- ER diagram: `docs/erd.md` · Security overview: `docs/security.md` · Security details: `docs/security-details.md`
- SQL with bound parameter values (R4 evidence): `docs/sql-log.txt`

## Roles and permissions

| Role | How to log in | Permitted |
| --- | --- | --- |
| Anonymous customer | No login | View `/`, `/menu`; change the session cart on `/cart`; place an order with `POST /orders` and view `/orders/confirmation` and `/orders/status` by pickup number; call `GET /api/menu`, `POST /api/orders` and `GET /api/orders/{number}`. |
| `KITCHEN` | `chef` / `kitchen123` | View `/kitchen` and submit legal status changes; call `GET /api/kitchen/queue` and `PATCH /api/orders/{id}/status`. Blocked with 403 from `/admin` and `/api/admin/*`. |
| `ADMIN` | `admin` / `admin123` | View `/admin` and manage categories and menu items. The current filter also lets `ADMIN` open the `/kitchen` HTML page, but `ADMIN` is rejected with 403 JSON from the KITCHEN-only API endpoints (`/api/kitchen/queue` and `PATCH /api/orders/{id}/status`). |

Authorization lives in one central servlet filter (`web/AuthFilter`); hidden buttons are only presentation. All state-changing HTML forms require the session `csrfToken`; the REST API uses the staff `JSESSIONID` session cookie without a CSRF form token. Details and known limits are in `docs/security.md`; the full detail version is in `docs/security-details.md`.

## Request path

The two representative write requests below are drawn as plain ASCII so they stay readable when printed or exported to PDF.

### `POST /orders` (customer checkout from the web cart)

```text
Browser (cart form)
  |  POST /foodtruck/orders  (cookie JSESSIONID; form: customerName, csrfToken)
  v
AuthFilter (/*)
  |  path = /orders (public page); POST is state-changing
  |  AuthSession.isValidCsrf(request): form csrfToken must match session token
  |-- missing/wrong token --> sendError(403), request stops --> /error (ErrorServlet) --> error.jsp
  |  valid token
  v
OrderServlet.doPost
  |  injected @SessionScoped Cart + @Stateless OrderService
  |  calls OrderService.placeOrder(cart, customerName)
  v
OrderService.placeOrder  [@TransactionAttribute(REQUIRED), one JTA transaction]
  |-- empty cart / bad name / unavailable item --> IllegalArgumentException
  |      +--> OrderServlet sets one-time flash, keeps cart, HTTP 302 to /cart
  |  per cart line: MenuItemRepository.findById(itemId)
  |      -> JPA SELECT menu_item ... WHERE id=?  (availability and price from DB)
  |  build Order and OrderItem snapshots (name, unit price, quantity, line total)
  |  PickupNumberGenerator.nextPickupNumber()  [@Singleton, synchronized counter]
  |      |-- first call: OrderRepository.findAllPickupNumbers() seeds the counter
  |      +--> returns P-0001, P-0002, ...
  |  OrderRepository.save(order) -> JPA INSERT orders + INSERT order_item
  |  commit to H2 ExampleDS (dev) or PostgreSQL FoodTruckPostgresDS (prod)
  v
OrderServlet.doPost (after the transaction commits)
  |  cart.clear()  (cleared only on success)
  |  HTTP 302 Location: /foodtruck/orders/confirmation?number=P-0001  (PRG)
  v
Browser GET /foodtruck/orders/confirmation?number=P-0001
  |  AuthFilter: public GET, allowed through
  v
OrderConfirmationServlet.doGet
  |  OrderService.findByPickupNumber("P-0001")
  |      -> OrderRepository.findByPickupNumber(...)  (LEFT JOIN FETCH items)
  |  request attribute "order" = PublicOrderView (no customer name/id/total)
  |  forward to WEB-INF/views/order-confirmation.jsp
  v
order-confirmation.jsp --> HTML response (JSTL/EL escaping)
```

### `PATCH /api/orders/{id}/status`

```text
API client / kitchen screen / curl
  |  PATCH /foodtruck/api/orders/1/status
  |  header: Content-Type: application/json, cookie JSESSIONID (KITCHEN)
  |  body: {"status":"READY","version":2}
  v
AuthFilter (/*)
  |  path starts with /api; PATCH /orders/{id}/status matches isOrderStatusPatch
  |  allowApi(request, response, Role.KITCHEN)
  |-- no staff session --> HTTP 401 JSON {"error":"Authentication required."}
  |-- wrong role (ADMIN) --> HTTP 403 JSON {"error":"Insufficient role."}
  |  KITCHEN session; API calls use the session cookie, not the HTML csrfToken
  v
JAX-RS /api (FoodTruckApplication) -> OrderResource.updateStatus(id, body)
  |  parses id, status and version; invalid input -> 400 JSON via exception mapper
  |  calls OrderService.changeStatus(id, target, expectedVersion)
  v
OrderService.changeStatus  [@TransactionAttribute(REQUIRED), one JTA transaction]
  |  OrderRepository.findById(id) -> SELECT orders LEFT JOIN FETCH order_item
  |-- order missing --> NotFoundException --> HTTP 404 JSON
  |-- expectedVersion != order.version --> ConflictException (rolls back) --> 409 JSON
  |-- !order.status.canTransitionTo(target) --> ConflictException (rolls back) --> 409 JSON
  |  order.setStatus(target)
  |  OrderRepository.flush()
  |      -> UPDATE orders SET ..., version=? WHERE id=? AND version=?
  |-- OptimisticLockException (other kitchen screen committed first)
  |      --> ConflictException (rolls back) --> HTTP 409 JSON
  |  if target == READY: fire OrderReadyEvent
  |      -> OrderReadyNotifier @Observes(AFTER_SUCCESS) logs one notification after commit
  |  commit to H2 ExampleDS (dev) or PostgreSQL FoodTruckPostgresDS (prod)
  v
OrderResource.updateStatus
  |  OrderDto.from(changed)  (JSON DTO, never a JPA entity)
  +--> HTTP 200 JSON with Content-Type: application/json
       (includes pickupNumber, status, items, totalAmount and incremented version)
```

**R4 evidence - SQL with bound parameter values:** [`docs/sql-log.txt`](docs/sql-log.txt) contains real log lines captured on 2026-12-26 from the running dev WildFly (H2 `ExampleDS`, Hibernate ORM 7.4.5.Final). `org.hibernate.SQL` was set to `DEBUG` and `org.hibernate.orm.jdbc.bind` to `TRACE`; then one order was placed with `POST /api/orders` and its status was changed with `PATCH /api/orders/1/status`. Each SQL statement is followed by its actual `binding parameter (...) <- [...]` lines, including the optimistic-lock `UPDATE ... WHERE id=? AND version=?`. The header records the exact requests and that both loggers were removed afterwards while the root logger stayed at `INFO`.

## Business layer: classes and scopes

Every CDI/EJB class annotated with `@Stateless`, `@Singleton`, `@SessionScoped` or `@ApplicationScoped`, and why that scope was chosen:

| Scope | Class | Why this scope |
| --- | --- | --- |
| `@Stateless` | `service.AuthService` | Stateless login check against `UserRepository` and `PasswordHasher`; pooled instances hold no per-request state. |
| `@Stateless` | `service.OrderService` | Stateless transactional business rules for placing orders, changing status, pickup lookup and kitchen queue; all data is passed in or read from the database. |
| `@Stateless` | `service.CartService` | Stateless cart operations; the cart state lives in the caller's `Cart` bean and prices are re-read from `MenuItemRepository`, so no server-side per-client state is needed here. |
| `@Stateless` | `service.MenuService` | Stateless read-only menu query; no per-client state. |
| `@Stateless` | `service.MenuAdminService` | Stateless admin operations with validation; each admin request is independent and gets its own transaction. |
| `@Singleton` | `service.PickupNumberGenerator` | Exactly one shared in-memory counter and `synchronized` allocation method must serialize pickup-number generation across all concurrent checkouts; seeded from the database on first use. |
| `@SessionScoped` | `service.Cart` | One cart per browser/HTTP session, so two browsers have separate quantities; holds only a `Serializable` map of item ids to quantities. |
| `@ApplicationScoped` | `repository.UserRepository` | Stateless JPA data access bean sharing the container-managed `EntityManager` proxy; no per-client state. |
| `@ApplicationScoped` | `repository.CategoryRepository` | Same stateless JPA repository pattern; one application-wide bean. |
| `@ApplicationScoped` | `repository.MenuItemRepository` | Same stateless JPA repository pattern; one application-wide bean. |
| `@ApplicationScoped` | `repository.OrderRepository` | Same stateless JPA repository pattern; one application-wide bean. |
| `@ApplicationScoped` | `service.PasswordHasher` | Stateless BCrypt helper (cost 12) with no mutable state; one shared application bean. |
| `@ApplicationScoped` | `service.LoginAttemptService` | One shared in-memory `ConcurrentHashMap` of failed-login counts and lockout times, so every login request for a username sees the same counter. |
| `@ApplicationScoped` | `service.OrderReadyNotifier` | Application-wide CDI event observer that logs one READY notification after the order transaction commits; no per-client state. |

The service methods that explicitly carry `@TransactionAttribute(TransactionAttributeType.REQUIRED)` are `OrderService.placeOrder(Cart, String)`, `OrderService.changeStatus(Long, OrderStatus, Long)`, `MenuAdminService.saveCategory(Long, String, String)`, `MenuAdminService.saveMenuItem(Long, String, String, String, String, boolean)`, `MenuAdminService.setAvailability(Long, boolean)` and `MenuAdminService.deleteMenuItem(Long)`. `@TransactionAttribute(REQUIRED)` is the EJB container-managed transaction boundary, the Jakarta EE equivalent of Spring's `@Transactional`: it is declared on service methods (not on servlets or repositories), so each service call runs in one JTA transaction and joins an existing transaction if one is already active; unannotated EJB business methods keep the EJB default of `REQUIRED` as well.

## Requirements

- JDK 17 or newer (built and verified with JDK 25 and Maven 3.9.16).
- Apache Maven 3.9+.
- WildFly 41 (verified with WildFly 41.0.1.Final) for running the built WAR.
- Docker Desktop with Docker Compose for the optional PostgreSQL production profile.

## Run for development (H2)

The default `dev` Maven profile packages a WAR that uses WildFly's built-in H2 datasource `java:jboss/datasources/ExampleDS` with `hibernate.hbm2ddl.auto=create-drop` and `hibernate.show_sql=true`. Seed data (3 categories, 8 menu items, the two staff users) comes from `src/main/resources/import.sql` and is recreated on each deployment.

1. Clone the repository and open a terminal in the project folder.
2. Build the WAR and run the test suite:
   ```bash
   mvn clean package
   ```
   This produces `target/foodtruck.war`. A successful build ends with `BUILD SUCCESS`.
3. Start WildFly in one terminal (stop it first if it is already running):
   ```bash
   $WILDFLY_HOME/bin/standalone.sh
   ```
   On Windows PowerShell use `C:\wildfly-41\bin\standalone.bat`. By default WildFly listens on `127.0.0.1:8080` only.
4. Wait for WildFly to start, then copy the WAR into the deployments folder (WildFly auto-deploys it):
   ```bash
   cp target/foodtruck.war "$WILDFLY_HOME/standalone/deployments/foodtruck.war"
   ```
   On Windows PowerShell: `Copy-Item target\foodtruck.war C:\wildfly-41\standalone\deployments\foodtruck.war`.
   Wait for the WildFly log line `WFLYSRV0010: Deployed "foodtruck.war"` (or `WFLYSRV0016: Replaced deployment`).
5. Open `http://localhost:8080/foodtruck/` in a browser; the home page and `http://localhost:8080/foodtruck/menu` should return HTTP 200. Log in at `/login` as `chef` or `admin` for the staff pages.

Build/test environment note: tests run under JDK 25 in this project; Surefire sets `net.bytebuddy.experimental=true` for Mockito compatibility. The code targets Java 17 (`maven.compiler.release=17`).

## Run for production (PostgreSQL + Docker)

The `prod` Maven profile targets PostgreSQL through the JNDI datasource `java:jboss/datasources/FoodTruckPostgresDS` with `hibernate.hbm2ddl.auto=validate` and `hibernate.show_sql=false`. The schema is owned by `db/prod/schema.sql` and the demo seed data by `db/prod/seed.sql`; `deploy/wildfly-postgres.cli` installs the PostgreSQL JDBC driver module and creates the datasource. The setup below was verified with WildFly 41.0.1.Final, PostgreSQL 16.4 (`postgres:16.4-alpine`), and PostgreSQL JDBC driver 42.7.4.

The commands are written for PowerShell from the repository root; bash equivalents are noted where quoting or input redirection differs. Never commit `.env`, real passwords or production password hashes.

1. Create `.env` from the template and fill in every value (`.env` is ignored by Git):
   ```powershell
   Copy-Item .env.example .env
   notepad .env
   # Values to set:
   # POSTGRES_DB=foodtruck
   # POSTGRES_USER=foodtruck_app
   # POSTGRES_PASSWORD=<strong local password>
   # DB_URL=jdbc:postgresql://127.0.0.1:5432/foodtruck
   # DB_USER=foodtruck_app
   # DB_PASSWORD=<same local password>
   # POSTGRES_JDBC_JAR=C:/Users/<you>/.m2/repository/org/postgresql/postgresql/42.7.4/postgresql-42.7.4.jar
   # Load .env into the current PowerShell session:
   Get-Content .env | ForEach-Object {
     if ($_ -match '^([A-Z_]+)=(.*)$') { Set-Item -Path "Env:$($Matches[1])" -Value $Matches[2] }
   }
   ```
   In bash/Git Bash use `set -a; . ./.env; set +a` instead of the PowerShell loader.

2. Start PostgreSQL 16.4 (published on `127.0.0.1:5432` only), wait for `healthy`, then apply the schema and seed:
   ```powershell
   docker compose up -d
   docker compose ps
   # Wait for foodtruck-postgres STATUS "Up ... (healthy)".
   Get-Content -Raw db/prod/schema.sql | docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U $env:POSTGRES_USER -d $env:POSTGRES_DB
   Get-Content -Raw db/prod/seed.sql   | docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U $env:POSTGRES_USER -d $env:POSTGRES_DB
   # Optional row check: 3 categories, 8 items, 2 demo users.
   docker compose exec -T postgres psql -U $env:POSTGRES_USER -d $env:POSTGRES_DB -c "SELECT count(*) AS categories FROM category; SELECT count(*) AS items FROM menu_item; SELECT username, role FROM users ORDER BY id;"
   ```
   In bash use `< db/prod/schema.sql` and `< db/prod/seed.sql` instead of `Get-Content -Raw ... |`.

3. Download the pinned PostgreSQL JDBC driver and point `POSTGRES_JDBC_JAR` at the jar:
   ```powershell
   mvn dependency:get "-Dartifact=org.postgresql:postgresql:42.7.4" "-Dtransitive=false"
   # Jar: $env:USERPROFILE\.m2\repository\org\postgresql\postgresql\42.7.4\postgresql-42.7.4.jar
   # Set POSTGRES_JDBC_JAR in .env to that absolute path, then reload .env:
   Get-Content .env | ForEach-Object {
     if ($_ -match '^([A-Z_]+)=(.*)$') { Set-Item -Path "Env:$($Matches[1])" -Value $Matches[2] }
   }
   Test-Path $env:POSTGRES_JDBC_JAR
   ```
   Direct Maven Central download alternative: `https://repo1.maven.org/maven2/org/postgresql/postgresql/42.7.4/postgresql-42.7.4.jar`. The CLI script installs the jar as WildFly module `org.postgresql`; it is not bundled in the WAR.

4. Build the production WAR and confirm the generated persistence unit:
   ```powershell
   mvn clean package -Pprod
   Select-String -Path target\classes\META-INF\persistence.xml -Pattern 'FoodTruckPostgresDS|validate|show_sql'
   # Expected: FoodTruckPostgresDS, validate, show_sql=false; 205 tests, BUILD SUCCESS.
   ```

5. Stop any running WildFly, start a clean WildFly 41, and run the CLI script from a second terminal in the repository root. `--resolve-parameter-values` is required so `${env.*}` references are expanded:
   ```powershell
   # Terminal 1 (use JDK 17+; JDK 25 was used for verification):
   $env:JAVA_HOME = "C:\Users\<you>\.jdks\openjdk-25.0.2"
   $env:Path = "$env:JAVA_HOME\bin;$env:Path"
   C:\wildfly-41\bin\standalone.bat

   # Terminal 2 (after WildFly has started and .env is loaded):
   Get-Content .env | ForEach-Object {
     if ($_ -match '^([A-Z_]+)=(.*)$') { Set-Item -Path "Env:$($Matches[1])" -Value $Matches[2] }
   }
   C:\wildfly-41\bin\jboss-cli.bat --connect --resolve-parameter-values --file=deploy/wildfly-postgres.cli
   C:\wildfly-41\bin\jboss-cli.bat --connect --command="/subsystem=datasources/data-source=FoodTruckPostgresDS:test-connection-in-pool"
   # Expected: "outcome" => "success" and "result" => [true].
   ```

6. Deploy `target/foodtruck.war` and smoke-test the production deployment:
   ```powershell
   Copy-Item target\foodtruck.war C:\wildfly-41\standalone\deployments\foodtruck.war -Force
   # Wait for WFLYSRV0010: Deployed "foodtruck.war" (or WFLYSRV0016: Replaced deployment).
   Select-String -Path C:\wildfly-41\standalone\log\server.log -Pattern 'WFLYSRV0010|WFLYSRV0016' | Select-Object -Last 1
   curl.exe -sS -o NUL -w "%{http_code}`n" http://localhost:8080/foodtruck/menu
   # Expected: 200

   Set-Content -LiteralPath "$env:TEMP\order.json" -NoNewline -Encoding ascii -Value '{"customerName":"Alice","items":[{"itemId":1,"quantity":2},{"itemId":4,"quantity":1}]}'
   curl.exe -sS -i -X POST http://localhost:8080/foodtruck/api/orders -H "Content-Type: application/json" --data-binary "@$env:TEMP\order.json"
   # Expected: 201 Created, Location .../api/orders/P-0001, totalAmount 20.50
   curl.exe -sS -i http://localhost:8080/foodtruck/api/orders/P-0001
   # Expected: 200 application/json with pickupNumber, status and items
   docker compose exec -T postgres psql -U $env:POSTGRES_USER -d $env:POSTGRES_DB -c "SELECT id, pickup_number, customer_name, status, total_amount, version FROM orders ORDER BY id;"
   # Expected: one row for P-0001 / Alice / RECEIVED / 20.50 / version 0
   ```
   In bash, post the order with `curl -sS -i -X POST http://localhost:8080/foodtruck/api/orders -H 'Content-Type: application/json' -d '{"customerName":"Alice","items":[{"itemId":1,"quantity":2},{"itemId":4,"quantity":1}]}'`. The server log should show `PostgreSQLDialect` and `jdbc:postgresql://127.0.0.1:5432/foodtruck` with no `ERROR`/`Exception` lines.

Before exposing the application to real users, follow section 3, step 7 of `PRODUCTION_CHECKLIST.md` to rotate the demo staff passwords. `PRODUCTION_CHECKLIST.md` is the source of truth for DONE/NOT DONE statuses, exact HTTPS/`Secure`/`SameSite` steps, backup/restore steps and the production gaps that remain (HTTPS cookie flags, least-privilege database user, failed-login audit logging, scheduled backups and monitoring). The full recorded production run is in `docs/production-results.txt`. Stop PostgreSQL when finished with `docker compose stop` (the named volume keeps the data). To return to development, run `mvn clean package` (default dev H2 profile), restore a clean WildFly configuration without `FoodTruckPostgresDS`/`org.postgresql`, and redeploy the dev WAR.

## Run the tests

Run everything (unit and H2 integration tests) with `mvn clean package` or `mvn test`. The last verified dev build passed **205 tests, 0 failures, 0 errors, 0 skipped**. Test classes under `src/test/java`:

- `api.ApiExceptionMapperTest` — checks that `IllegalArgumentException`/`ValidationException` become 400 JSON, `NotFoundException` 404, `ConflictException` 409, malformed JSON 400, wrong methods 405, unknown API paths generic JSON 404, and blank messages fall back to a generic error.
- `api.KitchenResourceTest` — checks that the kitchen queue endpoint returns `OrderDto` values oldest first.
- `api.MenuResourceTest` — checks that the menu endpoint returns categories with all items, including unavailable ones.
- `api.OrderResourceTest` — checks `POST /api/orders` returns 201 with a `Location` header and rejects missing/empty/malformed input, public order lookup exposes only pickup number/status/items, and status PATCH parses the body, propagates conflicts and rejects bad ids, fields or statuses.
- `entity.OrderStatusTest` — checks every from/to status pair against `canTransitionTo` and that a null target is never allowed.
- `repository.PersistenceIntegrationTest` — boots a real H2 persistence unit to verify seed data, eager item loading, order placement, status/version progression, optimistic-lock races, seeded BCrypt hashes, kitchen queue ordering and admin edit/delete rules.
- `service.AuthServiceTest` — checks valid, wrong, unknown, blank and null credential cases with a generic failure result.
- `service.CartServiceTest` — checks DB prices and totals, quantity 1–20 limits, combined quantity limits, unavailable item rejection, update and remove behavior.
- `service.LoginAttemptServiceTest` — checks lockout after 5 failures, 1-minute expiry, reset on success and per-username isolation.
- `service.MenuAdminServiceTest` — checks category/item validation (required fields, lengths, unique category name, price bounds and at most 2 decimals), availability toggling, delete-unused and disable-used behavior.
- `service.MenuServiceTest` — checks the public menu service delegates to the ordered category query.
- `service.OrderReadyNotifierTest` — checks that the observer logs exactly one READY notification and runs `AFTER_SUCCESS`.
- `service.OrderServiceTest` — checks empty-cart/unavailable-item rejection, server-computed totals and snapshots, pickup-number assignment, name validation, stale/illegal transitions, optimistic-lock conversion and that the READY event fires only on success.
- `service.PasswordHasherTest` — checks BCrypt `$2a$12$` hashes, cost and salts, correct/wrong passwords, null/empty and over-72-byte rejection, and malformed or legacy hash rejection.
- `service.PickupNumberGeneratorTest` — checks counter seeding from existing pickup numbers and distinct numbers under concurrency.
- `web.AdminCategoryServletTest` — checks admin category create/edit form display, validation error round-trips, success redirects and messages.
- `web.AdminItemServletTest` — checks admin item form handling, validation errors, redirects and messages.
- `web.AdminServletTest` — checks the admin list POST actions for availability and delete, PRG redirects and messages.
- `web.AuthFilterTest` — checks anonymous redirects, role rules for `/kitchen`, `/admin` and API paths, 401/403 JSON, CSRF enforcement on `/cart`, `/orders`, `/kitchen`, `/admin` and `/logout`, and public paths allowed.
- `web.CartBeanTest` — checks `Cart` is annotated `@SessionScoped` and is `Serializable`.
- `web.CartServletTest` — checks the cart POST actions, Post/Redirect/Get, flash messages, malformed input handling and the injected session cart.
- `web.CartSessionIsolationTest` — checks two separate sessions keep separate carts.
- `web.ErrorServletTest` — checks generic API JSON for 404/405, generic HTML for pages, that a 500 exception message is not exposed, and that direct `/error` access is 404.
- `web.HomeServletTest` — checks the home servlet forwards to the home view.
- `web.KitchenOrderViewTest` — checks the kitchen view model exposes only legal action buttons for each status.
- `web.KitchenServletTest` — checks the kitchen dashboard GET and POST, version/CSRF handling, success/conflict flash messages and PRG.
- `web.LoginServletTest` — checks login GET creates a CSRF token, logged-in users are redirected to `/kitchen`, invalid CSRF is rejected, wrong passwords return the generic error, successful login invalidates/rotates the session and stores role/CSRF, and a locked username gets 429 without checking the password.
- `web.LogoutServletTest` — checks GET is 405 and POST invalidates the session and redirects.
- `web.MenuImagesTest` — checks item-name slug conversion, seeded photo resolution, placeholder fallback and `ServletContext` lookup.
- `web.MenuServletTest` — checks the menu servlet loads categories and creates a CSRF token for the session.
- `web.OrderConfirmationServletTest` — checks the confirmation page uses the public order view and handles unknown numbers.
- `web.OrderServletTest` — checks order placement uses the injected session cart (even when empty), clears the cart only on success, keeps it with an error flash on failure, redirects to confirmation or back to cart, and GET `/orders` redirects to the status page.
- `web.OrderStatusServletTest` — checks known, unknown and blank pickup-number lookups and that only public fields are exposed.

Additional scripts: `docs/security-tests.ps1` (local curl-based security checks, result file `docs/security-results.txt`) and `docs/concurrency-proof.ps1` (two simultaneous PREPARING → READY requests; one 200, one 409, exactly one log notification).

## REST API

The API is served under `/api` by JAX-RS (`api.FoodTruckApplication`) and uses the same services as the web pages. Responses contain DTOs only, never JPA entities. Errors have the shape `{"error":"..."}` with `Content-Type: application/json`.

| Method and path | Access | Purpose | Success |
| --- | --- | --- | --- |
| `GET /api/menu` | Public | Categories with all items, prices and availability | 200 JSON |
| `POST /api/orders` | Public | Place an order from `{"customerName":"...","items":[{"itemId":1,"quantity":2}]}` | 201 + `Location: /api/orders/{pickupNumber}` |
| `GET /api/orders/{number}` | Public | Look up an order by pickup number; returns only `pickupNumber`, `status` and `items` | 200 JSON; 404 if unknown |
| `PATCH /api/orders/{id}/status` | `KITCHEN` only | Change status with `{"status":"READY","version":2}` | 200 `OrderDto`; 409 for stale version or illegal transition; 404 if unknown |
| `GET /api/kitchen/queue` | `KITCHEN` only | Active orders (`RECEIVED`, `PREPARING`, `READY`) oldest first | 200 JSON |

Error codes: 400 for validation, bad ids/statuses or malformed JSON; 401 for missing staff login; 403 for wrong role; 404 for unknown order/path; 405 for wrong method; 409 for illegal transition or stale version. Full request/response examples and every error case are in `docs/api.md` and `docs/api.http`.

## Security testing summary

Security testing was performed against the local deployment at `http://localhost:8080/foodtruck` with `docs/security-tests.ps1` (curl checks targeting only the local app) and manual browser checks; the checklist for testing the same app from Kali with Burp/ZAP/sqlmap/curl is in `AGENTS.md` and `docs/security-urls.md`. The final automated run passed **35 checks, 0 failed** (`docs/security-results.txt`).

What was tested: authentication bypass on `/kitchen`, `/admin` and protected API paths; IDOR/pickup-number enumeration and public-field privacy; SQL injection probes; stored/reflected XSS probes; CSRF on cart, checkout, kitchen, admin and logout; brute-force lockout; session fixation; and clean error pages without stack traces. The first run passed 30 and failed 5; the fixes were:

- **Public lookup privacy:** `GET /api/orders/{number}` returns only `pickupNumber`, `status` and `items`; public status/confirmation pages omit `customerName`, total and internal order id.
- **Cart and checkout CSRF:** `AuthFilter` checks `csrfToken` on state-changing `POST /cart` and `POST /orders`, and hidden tokens were added to the menu, cart and checkout forms.
- **Logout method:** logout is POST-only with CSRF; `GET /logout` returns 405 and changes nothing.
- **Login throttling:** `LoginAttemptService` locks a username for 1 minute after 5 failed logins; further attempts return 429 with `Retry-After: 60` and a generic message, and a successful login resets the counter.
- **Central error pages and JSON mappers:** `ErrorServlet`, `web.xml` error mappings and JAX-RS exception mappers return generic messages only, while details are logged server-side.

The current security design and its limits are summarized in `docs/security.md`, with the full details in `docs/security-details.md`.

## Screenshots

UI screenshots are in `docs/screenshots/` (captured from the clean development deployment):

- `home.jpg` — home page
- `menu.jpg` — public menu with categories, photos, prices, availability and add-to-cart forms only for available items
- `cart.jpg` — session cart with quantities, update/remove forms and total
- `order-confirmation.jpg` — order confirmation with pickup number
- `order-status.jpg` — public order status lookup and result
- `login.jpg` — staff login page
- `kitchen.jpg` — kitchen dashboard with active orders oldest first and legal action buttons
- `admin.jpg` — admin menu management page

## Menu photos and licences

Menu item photos are stored locally in `src/main/webapp/static/images/menu/` (8 JPEGs, resized/cropped to 800x600) with a `placeholder.svg` fallback for missing or newly created items; nothing is hot-linked. Each photo is a free-licence image: public domain or Creative Commons Attribution/Attribution-ShareAlike from Wikimedia Commons, or Pexels License from Pexels, with any attribution requirements noted. Source page URLs, photographers/authors, licences, download date and the resized-file notes are recorded in `docs/IMAGE_CREDITS.md`.

## Known limitations

- **Sequential public pickup numbers:** pickup numbers are sequential (`P-0001`, `P-0002`, ...) and public lookup needs only the number, so someone can enumerate orders. Public lookup and pages return only status, pickup number and item snapshots (no customer name, total or internal id), but the order list can still be enumerated. There is no per-order secret lookup token or rate limiting on public lookups.
- **Login lockout can lock out a real account:** lockout is tracked in memory per username for 1 minute after 5 failures and is not persisted or shared across cluster nodes. Anyone can deliberately lock `chef` or `admin` for a minute, and lockout resets if WildFly restarts. There is no IP-based throttling or CAPTCHA.
- **No real payment or email:** placing an order takes no payment details and no payment gateway is integrated. No customer email/SMS is sent; the READY notification is an `AFTER_SUCCESS` CDI event that writes one server-log line via `OrderReadyNotifier`. There is no customer account or order history.
- **HTTP-only demo:** the app is verified over plain HTTP on `127.0.0.1:8080`; the session cookie is `HttpOnly` but not `Secure`/`SameSite`. Demo accounts use published passwords in the seeded database and are not disabled or rotated by the repository. Exact steps to enable HTTPS, `Secure` and `SameSite` cookies (NOT DONE / not yet verified in the delivered app) and the tested production staff password-rotation procedure are in `PRODUCTION_CHECKLIST.md`.
- **Kitchen page for ADMIN:** the current filter allows `ADMIN` to open `/kitchen` (though not the KITCHEN-only API endpoints).
- **Error-page and API details:** some container/in-container error responses outside the mapped paths may still vary; mapped error pages and API mappers return generic messages only.
- **Development database resets:** the dev profile uses H2 `create-drop` with seed `import.sql`, so data resets on each deployment. The prod profile uses PostgreSQL with `validate` and explicit SQL scripts.
- **Admin delete behavior:** menu items referenced by past orders are never deleted; deleting a used item disables it instead, and existing orders keep their snapshotted names/prices.

## Documentation map

- `docs/api.md` and `docs/api.http` — REST API reference and runnable request examples.
- `docs/erd.md` — Mermaid entity-relationship diagram from the real entities/schema.
- `docs/security.md` — one-page summary: where each security control lives and its limits.
- `docs/security-details.md` — full detailed version of the security overview with every check explained.
- `docs/design-note.md` — original problem, users, user stories, ER diagrams and risks.
- `docs/sql-log.txt` — real Hibernate SQL and bind-parameter log lines (R4 evidence) from the dev WildFly.
- `PRODUCTION_CHECKLIST.md` and `docs/production-results.txt` — PostgreSQL production setup status, tested staff password rotation, exact HTTPS/`Secure`/`SameSite` steps and the verified production run.
- `docs/security-urls.md`, `docs/security-results.txt`, `docs/concurrency-proof.ps1` — security/concurrency test details.
- `AI_USAGE.md` — AI usage log reviewed by the student, with one row per AI-assisted step.
- `PROGRESS.md` — full step-by-step history and verified test results.

