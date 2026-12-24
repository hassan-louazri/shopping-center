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
