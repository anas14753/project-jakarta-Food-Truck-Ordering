# Security Overview

This page lists where each security check happens and its known limits. The longer version with full detail for every check is in [docs/security-details.md](security-details.md). The local security script (`docs/security-tests.ps1`) passed **35 checks, 0 failed** (`docs/security-results.txt`), and the Maven suite passed 205 tests. There is no Jakarta Security realm or container-managed login; the application filter and services below handle authentication, roles and CSRF. The table covers login, roles, CSRF, sessions, cookies, output escaping, SQL injection and error handling.

| Check | Where it happens (class or file) | What it protects |
| --- | --- | --- |
| Login and password check | `service/AuthService`, `service/PasswordHasher`, `web/LoginServlet` | Verifies staff credentials against BCrypt cost 12 hashes; the same generic error is shown for an unknown user and a wrong password. |
| Brute-force throttling | `service/LoginAttemptService`, `web/LoginServlet` | Locks a username for 60 seconds after 5 failed logins and returns HTTP 429. |
| Authorization | `web/AuthFilter`, `web/AuthSession` | One central filter checks login and role for `/kitchen`, `/admin`, `/api/kitchen/*`, `/api/admin/*` and `PATCH /api/orders/{id}/status`; anonymous requests get a redirect or 401 JSON, wrong roles get 403. |
| CSRF | `web/AuthSession`, `web/AuthFilter`, `web/LoginServlet` | Session token checked on every state-changing HTML form (`/cart`, `/orders`, `/kitchen`, `/admin`, `/logout`, `/login`); missing or wrong token gets 403. |
| Session fixation and logout | `web/LoginServlet`, `web/LogoutServlet`, `web.xml` | New session id on login, server-side session attributes, POST-only logout, cookie-only tracking (`COOKIE`). |
| Cookies | `web.xml` | `JSESSIONID` is `HttpOnly`. |
| Output escaping (XSS) | JSP views (`<c:out>`, `fn:escapeXml`), `PublicOrderDto` | Escapes untrusted output; public status pages and API hide customer name, internal id, total and version. |
| SQL injection | Repositories with JPQL `setParameter`, `OrderService.normalizePickupNumber`, `OrderResource.parseOrderId` | No request value is concatenated into queries; pickup numbers and ids are validated. |
| Error pages and leaks | `web.xml`, `web/ErrorServlet`, `api/Api*ExceptionMapper`, `web/JsonErrorWriter` | Generic HTML or `{"error":"..."}` JSON; no stack trace, class name, SQL message, path or server version. |
| Direct JSP access | JSPs under `WEB-INF/views/` | Container returns 404 when a protected JSP is requested directly. |

## Known limits

- Public pickup numbers are sequential and can be enumerated; public lookup returns only status, pickup number and item snapshots, with no rate limit.
- Login lockout is in-memory per username (1 minute), not persisted or shared; anyone can lock a staff account briefly and a restart clears it.
- HTTP-only demo: the session cookie is not `Secure` and has no `SameSite`; demo passwords are published; no CSP or `X-Content-Type-Options` headers.
- No payment, email or customer accounts; the READY notification is only one server-log line, and `ADMIN` can open the `/kitchen` HTML page.
- Dev H2 data resets on each deployment.
