# Security test URLs and fields (Step 10b)

All values below are the real values from this application on WildFly 41.
The local-only base URL is:

```text
http://localhost:8080/foodtruck
```

The context path is `/foodtruck`. All paths below are relative to that base URL.
The server is started on loopback only (`127.0.0.1:8080`); port `9990` is not exposed.

## Demo accounts

| Role | Username | Password |
| --- | --- | --- |
| KITCHEN | `chef` | `kitchen123` |
| ADMIN | `admin` | `admin123` |

There are no customer accounts. Customers order anonymously with a session cart.

## Session and CSRF

- Session cookie name: `JSESSIONID` (HttpOnly; path is `/foodtruck`).
- CSRF form field name: `csrfToken`.
- CSRF header name: **none**. The API uses the `JSESSIONID` session cookie and does not require a CSRF field or header.
- Login CSRF: `GET /login` returns a hidden `csrfToken` field. Send that value with the login form POST.
- A successful login invalidates the old session and creates a new session ID (new `JSESSIONID`), then redirects `302` to `/foodtruck/kitchen`.
- Logout is `POST /logout` only; the HTML logout forms use `POST` with a hidden `csrfToken` field. `GET /logout` returns `405` and never logs the user out.

## HTML pages and form fields

### Login and logout

| Page/action | Method | URL | Fields / notes |
| --- | --- | --- | --- |
| Staff login page | GET | `/login` | Renders hidden `csrfToken`; no authentication required. |
| Staff login submit | POST | `/login` | `username`, `password`, `csrfToken` (all form-urlencoded). Failure returns `200` login page with `Invalid username or password.`; after 5 failures for the same username, further attempts return `429` with `Retry-After: 60` and a generic lockout message for 1 minute; success returns `302` to `/kitchen`. |
| Logout | POST | `/logout` | `csrfToken` (hidden field in the kitchen/admin logout forms). `GET /logout` returns `405 Method Not Allowed` and does not change the session. |

### Public menu and cart

| Page/action | Method | URL | Fields / notes |
| --- | --- | --- | --- |
| Home | GET | `/` or `/home` | Public page. |
| Public menu | GET | `/menu` | Public page. Available items render add-to-cart forms. |
| Add to cart | POST | `/cart` | `csrfToken` (hidden field in the menu form), `action=add`, `itemId`, `quantity` (1 to 20). Missing/invalid `csrfToken` returns `403`. |
| View cart | GET | `/cart` | Public page; shows `cartView` and checkout form when non-empty. |
| Update cart quantity | POST | `/cart` | `csrfToken`, `action=update`, `itemId`, `quantity`. |
| Remove cart item | POST | `/cart` | `csrfToken`, `action=remove`, `itemId`. |
| Place order | POST | `/orders` | `csrfToken` (hidden field in the checkout form) and optional `customerName` (max 100 characters); uses the session cart. Missing/invalid `csrfToken` returns `403`. Success redirects to `/orders/confirmation?number=<pickupNumber>`; an empty/invalid cart redirects to `/cart` with a message. |

### Order status and confirmation

| Page/action | Method | URL | Parameter / notes |
| --- | --- | --- | --- |
| Order status lookup | GET | `/orders/status` | Query parameter `number` (pickup number, for example `P-0001`). Also works with no parameter and shows the lookup form. Unknown number renders the page with `No order found for pickup number "...".` A found order shows only pickup number, status and items/prices (no customer name, total or internal id). |
| Order confirmation | GET | `/orders/confirmation` | Query parameter `number` (pickup number). Public page showing only pickup number, status and items/prices (no customer name, total or internal id). |

### Kitchen (KITCHEN or ADMIN page access)

| Page/action | Method | URL | Fields / notes |
| --- | --- | --- | --- |
| Kitchen dashboard | GET | `/kitchen` | Requires a logged-in `KITCHEN` or `ADMIN` session; anonymous requests get `302` to `/login`. Shows active orders oldest first. |
| Change order status from dashboard | POST | `/kitchen` | `orderId`, `targetStatus`, `version`, `csrfToken` (hidden fields in each action form). `targetStatus` values use the `OrderStatus` enum: `RECEIVED`, `PREPARING`, `READY`, `COLLECTED`, `CANCELLED`. Missing/invalid `csrfToken` returns `403`. |
| Kitchen page without login | GET | `/kitchen` | Anonymous request is redirected to `/login`. |

### Admin (ADMIN only)

| Page/action | Method | URL | Fields / notes |
| --- | --- | --- | --- |
| Admin dashboard | GET | `/admin` | Requires `ADMIN` session; KITCHEN gets `403`, anonymous gets `302` to `/login`. |
| New category form | GET | `/admin/categories/new` | Requires `ADMIN`. |
| Save new category | POST | `/admin/categories/new` | `csrfToken`, `name`, `displayOrder`. |
| Edit category form | GET | `/admin/categories/edit?id=<id>` | Requires `ADMIN`; query parameter `id`. |
| Save category edit | POST | `/admin/categories/edit` | `csrfToken`, `id`, `name`, `displayOrder`. |
| New item form | GET | `/admin/items/new` | Requires `ADMIN`. |
| Save new item | POST | `/admin/items/new` | `csrfToken`, `categoryId`, `name`, `description`, `price`, `available` (checkbox value `true` when checked; absent means false). |
| Edit item form | GET | `/admin/items/edit?id=<id>` | Requires `ADMIN`; query parameter `id`. |
| Save item edit | POST | `/admin/items/edit` | `csrfToken`, `id`, `categoryId`, `name`, `description`, `price`, `available`. |
| Toggle item availability | POST | `/admin/items/availability` | `csrfToken`, `itemId`, `available` (`true` or `false`). |
| Delete or disable item | POST | `/admin/items/delete` | `csrfToken`, `itemId`. Items referenced by past orders are disabled instead of deleted. |

## REST API endpoints

All API endpoints return JSON (`Content-Type: application/json`). Error bodies have the shape `{"error":"..."}`. Protected API requests use the `JSESSIONID` cookie; they do not use `csrfToken`.

| Method | URL | Auth | Request fields / notes |
| --- | --- | --- | --- |
| GET | `/api/menu` | Public | Returns categories with `items` (including unavailable items). |
| POST | `/api/orders` | Public | JSON body: `{"customerName":"Alice","items":[{"itemId":1,"quantity":2},{"itemId":4,"quantity":1}]}`. `customerName` is optional; `items` is required and non-empty. Success returns `201 Created`, a `Location` header such as `http://localhost:8080/foodtruck/api/orders/P-0001`, and the created order DTO. |
| GET | `/api/orders/{number}` | Public | Path parameter `number` is the pickup number, for example `/api/orders/P-0001`. Unknown number returns `404` JSON. Public response fields are only `pickupNumber`, `status`, and `items` (no `id`, `customerName`, `version` or `totalAmount`). |
| PATCH | `/api/orders/{id}/status` | KITCHEN session only | Path parameter `id` is the numeric order id (for example `/api/orders/1/status`). JSON body: `{"status":"READY","version":1}`. `status` must be one of `RECEIVED`, `PREPARING`, `READY`, `COLLECTED`, `CANCELLED`; `version` is required. Illegal/stale transitions return `409`; malformed/validation errors return `400`; unknown order returns `404`; anonymous returns `401`; ADMIN gets `403`. |
| GET | `/api/kitchen/queue` | KITCHEN session only | Returns active orders oldest first. Anonymous returns `401` JSON; ADMIN gets `403` JSON. |

### Real API order example

```json
{
  "customerName": "Alice",
  "items": [
    {"itemId": 1, "quantity": 2},
    {"itemId": 4, "quantity": 1}
  ]
}
```

Real seeded values used by the tests: item id `1` is `Classic Burger` (available), item id `4` is `Fries` (available), item id `3` is `Veggie Burger` (unavailable). Pickup numbers are generated as `P-0001`, `P-0002`, ... and are passed in requests as the `number` value for `/api/orders/{number}` and `/orders/status`.

## Real behavior that affects the security tests

- Anonymous `GET /kitchen`, `GET /admin` return `302` to `/foodtruck/login`.
- Anonymous `GET /api/kitchen/queue` and `PATCH /api/orders/{id}/status` return `401` JSON.
- KITCHEN session on `/admin` returns `403`.
- ADMIN session on `/api/kitchen/queue` and the status PATCH returns `403` JSON. (ADMIN can still open the `/kitchen` page because the page filter allows KITCHEN or ADMIN.)
- Direct browsing under `/WEB-INF/` is forbidden by the servlet container (`404`).
- Login locks a username for 1 minute after 5 failed attempts; during the lockout attempts return `429` with `Retry-After: 60` and a generic message. A successful login clears the counter.
- Cart and checkout forms (`POST /cart`, `POST /orders`) require the session `csrfToken`; missing/invalid tokens return `403`.
- `GET /logout` returns `405`; only `POST /logout` with a valid `csrfToken` logs out.
- Public pickup lookup (web pages and `GET /api/orders/{number}`) exposes only pickup number, status and items/prices; it never returns the customer name or internal order id.
