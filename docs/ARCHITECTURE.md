# How the shop works

Perfumera sells perfumes directly to customers. One shop operator manages stock, contacts customers and records cash at handoff. The current preview uses a single currency and a flat delivery charge.

The diagram shows the [implemented pilot](decisions/001-platform.md). [Decision 002](decisions/002-perfumera.md) records the PostgreSQL target and what must pass before switching. Both the local and production profiles currently require MongoDB.

```text
Browser
  │ HTML, same-origin forms, HTTP-only cookies
  ▼
SvelteKit on Node   ── private HTTP ──▶   Spring Boot   ──▶   MongoDB replica set
  │                                      │                  users
  ├─ pages, actions, error views          ├─ identity         products
  ├─ device bag and saved list           ├─ pricing          orders
  └─ journal and static images           └─ transactions
```

## PostgreSQL storage

[Compose](../compose.yaml) runs PostgreSQL 18 separately. The [physical schema](database/SCHEMA.md) is installed in `perfumera.dev` and `perfumera.test` with different owner logins. Neither Spring profile connects to it yet. The [ERD](database/erd/overview.svg) shows the table relationships and links to each domain.

- Catalog pages own a slug per family and concentration or gift-set group. Each purchasable size has its own variant, market prices and inventory references. Locale is independent of market.
- A receipt records priced lines. Separate frozen components record stock demand by location. Shipment custody, customer cash, carrier remittance, returns and refunds remain distinct.
- Database checks include ownership across related records, guest contact and address requirements, available stock and unique request keys. [Spring transactions](database/SCHEMA.md#enforcement-boundary) must still authorize access, compare retries, check quotes and update stock, movements and order state together.

The following sections describe the running MongoDB preview. Follow the [roadmap](ROADMAP.md#next-action) before switching.

## Where a change belongs

| Concern | Start here |
| --- | --- |
| Product page, discovery and search | [Web routes](../store-frontend/src/routes/), [catalog helpers](../store-frontend/src/lib/catalog.ts), [ProductService](../store-backend/src/main/java/com/storebackend/service/ProductService.java) |
| Login, registration and contact | [Web session](../store-frontend/src/lib/server/session.ts), [Spring security](../store-backend/src/main/java/com/storebackend/security/SecurityConfig.java), [account policy](../store-backend/AUTHENTICATION.md) |
| Bag and checkout | [Bag actions](../store-frontend/src/lib/server/bag.ts), [checkout actions](../store-frontend/src/routes/checkout/+page.server.ts), [Checkout](../store-backend/src/main/java/com/storebackend/models/Checkout.java) |
| Fulfillment, cancellation and reports of payment | [Shop desk](../store-frontend/src/routes/admin/), [OrderService](../store-backend/src/main/java/com/storebackend/service/OrderService.java), [Order](../store-backend/src/main/java/com/storebackend/entities/Order.java) |
| Samples, content and media | [Local seed](../store-frontend/scripts/demo.mjs), [journal](../store-frontend/src/lib/journal.ts), [photos and illustrations](../store-frontend/src/lib/ProductImage.svelte) |

## Boundary between the web app and the API

The web app presents categories as scent families. Notes are searchable because they are part of the description. The [optional bottle heading](../store-frontend/README.md#perfume-descriptions) controls the comparison price in the UI only. Inventory, checkout and receipts use the product ID and the actual sale price. Use a distinct name and listing for each bottle size so the receipt identifies the item even if the description changes.

SvelteKit renders the initial page, handles same-origin form submissions and calls Spring from the server. The application rejects writes without a matching Origin header. The web session cookie is HTTP-only, SameSite=Lax and secure outside loopback HTTP. Only the access token is forwarded to Spring on authenticated requests. Registration obtains a separate CSRF challenge from Spring. Server-rendered pages use private, no-store responses. Set `ORIGIN` at the reverse proxy boundary as described in [operations](OPERATIONS.md).

Every bearer request checks the current role and credential version against the account by ID after signature, issuer and expiry checks. This costs one indexed read per request and allows revocation without a session store. Password replacement invalidates earlier tokens. Database lookup failures return 503 so the web app keeps the browser session for a retry.

Browser tabs share a session. Contact, checkout, cancellation and desk forms compare the account that opened the form with the current profile before sending a write. A mismatch discards the submitted data. This prevents accidental cross-account edits. Only Spring can authorize the action.

The bag and saved list are untrusted device cookies with a 30-day lifetime. They contain product IDs and quantities. The names `perfumera_bag`, `perfumera_saved` and `perfumera_checkout` keep them separate from the previous demo. Changing the bag rotates the checkout UUID. Sign-out removes the session and keeps the bag with that UUID. A confirmed purchase clears both bag and UUID. An unrelated account cannot recover the receipt through checkout, even with staff read access.

Quantity buttons post relative changes against the current cookie. Saved-item forms request an explicit final state. [Shopping forms](../store-frontend/src/lib/shopping.ts) use a separate browser lock per list to serialize overlapping writes until the response arrives. Without Web Locks or JavaScript, sequential updates still work. Concurrent cookie writes can overwrite each other in those clients. This coordination covers bag and saved-list operations only. Avoid editing a bag while submitting an order.

Checkout keeps the delivery draft in the current form, scoped to the account and checkout ID. Changing methods without client scripts reloads contact details and shows a warning. The public delivery page and checkout use the same destination list. [Spring](../store-backend/src/main/java/com/storebackend/config/DeliveryCountries.java) enforces it after checking for a previous receipt and before inventory changes. Profiles can store an address outside the delivery area.

Spring owns all stock and authorization decisions. No reservation is made for a bag. Price, contact and product data are rechecked on submission. The main purchase path also works with native HTML forms when client scripts are disabled.

## A sale from click to cash

1. A signed-in buyer reviews up to 20 products with up to 99 units each. Delivery requires an address. Pickup records the pickup instructions and leaves out private delivery fields.
2. Spring checks the authenticated owner, looks up the checkout UUID and runs the reservation against current inventory. A changed quote aborts the sale. A matching replay returns the same receipt, even after a price change.
3. The buyer sees the receipt in their account. Staff see the order in the open queue and arrange handoff by phone. Refresh the queue to receive updates.
4. Staff progress the order and confirm the full amount in cash at handoff. The order keeps the original names, prices, currency, charge, contact and image references. A printout includes the order details and payment status. It omits images, navigation and interactive controls.
5. If a response is lost, check the buyer’s history or reopen checkout with the same bag. Sign back into the original account before retrying. Do this before modifying the bag or clearing cookies. A different UUID represents a different purchase.

| State | Payment | Who can act |
| --- | --- | --- |
| Placed | Due | Staff begin preparing. Buyer or staff can cancel. |
| Preparing | Due | Staff mark ready or cancel. |
| Ready | Due | Staff confirm handoff and payment, or cancel before payment. |
| Completed | Paid | Final. The API stores the payment time and staff ID. Only the time appears on the receipt. |
| Cancelled | Void | Final. Stock is returned once. |

The [transaction rules](../store-backend/ORDERS.md) cover races and legacy records. The [API reference](API.md) describes the wire format.

## Changes and verification

Start with a failing regression at the boundary where the problem appears. Run the narrowest affected test, then `./scripts/check` before integrating. The script verifies production packaging with temporary signing files and a private test database. It compares the full synthetic dataset and indexes after an archive restore. The [browser tests](../store-frontend/tests/browser/) cover keyboard access, narrow screens, both sales paths, conflict handling, outage readiness and delayed scripts. Automated accessibility checks complement manual testing with real devices and assistive technology.

The local launcher and tests are the only paths that seed demo data. The production application never installs a default administrator. Adding independent sellers would change ownership, permissions, settlement and order splitting. It is outside this release.
