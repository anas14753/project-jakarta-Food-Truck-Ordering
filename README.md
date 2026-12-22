# Food Truck Ordering (Jakarta EE)

Food Truck Ordering is a Jakarta EE 11 web application where customers browse a food truck menu and order ahead from a session cart without creating an account. Customers add available items in quantities of 1 to 20, place an order, receive the next pickup number (for example `P-0001`), and can check the order's status and items on public confirmation and status pages. Kitchen staff (`KITCHEN` role) log in to a `/kitchen` dashboard that lists active orders oldest first and lets them move each order only along `RECEIVED -> PREPARING -> READY -> COLLECTED` (or cancel it only while `RECEIVED`). Admins (`ADMIN` role) log in to `/admin` to create and edit categories and menu items, change prices and toggle availability, while old orders keep the item names and prices snapshotted when they were placed. The same service layer backs both the JSP pages and a JSON REST API under `/api`, and optimistic locking plus a single transition rule in `OrderService` prevent two kitchen screens from both moving an order to the same next status or sending duplicate READY notifications.

- Local URL: `http://localhost:8080/foodtruck`
- Demo staff accounts: `chef` / `kitchen123` (`KITCHEN`) and `admin` / `admin123` (`ADMIN`). There are no customer accounts.
- API request examples: `docs/api.http` · API reference: `docs/api.md`
- ER diagram: `docs/erd.md` · Security overview: `docs/security.md` · Security details: `docs/security-details.md`

## Roles and permissions

| Role | How to log in | Permitted |
| --- | --- | --- |
| Anonymous customer | No login | View `/`, `/menu`; change the session cart on `/cart`; place an order with `POST /orders` and view `/orders/confirmation` and `/orders/status` by pickup number; call `GET /api/menu`, `POST /api/orders` and `GET /api/orders/{number}`. |
| `KITCHEN` | `chef` / `kitchen123` | View `/kitchen` and submit legal status changes; call `GET /api/kitchen/queue` and `PATCH /api/orders/{id}/status`. Blocked with 403 from `/admin` and `/api/admin/*`. |
| `ADMIN` | `admin` / `admin123` | View `/admin` and manage categories and menu items. The current filter also lets `ADMIN` open the `/kitchen` HTML page, but `ADMIN` is rejected with 403 JSON from the KITCHEN-only API endpoints (`/api/kitchen/queue` and `PATCH /api/orders/{id}/status`). |

Authorization lives in one central servlet filter (`web/AuthFilter`); hidden buttons are only presentation. All state-changing HTML forms require the session `csrfToken`; the REST API uses the staff `JSESSIONID` session cookie without a CSRF form token. Details and known limits are in `docs/security.md`; the full detail version is in `docs/security-details.md`.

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

The `prod` Maven profile targets PostgreSQL through the JNDI datasource `java:jboss/datasources/FoodTruckPostgresDS` with `hibernate.hbm2ddl.auto=validate` and `hibernate.show_sql=false`. The schema is owned by `db/prod/schema.sql` and demo seed data by `db/prod/seed.sql`.

1. Copy `.env.example` to `.env` and set `POSTGRES_DB`, `POSTGRES_USER` and `POSTGRES_PASSWORD`. `.env` is gitignored; never commit real credentials.
2. Start PostgreSQL 16.4 (published on `127.0.0.1:5432` only):
   ```bash
   docker compose up -d
   ```
3. Apply the schema and seed (after the container is healthy):
   ```bash
   docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" < db/prod/schema.sql
   docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" < db/prod/seed.sql
   ```
4. Build the production WAR: `mvn clean package -Pprod`.
5. Download the PostgreSQL JDBC driver (`postgresql-42.7.4.jar`), set `POSTGRES_JDBC_JAR`, `DB_URL`, `DB_USER`, `DB_PASSWORD`, and run `deploy/wildfly-postgres.cli` through WildFly's `jboss-cli` with `--resolve-parameter-values` on a clean WildFly 41 installation.
6. Deploy `target/foodtruck.war` and verify the health of the datasource and pages.

`PRODUCTION_CHECKLIST.md` contains the exact verified commands, backup/restore steps and the production gaps that remain (HTTPS/`Secure`/`SameSite`, changing the demo accounts, least-privilege database user, failed-login audit logging, scheduled backups and monitoring). The full recorded run is in `docs/production-results.txt`.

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
- **HTTP-only demo:** the app is verified over plain HTTP on `127.0.0.1:8080`; the session cookie is `HttpOnly` but not `Secure`/`SameSite` because HTTPS is not configured. Demo accounts use published passwords and are not disabled or rotated. Production gaps are tracked in `PRODUCTION_CHECKLIST.md`.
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
- `PRODUCTION_CHECKLIST.md` and `docs/production-results.txt` — PostgreSQL production setup status and verified run.
- `docs/security-urls.md`, `docs/security-results.txt`, `docs/concurrency-proof.ps1` — security/concurrency test details.
- `AI_USAGE.md` — AI usage log reviewed by the student, with one row per AI-assisted step.
- `PROGRESS.md` — full step-by-step history and verified test results.

