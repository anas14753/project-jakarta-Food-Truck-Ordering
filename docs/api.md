# REST API Reference

Base URL for the local WildFly deployment: `http://localhost:8080/foodtruck`. The API is mounted under `/api` by `api.FoodTruckApplication` (`@ApplicationPath("/api")`). All endpoints and responses use `Content-Type: application/json`; amounts are `BigDecimal` serialized as JSON numbers with two decimal places. Responses contain DTOs only — no JPA entity is ever serialized.

Every error response has the shape:

```json
{"error":"..."}
```

Runnable request examples for every endpoint and every error case are in `docs/api.http`.

## Authentication and roles

- `GET /api/menu`, `POST /api/orders` and `GET /api/orders/{number}` are public — no login.
- `GET /api/kitchen/queue` and `PATCH /api/orders/{id}/status` require a logged-in `KITCHEN` staff session (`AuthFilter`).
- `AuthFilter` returns `401` JSON (`{"error":"Authentication required."}`) when there is no authenticated session, and `403` JSON (`{"error":"Insufficient role."}`) when the session has the wrong role (for example an `ADMIN` session calling a KITCHEN-only endpoint).
- An `ADMIN` session is rejected from the KITCHEN-only API endpoints with `403`, even though `ADMIN` can open the `/kitchen` HTML page.
- Protected API calls use the `JSESSIONID` cookie from a staff login. The API does **not** use the HTML form `csrfToken` field or any CSRF header; the session cookie is the credential.
- A successful login rotates the session id, so use the new `JSESSIONID` returned by `POST /login`.

PowerShell helper to get a `KITCHEN` session cookie (run from the repository root):

```powershell
$baseUrl = "http://localhost:8080/foodtruck"
$jar = "$env:TEMP\kitchen-cookies.txt"
$page = curl.exe -sS -c $jar "$baseUrl/login"
$csrf = [regex]::Match($page, 'name="csrfToken" value="([^"]+)"').Groups[1].Value
curl.exe -sS -i -c $jar -b $jar -X POST "$baseUrl/login" `
  --data-urlencode "username=chef" --data-urlencode "password=kitchen123" `
  --data-urlencode "csrfToken=$csrf"
# Then send protected requests with: curl.exe -b $jar ...
```

Use `admin` / `admin123` for an `ADMIN` session; that role is rejected by the KITCHEN-only endpoints with `403`.

## Status codes

| Code | When it happens |
| --- | --- |
| `200 OK` | Successful read or status change. |
| `201 Created` | Order placed (`POST /api/orders`); response carries a `Location` header. |
| `400 Bad Request` | Validation failure, bad id/status, or malformed JSON body. |
| `401 Unauthorized` | No authenticated session on a protected endpoint. |
| `403 Forbidden` | Authenticated session with the wrong role on a protected endpoint. |
| `404 Not Found` | Unknown pickup number, unknown order id, or unknown API path. |
| `405 Method Not Allowed` | Wrong HTTP method on an API path. |
| `409 Conflict` | Illegal status transition, or a stale `version` on a status change. |

## Endpoints

### `GET /api/menu`

Public, read-only menu grouped by category. Includes unavailable items (with `"available": false`) so clients can show them, but they cannot be ordered. Reuses the same `MenuService` as `/menu`.

- **Request:** no body. `Accept: application/json`.
- **Success:** `200 OK`.

Example response (truncated to one category for brevity):

```json
[
  {
    "id": 1,
    "name": "Burgers",
    "displayOrder": 1,
    "items": [
      {"id": 2, "name": "Cheeseburger", "description": "Beef patty with cheddar cheese", "price": 9.50, "available": true},
      {"id": 1, "name": "Classic Burger", "description": "Beef patty, lettuce, tomato and house sauce", "price": 8.50, "available": true},
      {"id": 3, "name": "Veggie Burger", "description": "Plant-based patty with fresh salad", "price": 8.00, "available": false}
    ]
  }
]
```

`CategoryDto` fields: `id`, `name`, `displayOrder`, `items[]`. `MenuItemDto` fields: `id`, `name`, `description`, `price`, `available`.

### `POST /api/orders`

Public. Places one order from a JSON body. The resource builds a `Cart` through `CartService`, then calls `OrderService.placeOrder`, which validates against the database, snapshots item names and prices into `OrderItem`s, computes the total on the server, and assigns the next pickup number — all in one transaction. The response is the full `OrderDto` (including `id`, `customerName`, `totalAmount` and `version`) because the creator needs the id and version.

- **Request body** (`CreateOrderRequest`): `customerName` (optional string, max 100 chars) and `items[]` (`CreateOrderItemRequest`: `itemId` number, `quantity` number). At least one item with a quantity is required; quantities are 1 to 20.
- **Success:** `201 Created` with `Location: /foodtruck/api/orders/{pickupNumber}` and an `OrderDto` body.

Request:

```json
{
  "customerName": "Alice",
  "items": [
    {"itemId": 1, "quantity": 2},
    {"itemId": 4, "quantity": 1}
  ]
}
```

Response body (`OrderDto`):

```json
{
  "id": 1,
  "pickupNumber": "P-0001",
  "customerName": "Alice",
  "status": "RECEIVED",
  "totalAmount": 20.50,
  "version": 0,
  "items": [
    {"itemName": "Classic Burger", "unitPrice": 8.50, "quantity": 2, "lineTotal": 17.00},
    {"itemName": "Fries", "unitPrice": 3.50, "quantity": 1, "lineTotal": 3.50}
  ]
}
```

- **Errors:**
  - `400` — missing body, missing `quantity` on a line, a null line, empty `items`, an unknown/missing menu item (`"An item in your cart is no longer on the menu."`), an unavailable item (`"<name> is currently unavailable."`), a quantity outside 1–20 (`AppConstants.QUANTITY_RANGE_MESSAGE`), or malformed JSON (`"Request body is not valid JSON."`).
  - `400` for a null body with `"Request body is required."`.

`OrderItemDto` fields: `itemName`, `unitPrice`, `quantity`, `lineTotal` (snapshot stored at order time).

### `GET /api/orders/{number}`

Public lookup by pickup number (for example `P-0001`). Returns only the fields a customer should see publicly — **never** the customer name, internal `id`, `version` or `totalAmount`.

- **Request:** path `{number}`. `Accept: application/json`.
- **Success:** `200 OK` with a `PublicOrderDto`.
- **Errors:**
  - `404` — unknown pickup number: `{"error":"Order P-9999 was not found."}`

Response (`PublicOrderDto`):

```json
{
  "pickupNumber": "P-0001",
  "status": "RECEIVED",
  "items": [
    {"itemName": "Classic Burger", "unitPrice": 8.50, "quantity": 2, "lineTotal": 17.00}
  ]
}
```

`PublicOrderDto` fields: `pickupNumber`, `status`, `items[]`. (This is deliberately narrower than `OrderDto`; see `docs/security.md`.)

### `PATCH /api/orders/{id}/status`

KITCHEN-only. Changes one order's status with optimistic locking. The body carries the target `status` and the `version` the caller saw; `OrderService.changeStatus` is the only method that changes status. It checks the version before touching anything, checks `OrderStatus.canTransitionTo`, sets the new status and flushes inside the call, so a simultaneous commit's `OptimisticLockException` is reported as the same `ConflictException`. When the target is `READY`, a CDI event fires and its observer logs one pickup notification after commit.

- **Request body** (`StatusUpdateRequest`): `status` (string) and `version` (number). Both required.
- **Path `{id}`:** numeric order id.
- **Success:** `200 OK` with an `OrderDto`.
- **Errors:**
  - `400` — non-numeric id (`"Order id must be a whole number."`), missing/blank status (`"Status is required."`), unknown status (`"Unknown status. Use RECEIVED, PREPARING, READY, COLLECTED or CANCELLED."`), missing `version` (`"Version is required."`), or a null body (`"Request body is required."`).
  - `404` — unknown order id: `{"error":"Order 999999 was not found."}`
  - `409` — stale version: `{"error":"Order P-0001 was already updated by someone else. Reload it and try again."}`; illegal transition: `{"error":"Order P-0001 cannot change status from READY to PREPARING."}`
  - `401` — no session; `403` — `ADMIN` session (KITCHEN-only endpoint).

Request:

```json
{"status": "READY", "version": 1}
```

Response body (`OrderDto`): same shape as `POST /api/orders`, with the new `status` and incremented `version`.

### `GET /api/kitchen/queue`

KITCHEN-only. Active orders (`RECEIVED`, `PREPARING`, `READY`), oldest first, items fetched eagerly so the client can show what to cook. Reuses the same `OrderService.findKitchenQueue` as `/kitchen`.

- **Request:** no body. `Accept: application/json`.
- **Success:** `200 OK` with a `List<OrderDto>` (oldest first).
- **Errors:**
  - `401` — no session; `403` — `ADMIN` session (KITCHEN-only endpoint).

Response body (example, one order):

```json
[
  {
    "id": 1,
    "pickupNumber": "P-0001",
    "customerName": "Alice",
    "status": "RECEIVED",
    "totalAmount": 20.50,
    "version": 0,
    "items": [
      {"itemName": "Classic Burger", "unitPrice": 8.50, "quantity": 2, "lineTotal": 17.00}
    ]
  }
]
```

## Status lifecycle

`RECEIVED -> PREPARING -> READY -> COLLECTED`. `CANCELLED` is only allowed from `RECEIVED`. No transitions go backwards or skip a step. The rule lives in one place — `OrderStatus.canTransitionTo` — and `OrderService.changeStatus` is the only code path that changes status, so both the kitchen page and the API enforce the same rule.
