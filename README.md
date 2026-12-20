# Food Truck Ordering (Jakarta EE)

A Maven WAR application for a food truck: customers browse the menu, order ahead from a session cart, and check order status by pickup number; staff use a protected kitchen dashboard and admins manage the menu. Built with Jakarta Servlets, JSP/JSTL, CDI, EJB, JPA (H2) and JAX-RS, targeting WildFly 41.

- Local URL: `http://localhost:8080/foodtruck`
- Demo staff accounts: `chef` / `kitchen123` (`KITCHEN`) and `admin` / `admin123` (`ADMIN`)
- API examples: `docs/api.http`
- Security test URLs and fields: `docs/security-urls.md`

## Security testing

Security testing was performed against the local deployment at `http://localhost:8080/foodtruck` with `docs/security-tests.ps1` (curl-based local checks, also targeting the same app from Kali via Burp/ZAP) and manual browser checks. The final automated run is saved in `docs/security-results.txt`.

### What was tested

- **Authentication and authorization:** anonymous access to `/kitchen`, `/admin`, `/api/kitchen/queue` and `PATCH /api/orders/{id}/status` is rejected; KITCHEN is blocked from `/admin`; ADMIN is blocked from KITCHEN-only API operations; direct `/WEB-INF/` JSP access is 404.
- **IDOR and pickup-number lookup:** unknown pickup numbers return 404; public lookup returns no secrets, customer name or internal order id; unauthenticated status PATCH is rejected.
- **XSS:** a stored `<script>` payload in `customerName` is escaped on the kitchen dashboard and never rendered raw on public status/confirmation pages (which omit the customer name entirely).
- **CSRF:** state-changing POSTs without `csrfToken` are rejected on `/cart`, `/orders`, `/kitchen` and admin actions; `GET /logout` is rejected.
- **Session fixation:** login issues a new `JSESSIONID`; the old session ID is rejected; the new session reaches `/kitchen`.
- **Error handling and stack traces:** unknown pages/APIs, malformed JSON, invalid ids and wrong methods return clean 4xx responses without stack traces or server details.
- **SQL injection:** quote/boolean probes on the status lookup, public order API and login form are treated as literal values with no SQL errors or data leaks.
- **Brute force / lockout:** five wrong passwords are rejected; the 6th attempt for that username is throttled with HTTP 429.
- **Manual browser checks:** complete order flow, logout, XSS probes and login lockout behavior.

### Results

- Final automated run: **35 passed, 0 failed** (35 checks total). Full output: `docs/security-results.txt`.
- Maven test suite: **192 tests, 0 failures, 0 errors** (`mvn clean package`).
- Manual browser checks passed.

### Fixes made after the first security run

The first run passed 30 checks and failed 5; these were fixed and retested:

- **Public lookup privacy:** `GET /api/orders/{number}` now returns only `pickupNumber`, `status` and `items`; public status/confirmation pages likewise omit `customerName`, total and internal id.
- **Cart and checkout CSRF:** `AuthFilter` now checks `csrfToken` on state-changing `POST /cart` and `POST /orders`; hidden tokens were added to the menu, cart and checkout forms.
- **Logout method:** logout is POST-only with CSRF; `GET /logout` returns `405` and changes nothing.
- **Login throttling:** `LoginAttemptService` locks a username for 1 minute after 5 failed logins; further attempts return `429` with `Retry-After: 60` and a generic message; a successful login resets the counter.

### Known limits

- Pickup numbers are sequential and public (for example `P-0001`, `P-0002`, ...). The public lookup returns only status, pickup number and items, with no customer name or internal id, but sequential numbers still allow enumeration of orders.
- The login lockout is per username and lasts one minute, so an attacker can deliberately lock a real account for one minute by making 5 failed login attempts.
