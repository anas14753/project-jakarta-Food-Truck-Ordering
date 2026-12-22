# Security Details (full version)

> This is the full, detailed version of [docs/security.md](security.md), kept here so no detail is lost. The one-page summary with the check table and known limits is in `docs/security.md`.

This document maps each security check to its real implementation and records the known limits. The app has no Jakarta Security realm or container-managed login; authentication, role checks and CSRF are handled by the application's servlet filter and services described below. The final local security script (`docs/security-tests.ps1`) passed **35 checks, 0 failed** in `docs/security-results.txt`; the Maven suite passed **205 tests** with 0 failures/errors/skipped.

## 1. Authentication

Where it happens:

- **Credential check:** `service/AuthService.authenticate(username, password)` looks up the user by trimmed username through `UserRepository.findByUsername` and verifies the password with `PasswordHasher.matches`. Blank username/password, unknown username and wrong password all return `null`, so `LoginServlet` shows the same generic `Invalid username or password.` message and does not reveal whether the username exists.
- **Password hashing:** `service/PasswordHasher` uses BCrypt (`org.mindrot:jbcrypt:0.4`) with cost `12`, a fresh random salt per password and standard `$2a$12$` 60-character hashes. Passwords over BCrypt's 72-byte limit are rejected; `matches` returns `false` for null/blank/malformed or legacy (for example PBKDF2) stored values instead of throwing or accepting them. Seeded staff hashes are in `src/main/resources/import.sql` and `db/prod/seed.sql`.
- **Login endpoint:** `LoginServlet.doPost` validates the session `csrfToken` first, checks `LoginAttemptService.isLocked(username)`, then calls `AuthService.authenticate`. On success it resets failed attempts, invalidates the old session, creates a new session, stores `currentUserId`, `currentUsername`, `currentRole` and a new CSRF token, and redirects to `/kitchen`.
- **Brute-force throttling:** `service/LoginAttemptService` (`@ApplicationScoped`, in-memory `ConcurrentHashMap`) tracks failures per trimmed/lowercased username, including unknown usernames. After `AppConstants.MAX_FAILED_LOGIN_ATTEMPTS = 5`, that username is locked for `AppConstants.LOGIN_LOCK_SECONDS = 60` seconds; `LoginServlet` returns HTTP `429` with `Retry-After: 60` and the generic lockout message, and a successful login resets the counter.

## 2. Authorization

Where it happens:

- **Central filter:** `web/AuthFilter` (`@WebFilter("/*")`) is the single authorization gate. It inspects the container-normalized path (after stripping the context path) and the HTTP method, and returns immediately on any failure.
- **Page rules:** `/kitchen/*` requires `KITCHEN` or `ADMIN`; `/admin/*` requires `ADMIN`; `/logout` requires an authenticated session. Anonymous page requests are redirected to `/login`; a logged-in user without the required role gets HTTP `403`.
- **API rules:** `/api/kitchen/*` and `PATCH /api/orders/{id}/status` require `KITCHEN`; `/api/admin/*` requires `ADMIN`. Anonymous API requests get `401` JSON (`{"error":"Authentication required."}`); wrong-role API requests get `403` JSON (`{"error":"Insufficient role."}`), both written by `web/JsonErrorWriter`.
- **Public paths:** `/`, `/home`, `/menu`, `/cart`, `/orders`, `GET /api/menu`, `POST /api/orders` and `GET /api/orders/{number}` are public. `/cart` and `/orders` are public for reads but their state-changing POSTs still require a valid CSRF token (see below).
- **Role checks use `AuthSession.hasAnyRole`**, which compares the session `currentRole` attribute against the allowed `Role` enum names. The filter never trusts a hidden form field or request parameter for the role.

Note: the current filter lets `ADMIN` open the `/kitchen` HTML page (the page rule allows `KITCHEN` or `ADMIN`), but `ADMIN` is rejected with `403` from the KITCHEN-only API endpoints. This is a known design point, not an oversight in the code.

## 3. CSRF

Where it happens:

- **Token creation:** `web/AuthSession.csrfToken(request, create)` stores a random `UUID` string in the session under `csrfToken` and echoes it as a hidden form field. `MenuServlet` and `CartServlet` create the token for the session when rendering public forms.
- **Token validation:** `AuthSession.isValidCsrf(request)` reads the `csrfToken` form parameter and compares it to the session token with `MessageDigest.isEqual` (constant-time). A missing or blank token is invalid.
- **Enforcement:** `AuthFilter` runs the CSRF check for every state-changing method (`POST`, `PUT`, `PATCH`, `DELETE`) on `/kitchen`, `/admin`, `/logout`, `/cart` and `/orders`. A missing/invalid token returns `403` with `Invalid or missing CSRF token.` and no state change. `LoginServlet.doPost` also checks the token before authenticating.
- **Logout:** `LogoutServlet.doGet` returns `405` and does not touch the session; only `POST /logout` (which `AuthFilter` guards with the token) invalidates the session.
- **API:** the REST endpoints do **not** require a CSRF form token or header; they use the `JSESSIONID` session cookie as the credential. `AuthFilter.kitchenPatchOrderStatusPassesWithoutCsrfCheck` confirms a KITCHEN `PATCH` passes without a CSRF check.

## 4. Session handling and fixation

Where it happens:

- **Session rotation on login:** `LoginServlet.doPost` invalidates any existing session (`oldSession.invalidate()`) and then creates a brand-new session (`request.getSession(true)`), so a session id fixed before login cannot be reused after login.
- **Session attributes:** `currentUserId`, `currentUsername`, `currentRole` and `csrfToken` are stored server-side in `HttpSession` (`web/AuthSession` constants). No role or username is placed in a cookie.
- **Logout:** `LogoutServlet.doPost` invalidates the session and redirects to `/login?loggedOut=1`.
- **Cookie-only tracking:** `web.xml` sets `<tracking-mode>COOKIE</tracking-mode>`, so URL rewriting (`;jsessionid=`) is not used.
- **Cart isolation:** `service/Cart` is a `@SessionScoped` CDI bean, so two browsers get separate cart instances (verified by `CartSessionIsolationTest` and a live two-cookie-jar check).

## 5. Cookies

Where it happens:

- **`JSESSIONID`:** the session cookie name is the container default. `web.xml` sets `<cookie-config><http-only>true</http-only></cookie-config>`, so the cookie is `HttpOnly` and not readable by JavaScript.
- **Path:** the cookie is scoped to the `/foodtruck` context path.
- **Known limit:** the cookie is **not** `Secure` and has no explicit `SameSite` attribute because the demo runs over plain HTTP on `127.0.0.1:8080`. Under HTTPS these would be added; this is tracked as a production gap in `PRODUCTION_CHECKLIST.md`.

## 6. Output escaping (XSS)

Where it happens:

- **JSTL escaping:** every untrusted value rendered in a JSP uses `<c:out value="${...}"/>` or `fn:escapeXml`, so HTML/JavaScript metacharacters are encoded. There are no scriptlets in any JSP.
- **Public order pages:** `GET /api/orders/{number}` and the public status/confirmation pages return only `pickupNumber`, `status` and item snapshots (`PublicOrderDto` / `PublicOrderView`); they never render `customerName`, the internal `id`, `version` or `totalAmount`. A stored `<script>` payload in `customerName` is therefore escaped on the kitchen dashboard and omitted entirely from public pages.
- **JSON API:** responses are DTOs serialized by JSON-B with `Content-Type: application/json`; the API never echoes raw request input into an HTML context.
- **Known limit:** there is no `Content-Security-Policy` or `X-Content-Type-Options` response header set by the application. This is a defense-in-depth gap, not an active vulnerability, because output escaping already neutralizes the tested payloads.

## 7. SQL injection

Where it happens:

- **JPQL/named parameters:** all database access goes through JPA repositories using JPQL with named parameters (`setParameter`); no request value is concatenated into a JPQL or SQL string.
- **Pickup-number pattern:** pickup numbers are validated by `OrderService.normalizePickupNumber` against a strict pattern before lookup, and order ids are parsed as `Long` in `OrderResource.parseOrderId`.
- **Result:** quote/boolean/time-delay probes on the status lookup, public order API and login form are treated as literal invalid values (normal 404/400 or a clean "not found"), with no SQL/H2/Hibernate errors and no extra rows returned.

## 8. Error pages and information leakage

Where it happens:

- **Container error mapping:** `web.xml` maps `400`, `401`, `403`, `404`, `405`, `500` and `java.lang.Throwable` to `/error`, handled by `web/ErrorServlet`.
- **Generic messages only:** `ErrorServlet` resolves the status and returns a fixed generic message (`Bad request.`, `Authentication required.`, `Access denied.`, `Not found.`, `Method not allowed.`, `Conflict.`, `Something went wrong.`, `Request failed.`). It never returns an exception message, stack trace, class/package name, SQL/H2/Hibernate message, filesystem path or server version.
- **API vs HTML:** `/api/*` error paths get a JSON body `{"error":"..."}` via `JsonErrorWriter`; web pages get the generic `WEB-INF/views/error.jsp` (which uses `session="false"` so no session cookie is created on an error page).
- **Server-side logging:** exception details are written only to the WildFly server log via `java.util.logging.Logger` (`ErrorServlet`), never to the client.
- **JAX-RS mappers:** `api.ApiJaxrsNotFoundExceptionMapper` (404 JSON `{"error":"Not found."}`) and `api.ApiJaxrsNotAllowedExceptionMapper` (405 JSON `{"error":"Method not allowed."}`) replace RESTEasy's empty container responses for unknown API paths and wrong methods. Other mappers (`ApiIllegalArgumentExceptionMapper`, `ApiValidationExceptionMapper`, `ApiConflictExceptionMapper`, `ApiNotFoundExceptionMapper`, `ApiBadRequestExceptionMapper`, `ApiProcessingExceptionMapper`) map service exceptions to 400/404/409 JSON.
- **Direct `/WEB-INF/` access:** protected JSPs under `WEB-INF/views/` are not directly reachable (the container returns 404), verified by `AUTH-05` in `docs/security-results.txt`.

## 9. Known limits

- **Sequential public pickup numbers:** pickup numbers are sequential (`P-0001`, `P-0002`, ...) and public lookup needs only the number, so someone can enumerate orders. Public lookup and pages return only status, pickup number and item snapshots (no customer name, total or internal id), but the order list can still be enumerated. There is no per-order secret lookup token and no rate limiting on public lookups.
- **Login lockout can lock out a real account:** lockout is tracked in memory per username for 1 minute after 5 failures and is not persisted or shared across cluster nodes. Anyone can deliberately lock `chef` or `admin` for a minute, and lockout resets if WildFly restarts. There is no IP-based throttling or CAPTCHA.
- **No real payment or email:** placing an order takes no payment details and no payment gateway is integrated. No customer email/SMS is sent; the READY notification is an `AFTER_SUCCESS` CDI event that writes one server-log line via `OrderReadyNotifier`. There is no customer account or order history.
- **HTTP-only demo:** the app is verified over plain HTTP on `127.0.0.1:8080`; the session cookie is `HttpOnly` but not `Secure`/`SameSite` because HTTPS is not configured. Demo accounts use published passwords and are not disabled or rotated. Production gaps are tracked in `PRODUCTION_CHECKLIST.md`.
- **Kitchen page for ADMIN:** the current filter allows `ADMIN` to open `/kitchen` (though not the KITCHEN-only API endpoints).
- **No CSP / nosniff headers:** the application does not set `Content-Security-Policy` or `X-Content-Type-Options` response headers; output escaping is the primary XSS defense.
- **In-memory state:** `LoginAttemptService` and `PickupNumberGenerator` are single-node in-memory state; a cluster would need shared/persistent state for lockout and pickup-number uniqueness.
- **Development database resets:** the dev profile uses H2 `create-drop` with seed `import.sql`, so data resets on each deployment. The prod profile uses PostgreSQL with `validate` and explicit SQL scripts.
