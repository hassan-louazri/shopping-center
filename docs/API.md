# HTTP API

Spring serves the API on a private origin. All results are JSON unless marked otherwise. Non-success responses use problem details with HTTP status, title, detail, type and instance. Never include credentials or customer data in logs or query strings.

## Account

| Method | Path | Access and meaning |
| --- | --- | --- |
| GET | `/api/v1/shop/countries` | Public. Supported delivery country names in English, including UK and USA aliases. |
| POST | `/api/v1/users?profile=basic` | Anonymous with CSRF protection. Requires name, phone, mail and password. Both address and country may be omitted. |
| POST | `/api/v1/users` | The original registration contract also requires country and address. |
| POST | `/token` | URL-encoded username (exact email) and password in the request body. Returns a five-minute accessToken. |
| GET | `/api/v1/users/me` | Authenticated profile, with the immutable ID and role. |
| PUT | `/api/v1/users/me/contact` | Owner. Name (120 characters), phone, optional address (500) and country. Can never assign a role, email or password. |

Use a 10-digit local number or an international number with a leading plus and 8 to 15 digits. Spaces and hyphens can separate international number groups. Passwords must have at least eight characters and fit within 72 UTF-8 bytes. See [authentication](../store-backend/AUTHENTICATION.md) for credential storage, CSRF and migration details.

## Catalog

| Method | Path | Access and meaning |
| --- | --- | --- |
| GET | `/api/v1/shop` | Public. Currency, flat delivery charge, pickup instructions and distinct category names. |
| GET | `/api/v1/products` | Public. Array with total matches in `X-Total-Count`. |
| GET | `/api/v1/products/{id}` | Public. One product, including its available quantity and version. |
| POST | `/api/v1/products` | Administrator. Creates a product and returns it. |
| PUT | `/api/v1/products/{id}` | Administrator. Replaces fields at the supplied version. Returns 204. |
| DELETE | `/api/v1/products/{id}` | Administrator. Returns 204. Active orders block deletion. |

List parameters are `q` (literal case-insensitive search of name, category and description), `category` (exact), `available` (boolean), `sort` (featured, low, high or name), `page` (0–10000) and `size` (1–100, default 24). Ties sort by ID. A successful empty list is distinct from a database error.

Example edit request

```json
{
  "name": "Reed lamp", "category": "Lighting", "quantity": 4, "version": 2,
  "description": "A low reading lamp.", "price": 89.50, "featured": true,
  "image": "/images/dome.webp"
}
```

Names are unique and at most 120 characters. Category and description are limited to 50 and 2000 characters. Use a local /images/ filename or an HTTPS photo URL. The price must be positive with up to two decimal places, at most 9,999,999.99. Stock is a non-negative integer. A 409 on an edit requires a reload before trying again.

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
  "items": {"02-dome": {"quantity": 2, "name": "Noma Table Lamp", "price": 165}}
}
```

For `DELIVERY`, omit pickup, send the displayed delivery charge and include both contact.country and contact.address. For `PICKUP`, omit both address fields and supply the displayed pickup instructions. Maximum 20 products and 99 units of each. Prices, names, fees and currency represent the customer's quote. Spring computes the actual receipt inside the stock transaction. Any discrepancy rolls back all changes. A checkout receipt cannot be replaced with the legacy order PUT.

An owner or administrator can read a receipt, list a buyer's history at `GET /api/v1/users/{id}/orders?page=0` (20 per page, newest first, total in `X-Total-Count`) and cancel a newly placed order via `DELETE /api/v1/orders/{id}`. Cancellation restores stock once and records a void payment. Existing order history blocks account deletion. The original basket API remains available for established clients. See [inventory semantics](../store-backend/ORDERS.md).
