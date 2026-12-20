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

### Step 10b: security test from Kali

**Scope and safety:** Only test our own Food Truck app running on this Windows host. Do not scan the LAN, other machines or the internet. Keep tests small (no denial-of-service, no destructive admin changes on data you need). The student runs Burp, ZAP, sqlmap and curl from Kali and reports the request, response and result to the AI. The AI must **not** run any attack tool itself.

Set the target once in the Kali terminal (replace `192.168.56.1` with your Windows host-only or LAN IP):

```bash
TARGET=http://192.168.56.1:8080/foodtruck
```

`localhost` in Kali means the Kali VM itself, not the Windows host.

#### Start WildFly so Kali can reach it

1. **Choose the VM network.**
   - **Host-only (recommended):** Set the Kali VM adapter to Host-only (VirtualBox Host-Only or VMware Host-only). Both machines are on an isolated virtual network. Find the Windows adapter address with `ipconfig` (for example `192.168.56.1`) and the Kali address with `ip -4 addr` (for example `192.168.56.101`). This keeps testing off the real network.
   - **Bridged (alternative):** The VM gets an address on the same LAN as Windows. Find the Windows LAN IPv4 address with `ipconfig`. Use only a trusted private network, and still limit the firewall rule to the Kali VM IP. Do not use public Wi-Fi.
   - Default NAT normally cannot be reached from Kali; switch the adapter to Host-only or Bridged instead of adding port forwards.
2. **Stop WildFly if it is already running** (Ctrl+C in its console). It binds to `127.0.0.1` by default, which Kali cannot reach. Start it from a Windows terminal bound to a reachable address:
   ```powershell
   C:\wildfly-41\bin\standalone.bat -b 0.0.0.0
   ```
   Or bind only the Windows host-only IP, which is tighter:
   ```powershell
   C:\wildfly-41\bin\standalone.bat -b 192.168.56.1
   ```
   Do not pass `-bmanagement`; the management interface (9990) should stay on loopback. Wait for `WFLYSRV0010: Deployed "foodtruck.war"` (or `WFLYSRV0016: Replaced deployment`) and make sure `C:\wildfly-41\standalone\deployments\foodtruck.war` is the current build. Check from Windows with `curl.exe -i http://localhost:8080/foodtruck/api/menu` and then from Kali with `curl -i http://192.168.56.1:8080/foodtruck/api/menu`; both must return HTTP 200.
3. **Open port 8080 only for the Kali IP.** In Windows PowerShell **as Administrator**, check the network profile and create a narrow inbound rule:
   ```powershell
   Get-NetConnectionProfile | Format-Table Name,InterfaceAlias,NetworkCategory
   New-NetFirewallRule -DisplayName "FoodTruck-Kali-8080" `
     -Direction Inbound -Action Allow -Protocol TCP `
     -LocalPort 8080 -RemoteAddress 192.168.56.101 -Profile Private
   ```
   Replace `192.168.56.101` with the Kali VM IP. If the host-only network is marked Public, change that network to Private (or use `-Profile Any` only while the rule is still restricted to the Kali IP). Never open 8080 to `Any` remote address. Check the rule:
   ```powershell
   Get-NetFirewallRule -DisplayName "FoodTruck-Kali-8080" | Get-NetFirewallAddressFilter
   ```
   From Kali, `curl -i "$TARGET/api/menu"` must now return 200. If Windows works but Kali times out, check: WildFly was started with `-b`, the Windows IP is correct, the VM is really Host-only/Bridged, and the firewall rule matches the Kali IP and network profile.
4. **Remove the rule and close the exposure when finished.** In Windows PowerShell **as Administrator**:
   ```powershell
   Remove-NetFirewallRule -DisplayName "FoodTruck-Kali-8080"
   Get-NetFirewallRule -DisplayName "FoodTruck-Kali-8080" -ErrorAction SilentlyContinue
   ```
   The second command must print nothing. Stop WildFly with Ctrl+C and restart it normally without `-b` so it listens on `127.0.0.1` again. If you used Bridged, switch the VM back to NAT or Host-only.
5. **Use Burp/ZAP on Kali.** Configure the browser or manual requests to target `http://192.168.56.1:8080/foodtruck` (not localhost). Burp/ZAP listen on Kali loopback; set scope to only the Windows host IP and port 8080. A simple curl login helper for staff sessions:
   ```bash
   JAR=/tmp/chef.cookies
   PAGE=$(curl -sS -c "$JAR" "$TARGET/login")
   CSRF=$(printf '%s' "$PAGE" | grep -o 'name="csrfToken" value="[^"]*"' | head -n 1 | sed 's/.*value="//;s/"$//')
   curl -sS -i -b "$JAR" -c "$JAR" -X POST "$TARGET/login" \
     --data-urlencode "username=chef" --data-urlencode "password=kitchen123" \
     --data-urlencode "csrfToken=$CSRF"
   ```
   Use `admin` / `admin123` for an ADMIN session. API requests need only `-b "$JAR"`; page POSTs also need the current `csrfToken` form field.

#### Security checklist

For each item, record PASS or FAIL with the exact request and response. Stop and fix failures before moving on.

1. **Authentication bypass on `/kitchen`, `/admin` and protected API paths**
   - **How to test from Kali:** With curl first: `curl -i "$TARGET/kitchen"`, `curl -i "$TARGET/admin"`, `curl -i "$TARGET/api/kitchen/queue"`, and `curl -i -X PATCH "$TARGET/api/orders/1/status" -H 'Content-Type: application/json' -d '{"status":"READY","version":0}'`. Expect 302 to `/login` for the two pages and 401 JSON for both API calls. Also try `"$TARGET/WEB-INF/views/kitchen.jsp"` (must be 404). In Burp Repeater/Intruder or ZAP (manual request / Access Control Testing), replay requests after dropping the cookie, after logout, with a fake `JSESSIONID`, with path variants such as `/foodtruck/kitchen/`, `/foodtruck//kitchen`, `/foodtruck/kitchen;jsessionid=x`, and after changing your role parameters. Log in as `chef` and confirm `/admin` and `/admin/categories/new` return 403, while `/api/kitchen/queue` returns 200. Log in as `admin` and confirm `/api/kitchen/queue` and the status PATCH return 403. (The current design lets ADMIN view the `/kitchen` page itself; if the exam policy says only KITCHEN may do that, treat ADMIN getting `/kitchen` as a finding too.)
   - **Pass looks like:** Every anonymous page request redirects to `/login`; every anonymous or forbidden API request returns 401/403 JSON; no protected HTML, queue data or order data appears; KITCHEN cannot enter `/admin`; ADMIN cannot call the KITCHEN-only API; a logged-out or forged session gains nothing; no path trick bypasses the filter; direct `/WEB-INF/` access is 404.
   - **If it fails, fix:** Enforce the role matrix in one central filter or container security constraint and return immediately after redirect/error; use the container-normalized servlet path (not raw URI tricks) and cover all dispatcher types; deny by default and explicitly allow public paths; remove any role allowed by mistake; invalidate the session on logout; never rely on hidden buttons for authorization.

2. **IDOR on pickup numbers**
   - **How to test from Kali:** Pickup numbers are sequential (`P-0001`, ...). Enumerate with curl:
     ```bash
     for n in $(seq 1 25); do
       num=$(printf 'P-%04d' "$n")
       code=$(curl -sS -o "/tmp/order-$num.json" -w '%{http_code}' "$TARGET/api/orders/$num")
       printf '%s %s %s\n' "$num" "$code" "$(head -c 300 "/tmp/order-$num.json")"
     done
     ```
     Do the same for `"$TARGET/orders/status?number=$num"` and `"$TARGET/orders/confirmation?number=$num"`. In Burp Intruder (Sniper on the pickup number) or ZAP Fuzzer, run numbers 1..N and compare status, length and fields. Check whether a guessed number reveals another customer's name, internal `id`, items, or anything beyond the public status. Try `PATCH` to `/api/orders/<number>/status` and `/api/orders/1/status` without a KITCHEN session (must be 401/403/400, never a change).
   - **Pass looks like:** Public lookup by pickup number is read-only and returns only the fields the project intentionally shows (`pickupNumber`, `status`, item names/quantities/prices, total, and name entered at checkout). It never reveals password hashes, session IDs, other customers' lists, admin/kitchen functions, or a way to change an order. Unknown numbers return 404 JSON or a clean page message. **Privacy note:** sequential numbers and `customerName` mean another person can guess orders; if the strict requirement is “one customer cannot read another's order,” this is a finding, not a pass.
   - **If it fails, fix:** Separate public status lookup from internal ids: return a DTO with only needed fields and remove `customerName`/internal `id` from public responses when privacy requires it. Add an unguessable random lookup token/code (or customer login with an ownership check in the service) and validate it with the order; add lookup rate limiting. Never authorize by pickup number alone for a modification; keep `changeStatus` behind KITCHEN authentication and version checks.

3. **SQL injection**
   - **How to test from Kali:** Use Burp Repeater on every user-controlled parameter and path segment: `number` on `/orders/status` and `/api/orders/{number}`, login `username`, admin category/item fields, and numeric `id` parameters. Send quotes and boolean/time payloads such as `'`, `P-0001' OR '1'='1`, `P-0001'; SELECT 1--`, and a short time-delay payload; compare with the normal response and time. ZAP Active Scan on this target also checks SQLi at low strength. For sqlmap (only this target):
     ```bash
     sqlmap -u "$TARGET/api/orders/P-0001*" --batch --level=1 --risk=1
     sqlmap -u "$TARGET/orders/status?number=P-0001" --batch --level=1 --risk=1
     ```
     For `POST /login`, capture a valid CSRF token and session cookie in Burp, save the request, and run sqlmap on that saved request file (`-r login-request.txt`) without scanning anything else.
   - **Pass looks like:** Payloads do not produce SQL/H2/Hibernate errors, do not log in without valid credentials, do not return extra orders, and do not cause a time delay; they are treated as literal invalid pickup numbers/usernames (normal 404/400 or clean “not found”). Normal requests still work.
   - **If it fails, fix:** Use JPA/JPQL named parameters (`setParameter`) exclusively; never concatenate request values into JPQL/SQL; validate pickup numbers with a strict pattern (`^P-[0-9]+$`) and numeric ids/statuses; use a least-privilege database user; return a generic error and log details only on the server; keep automated SQLi tests in the checklist.

4. **XSS**
   - **How to test from Kali:** Reflected: in a browser through Burp/ZAP, request `"$TARGET/orders/status?number=%22%3E%3Cscript%3Ealert(1)%3C/script%3E"` and submit a wrong username containing `<script>alert(1)</script>` on `/login`; with curl, check that the response source contains `&lt;script&gt;` and no raw `<script>`. Stored: use `POST /api/orders` with a marker name such as `<img src=x onerror=alert(document.domain)>` and `"items":[{"itemId":1,"quantity":1}]`, then open `/foodtruck/kitchen` as chef, `/orders/status?number=...` and `/orders/confirmation?number=...`. As ADMIN, create or edit a category/item with payloads in name/description, then open `/menu`, `/admin`, `/cart` and kitchen. Use Burp Repeater for the requests and a browser/DevTools to confirm whether script runs; run ZAP passive scan (and Active Scan at low strength on this target) for reflection alerts. Check the API `Content-Type` is `application/json`.
   - **Pass looks like:** The payload is shown as literal text in the page source (`&lt;script&gt;` / `&lt;img`), no alert or JavaScript executes, no injected DOM element/attribute appears, and the API returns JSON with `Content-Type: application/json`. Normal pages and forms are unchanged.
   - **If it fails, fix:** Escape all untrusted values on output using JSTL `<c:out value="${...}"/>` or `fn:escapeXml` for HTML text and quoted attributes; never place raw EL in JavaScript, CSS or event handlers; validate/limit input lengths and reject HTML where not needed; encode JSON for its API context; add defense-in-depth headers (`Content-Security-Policy` with `default-src 'self'`, `X-Content-Type-Options: nosniff`).

5. **CSRF**
   - **How to test from Kali:** With Burp, capture a valid session and a state-changing page POST: `POST /cart` (add/update/remove), `POST /orders` (checkout), `POST /kitchen` (status), `POST /logout`, login, and all admin POSTs. In Repeater, resend each request with the same cookie while (a) removing `csrfToken`, (b) changing it, and (c) using a token from a different session. Verify the action did **not** happen (cart unchanged, status unchanged, item not edited, session still valid). Try `GET "$TARGET/logout"` and note whether it logs the user out. Use Burp “Generate CSRF PoC” or a small local HTML form in the browser to attempt a cross-site POST, and test `PATCH /api/orders/{id}/status` from a cross-origin page: browsers must fail the CORS preflight, so verify the API sends no `Access-Control-Allow-Origin: *` (and never wildcard with credentials). Remember browsers may withhold cookies on cross-site POST due to SameSite defaults, so the server-side Burp test with a valid cookie and no token is the important proof.
   - **Pass looks like:** Every state-changing page request with a valid victim session but missing/invalid/foreign `csrfToken` returns 403 and changes nothing; `GET /logout` cannot log out a user (logout must be POST with a token); tokens are session-specific; login itself rejects missing token; API PATCH cannot be triggered by a simple cross-site form or permissive CORS. The current app already protects `/login`, `/kitchen`, `/admin` POSTs and `POST /logout` via tokens/filter, but pay special attention to `/cart`, `/orders` and `GET /logout`, which may fail this test.
   - **If it fails, fix:** Add a hidden session `csrfToken` to every state-changing form (including cart and checkout) and validate it server-side before the action; reject missing/wrong tokens with 403 and no state change; rotate the token on login (already done) and make logout POST-only with the token; set session cookies `HttpOnly`, `SameSite=Lax` (or `Strict`) and `Secure` under HTTPS; for cookie-authenticated API mutations require the CSRF header/token or validate `Origin`/`Referer`, and never enable wildcard CORS with credentials.

6. **Brute force on login**
   - **How to test from Kali:** Fetch `/login` once to get a session cookie and `csrfToken`. In Burp Intruder (Sniper/Pitchfork) or ZAP Fuzzer, send many `POST /login` attempts with the same cookie/token and a small list of wrong passwords for `chef`, then also try random usernames; use a controlled curl loop for a quick check (for example 20 attempts) and watch status codes, response time and whether the response ever changes from the generic error. Compare the message for a wrong password on an existing user (`chef`) and a nonexistent user; they must be identical. Try a correct password after the failed attempts to see whether throttling blocks even legitimate login.
   - **Pass looks like:** After a small threshold of failures, further attempts are throttled (`429 Too Many Requests` with `Retry-After`, or temporary lockout) without running the password hash, attempts are logged, and the error never reveals whether the username exists. The legitimate user can log in again after the short cooldown; a single typo still works normally. PBKDF2 hashing stays slow enough that guessing is expensive. (Current code uses PBKDF2 and a generic error, but it has no rate-limit/lockout: expect this test to fail until throttling is added.)
   - **If it fails, fix:** Add per-IP and per-username attempt tracking with exponential backoff or a short temporary lockout and `429`/`Retry-After`; keep the generic error and constant-ish timing; cap request body size; log failed attempts with IP/username without logging passwords; consider CAPTCHA or alerting after more failures; do not lock out permanently in a way that lets an attacker deny service to staff.

7. **Session fixation**
   - **How to test from Kali:** With curl, keep cookies in a jar: `curl -sS -c /tmp/fix.jar -b /tmp/fix.jar "$TARGET/login"`; save the pre-login `JSESSIONID` from the jar and the `csrfToken` from the page. POST valid credentials with that same cookie/token (`-b /tmp/fix.jar -c /tmp/fix.jar`). Check the `Set-Cookie` response and the jar: `JSESSIONID` must be different after login. Replay the old `JSESSIONID` manually with Burp/curl on `/kitchen` and `/api/kitchen/queue`; it must be rejected (redirect/401). Confirm the new cookie reaches `/kitchen` with 200 and is `HttpOnly`. Test that logout invalidates it, that an invalid/expired ID is replaced, and that `;jsessionid=` URL rewriting is not accepted (session tracking is COOKIE in `web.xml`). In Burp, inspect that no role/username data is stored client-side in cookies.
   - **Pass looks like:** Login always issues a brand-new session ID; the pre-login ID cannot access any authenticated page after login; logout makes the ID useless; cookies are `HttpOnly` (and `Secure`/`SameSite` when configured); URL-rewritten session IDs are not used; a forged cookie only gets a fresh anonymous session.
   - **If it fails, fix:** Invalidate the old session and create a new one on login (already done in `LoginServlet`), rotate on role changes, invalidate on logout; keep `HttpOnly`, set `Secure` when serving HTTPS and `SameSite=Lax/Strict`; disable URL session tracking; set a short idle/absolute timeout; never put role/username in a cookie.

8. **Error pages leaking stack traces**
   - **How to test from Kali:** Send malformed and unexpected requests with curl and Burp: `GET "$TARGET/does-not-exist"`, `GET "$TARGET/api/nope"`, `POST "$TARGET/api/orders"` with broken JSON (`-H 'Content-Type: application/json' -d '{"items":['`), wrong methods (`DELETE "$TARGET/api/menu"`, `PUT "$TARGET/login"`), invalid ids/statuses (`PATCH ...` with `abc` or unknown status), and trigger a 403/404 as a logged-in user. Use ZAP Active Scan/passive scan on this target and inspect every 4xx/5xx response; check headers (for example `Server`, `X-Powered-By`) and the whole body for exception names, Java package names (`com.foodtruck`), Hibernate/SQL/H2 messages, file paths (`C:\wildfly-41`), stack frames (`at ...`), or server version details. Check API errors match `{"error":"..."}` with `Content-Type: application/json`.
   - **Pass looks like:** Error responses are clean generic HTML or JSON; API errors contain only one `{"error":"..."}` message with the right status (400/401/403/404/409); no stack trace, class/package name, SQL/H2/Hibernate message, filesystem path, server version or session ID is visible. Full details appear only in the WildFly server log for the developer.
   - **If it fails, fix:** Add custom `<error-page>` mappings in `web.xml` for 400/403/404/405/500 (and any other exposed code) to a small static/generic JSP; map all JAX-RS/application exceptions to `ErrorDto` with generic messages; catch internal exceptions in servlets/services and log the cause server-side; disable WildFly/Undertow detailed error reports; remove stack traces from all client responses and avoid echoing raw exception messages.

### Step 11: audit and README
Run all tests. If the PDF is present, check the technical requirements, rubric, Section 8 and Appendix C and list done / partly / missing. Fix after approval. Write README.md: setup, run, demo accounts, API, known limits, AI use.
**Test:** a fresh clone builds and runs by following the README only.

### Step 12: viva practice
Ask one question at a time about the code and correct the answers.
