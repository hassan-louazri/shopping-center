# HTTP API

Spring serves the API on a private origin. Local development uses `http://127.0.0.1:8080`. Send JSON request bodies unless noted. A 204 response has no body. Application errors use problem details with HTTP status, title, detail, type and instance. Handle transport and proxy failures separately. Never put credentials or customer data into logs or query strings.

For registration, first GET `/api/v1/shop`. Send the resulting `XSRF-TOKEN` cookie and its value in the `X-XSRF-TOKEN` header. For subsequent authenticated requests use `Authorization: Bearer <accessToken>`. HTTP Basic writes also need the CSRF challenge.

## Account

| Method | Path | Access and meaning |
| --- | --- | --- |
| GET | `/api/v1/shop/countries` | Public. Profile country names in English, including UK and USA aliases. |
| GET | `/api/v1/shop/countries?delivery=true` | Public. Allowed delivery names for checkout. Pass the displayed name in `contact.country`. |
| POST | `/api/v1/users?profile=basic` | Anonymous with CSRF protection. Requires name, phone, mail and password. Both address and country may be omitted. |
| POST | `/api/v1/users` | The original registration contract also requires country and address. |
| POST | `/token` | URL-encoded username (exact email) and password in the request body. Returns a five-minute accessToken. |
| GET | `/api/v1/users/me` | Authenticated profile, with the immutable ID and role. |
| PUT | `/api/v1/users/me/contact` | Owner. Name (120 characters), phone, optional address (500) and country. Can never assign a role, email or password. |
| GET | `/api/v1/users` | Staff only. List profiles. |
| GET, PUT, DELETE | `/api/v1/users/{id}` | Owner or staff. Full update needs a password and address. Update and deletion return 204 and invalidate the affected account's bearer tokens. Order history blocks deletion. |
| GET | `/api/v1/users/{id}/orders` | Owner or staff. History in pages of 20, newest first. |

Use a 10-digit local number or an international number with a leading plus and 8 to 15 digits. Spaces and hyphens can separate international number groups. Passwords must have at least eight characters and fit within 72 UTF-8 bytes. See [authentication](../store-backend/AUTHENTICATION.md) for credential storage, CSRF and migration details.

## Catalog

| Method | Path | Access and meaning |
| --- | --- | --- |
| GET | `/api/v1/shop` | Public. Currency, flat delivery charge, pickup instructions and distinct category names. |
| GET | `/api/v1/products` | Public. Array with total matches in `X-Total-Count`. |
| GET | `/api/v1/products/{id}` | Public. One product, including its available quantity and version. |
| POST | `/api/v1/products` | Administrator. Creates a product and returns it. |
| PUT | `/api/v1/products/{id}` | Administrator. Replaces fields at the supplied version. Returns 204. |
| DELETE | `/api/v1/products/{id}?version=2` | Administrator. Returns 204. Active orders and stale versions block deletion. Use `legacy` for a missing version. Omitting the parameter retains the original API behavior. |

List parameters are `q` (literal case-insensitive search of name, category and description), `category` (exact), `available` (boolean), `sort` (featured, low, high or name), `page` (0–10000) and `size` (1–100, default 24). Ties sort by ID. A successful empty list is distinct from a database error.

Example edit request for `02-ward`. Read the current version and available quantity before editing.

```json
{
  "name": "Ward Atlas", "category": "Floral", "quantity": 10, "version": 0,
  "description": "Eau de parfum · 50 ml\nRose · Pink pepper · Musk", "price": 58, "featured": true,
  "image": "/images/ward.webp"
}
```

Names are unique and at most 120 characters. Category and description are limited to 50 and 2000 characters. Use a local `/images/` filename or a trusted HTTPS photo URL. The API accepts legacy HTTP references, which the storefront replaces with an illustration. The price must be positive with up to two decimal places, at most 9,999,999.99. Stock is a non-negative integer. A 409 on an edit requires a reload before trying again.

The storefront treats `category` as a scent family. See the [optional description format](../store-frontend/README.md#perfume-descriptions) for notes and price comparisons. The API expects the full bottle price in `price`. The price per 100 ml is never a checkout field.

## Checkout and receipts

Use `POST /api/v1/orders/checkout` with a bearer token. The authenticated subject owns the purchase. Use a random UUID v4 per checkout and keep it for retries. A successful first submission or an identical replay returns 200 with the receipt. Reusing the key with another buyer or different content returns 409. A conflicting concurrent transaction can also return 409. Check the receipt at `GET /api/v1/orders/co-{requestId}` before taking further action after an uncertain response.

```json
{
  "requestId": "4ae7c9ab-73c8-411c-bf34-cfc493b4024e",
  "method": "PICKUP",
  "contact": {"name": "Alex Reed", "phone": "+212 600-123-456"},
  "currency": "EUR",
  "shippingCost": 0,
  "pickup": "Studio pickup by appointment",
  "items": {"02-ward": {"quantity": 2, "name": "Ward Atlas", "price": 58}}
}
```

For `DELIVERY`, omit pickup, send the displayed delivery charge and include both contact.country and contact.address. A new checkout with an unsupported destination returns 400 before reserving stock. An identical replay of a completed request returns its original receipt even if delivery coverage changed. For `PICKUP`, omit both address fields and supply the displayed pickup instructions. Maximum 20 products and 99 units of each. Prices, names, fees and currency represent the customer's quote. Spring computes the actual receipt inside the stock transaction. Any discrepancy rolls back all changes. A checkout receipt cannot be replaced with the legacy order PUT.

An owner or administrator can read a receipt, list a buyer's history at `GET /api/v1/users/{id}/orders?page=0` (20 per page, newest first, total in `X-Total-Count`) and cancel a newly placed order via `DELETE /api/v1/orders/{id}`. Cancellation restores stock once and records a void payment. Existing order history blocks account deletion. The original basket API remains available for established clients. See [inventory semantics](../store-backend/ORDERS.md).

## Fulfillment

Staff use `GET /api/v1/orders?status=OPEN&page=0`. The open queue shows the oldest outstanding orders first. An exact status filter shows the most recent matches first, including completed or cancelled history. Each response has up to 20 records and a total count in `X-Total-Count`.

`PATCH /api/v1/orders/{id}/status` takes the expected version and the requested next status. Only an administrator can progress an order. The normal sequence is PLACED → PREPARING → READY → COMPLETED. To record the handoff of a ready order at version 2, use

```json
{"version":2,"status":"COMPLETED","cashReceived":true}
```

Only completion accepts cash confirmation. It updates payment to PAID and records the time and operator ID in the same transaction. The operator ID stays private. Use CANCELLED before completion to void the payment and restore stock. A stale version or an illegal transition returns 409. Do not retry with an incremented version without reviewing the receipt.

## Failure and health responses

| Status | Client action |
| --- | --- |
| 400 | Correct the input, including money precision, contact details or quantity. |
| 401 or 403 | Sign in again or check permissions and request origin. Never forward an invalid credential. |
| 404 | Check the item, account or receipt ID. |
| 409 | Refresh stock, prices and the current record version. Check order history before submitting another checkout. |
| 500 or 503 | Check whether a write committed. Report recurring errors to the operator. |

Spring exposes only minimal anonymous GET probes at `/actuator/health/liveness` and `/actuator/health/readiness`. The web origin exposes `GET /health` with plain text `Ready` or `Unavailable`. See [operations](OPERATIONS.md#checks-and-incident-handling).
