# 002. Perfumera preview and production direction

Recorded on 2026-12-25. Supersedes the production database choice in [decision 001](001-platform.md). The runnable pilot still uses MongoDB.

## Shop and market

Perfumera is a single perfume shop. The first design takes inspiration from North Africa and the Middle East. Warm brass, plum, geometric patterns and original bottle illustrations are a starting point for review. Show fragrance notes, bottle sizes and comparable prices. The 12 samples, prices, illustrations and three articles are fictional. Verify provenance, product descriptions, pricing and image rights before publishing a real catalog.

The preview still defaults to EUR, free delivery and unrestricted countries. The countries and fee in the automated checks are fixtures. The [order and delivery decisions](#order-and-delivery-decisions) describe the planned production behavior.

## Catalog decisions

Agreed on 2026-12-26 for the PostgreSQL design. The storage model is installed locally. Storefront integration is pending.

- Launch retail sales in Morocco with MAD prices. France and EUR are a possible expansion. Store explicit prices per market. Let customers select Arabic, French or English independently of the market. Use relational translation tables with French as the fallback.
- Organize branded, inspired and own-brand perfumes by brand, product family, formulation and sellable variant. Keep inspiration relationships visible only to staff, including in API responses. Public display requires a future decision.
- Give each concentration within a product family a separate storefront page at `/product/<slug>`. One full slug such as `ward-atlas-eau-de-parfum` stays stable across sizes and translations. Select the size on that page. The bag identifies the exact variant.
- The [page mapping](../database/SCHEMA.md#product-identity) gives `product_pages` ownership of the full slug. A family can have several pages, and retiring an individual formulation or size leaves its page URL intact.
- Support sealed standard bottles, refills and gift sets assembled by the shop from existing inventory. Exclude decants, testers and manufacturer-prepacked sets.
- Capture objective attributes and manufacturer-provided information, including collection, origin, perfumer, release year, concentration, audience, fragrance families, notes by position, volume, SKU, barcode and packaging. Require only essential fields. Defer subjective ratings.
- Support R2 images at product, formulation and variant levels. Prefer the most specific applicable images. Keep object keys, ordering and translated alternative text in PostgreSQL.

## Inventory decisions

Agreed on 2026-12-26 for the PostgreSQL design. The current shop still tracks available units per product.

- Staff define fixed bundles and assemble them after purchase. Reserve the component quantities at checkout, including any units sold individually in the same order. Preserve the ordered composition so cancellation releases the original reservation exactly once, even after a bundle edit.
- Start with one stock location. Track physical, reserved and unavailable units per variant and location. Available units equal physical units minus reserved and unavailable units. Keep the two deductions separate. Hold damaged units as unavailable pending inspection, then release or write them off. Record who changed stock, when and why.
- Staff enter incoming stock manually with purchase costs and optional manufacturer batch codes. Use moving weighted average cost and preserve the cost used for each completed sale. Defer supplier records, purchase orders and tracking which batch fulfilled each sale.
- Apply the [reservation deadlines](#order-and-delivery-decisions) for unconfirmed orders and uncollected pickups. Expiry must release stock exactly once, even if staff confirm, extend, cancel or complete the order concurrently.
- Keep sold-out variants visible and block purchases beyond available stock. Defer restock notifications.

## Customer and staff decisions

Recorded on 2026-12-26 for the PostgreSQL design. The preview still requires sign-in at checkout and supports only USER and ADMIN.

- Offer guest checkout and optional registration. Require a single full name field and a phone number. Guests must also provide an email address for delivery and pickup. Send a private, expiring tracking link for just that order through Resend. Registered users sign in with email and password.
- Require an address only for delivery. Allow one editable saved address per account, enforced by `UNIQUE (user_id)` on `addresses`. Store street address, postal code as text, city and country code separately, with optional building details. Preserve the delivery address used for each order. Keep access codes and sensitive instructions specific to that delivery, outside saved profiles and receipts.
- Use three account roles. ADMIN has all permissions. Start each STAFF account with no administrative permissions and grant or revoke them individually. USER identifies a registered customer. Guests share shopping capabilities without an account role.
- Keep guest carts and wishlists in the browser. Store registered customers' carts and wishlists in PostgreSQL for access across devices. Automatically merge on sign-in. Add quantities for matching variants, deduplicate wishlist entries, recheck prices and availability and flag conflicts to the customer.
- On account deletion, remove or anonymize eligible personal data while preserving necessary transaction records under a retention policy to be defined.
- Defer email verification, password recovery, suspension and reactivation, broader session revocation after credential changes, and dedicated staff accounts with stronger authentication. Preserve the existing credential version check on password replacement.

Before enabling guest tracking, confirm the link lifetime. The proposed cutoff is 30 days after completion or cancellation. The retention policy must cover order snapshots, guest email addresses and sensitive delivery instructions.

## Order and delivery decisions

Recorded on 2026-12-26 for the PostgreSQL design. The preview still uses a flat fee and a single cash handoff.

- Accept cash on delivery and pickup initially. Defer online card payments. Support both shop drivers and external couriers.
- Let staff maintain a list of free-delivery cities, initially Casablanca. For other supported cities, waive the zone fee when the discounted merchandise subtotal meets or exceeds the configured threshold. Preserve the quoted fee on each order. Zone amounts and thresholds remain open.
- Staff confirm orders manually before preparation. Keep each order status change with its timestamp, responsible actor and optional reason.
- Use a configurable business calendar, initially Monday through Saturday, excluding configured holidays. Allow two business days from placement for confirmation and one full business week from readiness for pickup. Under the initial calendar, one business week means six eligible days. Staff may extend either deadline. Confirmed and preparing orders stay reserved.

### Shipments and courier settlements

- Start with manual shipment tracking for shop drivers and external couriers. Defer carrier integrations. Allow multiple shipments per order in the schema and limit the initial application to one per delivery order. Record who holds each parcel, its contents, dispatch time, tracking reference when available and delivery attempts.
- At dispatch, reduce physical and reserved units at the sending location and record those units in transit in one transaction. Delivery closes transit without deducting shop stock again. A failed attempt leaves the goods in transit. On physical return, hold received units as unavailable until inspection.
- Track customer cash collection separately from courier settlements. Link each settlement to the deliveries it covers and reconcile amounts collected, courier fees, funds received and outstanding balances.

### Cancellations, delivery failures and returns

Agreed on 2026-12-26 for the PostgreSQL design.

- Customers can cancel a placed order directly. From confirmation through preparation and readiness, they can request cancellation. Authorized staff can cancel before dispatch or pickup. Record the reason, actor and time. After dispatch, customers contact support and staff can initiate a return. After completion, customers can request a return.
- Record the reason for each failed delivery attempt. For unreachable customers, allow two attempts in total initially, with a configurable limit and manual override. Explicit refusal or an invalid destination can trigger an immediate return.
- Support full and partial returns, with inspection before restocking. Track quantities against the original order lines. Gift sets must be returned as complete sets. Other items on the same order can be returned separately. Exchanges are outside the initial scope. Other eligibility rules and time limits remain open.
- Record cash and bank transfer refunds separately from the original payment. Retain the payment reference, amount, currency, reason, responsible staff member, method, status and processing time. Defer store credit.

### Promotions

Support product promotions, promotional codes and automatic cart discounts. Allow percentage and fixed amounts, start and end dates, minimum purchase amounts, global limits and per-customer limits where identity is established. Accept at most one code per order. Preserve the applied discounts on the receipt. Defer loyalty programs.

Apply product offers first, then a valid code to remaining eligible regular-priced items, then automatic offers to eligible items still without a discount. Each item receives at most one merchandise discount. Allocate order-level discounts proportionally among eligible lines and save what each line actually cost. Base partial refunds on those original allocations. Check free delivery after merchandise discounts. A free-delivery city remains exempt at any subtotal.

## Journal and database conventions

Agreed on 2026-12-26. The [physical schema](../database/SCHEMA.md) implements the storage model. The [enforcement boundary](../database/SCHEMA.md#enforcement-boundary) identifies the work left for Spring.

- Move the fragrance journal into PostgreSQL. Authorized staff manage multilingual articles, drafts, publication schedules and product associations in the shop dashboard. Use R2 for images. Keep banners, announcements and general pages outside this scope. No external CMS is required.
- Use PostgreSQL 18 UUIDv7 primary keys for principal entities and composite keys for simple associations. Give orders, shipments, returns, refunds and settlements unique readable references for communication.
- Use plural snake_case table names, singular snake_case columns, `id`, `*_id` and `is_*` flags. Use exact monetary amounts `NUMERIC(19,2)`, moving costs `NUMERIC(19,6)`, integer quantities, `VARCHAR(3)` currencies and `VARCHAR(2)` countries. Reserve JSONB for supplementary metadata.
- Use `TIMESTAMPTZ` for instants, UTC sessions and `DATE` for calendar days. Apply the market time zone, initially `Africa/Casablanca`, when computing deadlines. Keep identical structures in `dev` and `test`. Enforce foreign keys, uniqueness, checks, optimistic versions and transactional reservation and replay rules. Index for observed queries.
- Archive and restore catalog records. Preserve commercial history, correct stock through new movements, anonymize or remove eligible personal data under the retention policy and purge expired temporary records. Audit sensitive administration, including price, permission, archive, adjustment, refund and configuration changes. Exclude credentials, tokens, access codes and unnecessary personal data.

## Fresh start and identifiers

Start PostgreSQL with fresh records and new identifiers. Leave the MongoDB preview intact. No data import, old ID mappings or cross-database checkout recovery are required.

- Use slugs for customer-facing page identifiers. Limit each decoded slug to 120 characters. Allow only lowercase ASCII letters (`a` through `z`), hyphens and underscores, with at least one letter. Resolve collisions using descriptive words. These rules apply only to slugs. Product names and translated content retain their original scripts.
- The private Spring API may use UUIDv7 resource IDs. Resolve slugs in the server-side storefront flow. Keep database IDs and checkout keys out of browser URLs, including redirects.
- Use a separate frontend-generated UUIDv4 per checkout for idempotency. Send it in the request body and reuse it for retries. The same buyer retrying the same purchase gets the existing receipt without another reservation. A different buyer or conflicting request cannot reuse the key.

See the [identifier design](../database/SCHEMA.md#identifiers-and-browser-urls) for examples and the changes needed in the storefront.

## Infrastructure

| Decision | Effect on the current build |
| --- | --- |
| Use PostgreSQL and start with Docker Compose locally | Use one persistent database for development and testing with isolated schemas and logins. Production self-hosting versus a managed provider is undecided. Spring, launchers, staff promotion, integration tests and recovery still use MongoDB. |
| Containerize the stack and use GitHub Actions for CI/CD | Later, run the frontend, Spring and PostgreSQL as separate Compose services. Build the application in GitHub Actions. Spring hosting is open. |
| Host the frontend on Cloudflare Workers with Static Assets | The current Node adapter serves dynamic pages and form actions. Evaluate the Workers runtime and private Spring connectivity before deployment. |
| Use Cloudflare R2, DNS, CDN and TLS | R2 is planned for images. The preview continues to use source illustrations and image links. |
| Send transactional email through Resend and forward incoming mail with Cloudflare Email Routing | Sender setup and account recovery policy remain open. |
| Consider `graperesults.com` for testing only | Replace it before launch. No domain ownership, DNS, email sender or hosting connection is assumed. No provider is configured and the shop sends no email. |

## PostgreSQL rollout

1. The [versioned schema](../database/SCHEMA.md) was applied and verified locally in development and test on 2026-12-26. Regenerate the [SVG diagrams](../database/erd/overview.svg) from the live catalog after schema changes.
2. Migrate existing application behavior to PostgreSQL with fresh data. Verify both cash journeys and recovery before switching. Keep the MongoDB preview separate.
3. Introduce additional features in separately approved increments, including guest checkout with Resend and automatic cart synchronization.

## PostgreSQL acceptance criteria

1. Use separate development and test schemas with fresh synthetic data. Confine automated fixture writes to test. Version the schema and enforce unique identifiers, exact prices, receipt snapshots and optimistic versions.
2. Coordinate storefront and API changes for accounts, catalog, reservations, cancellations and fulfillment. Verify slug routing, UUID lookups and checkout recovery. Enforce checkout uniqueness and stock invariants in database transactions.
3. Repeat the concurrent last-unit, idempotent checkout, stale edit and cancellation versus payment tests against PostgreSQL. Exercise both cash journeys, staff provisioning and database outage recovery.
4. Rehearse PostgreSQL backup, restoration and rollback on an isolated copy. Verify records, constraints, indexes and stock totals. Keep the MongoDB preview separate.

See the [roadmap](../ROADMAP.md) for current status and [operations](../OPERATIONS.md) for the existing MongoDB pilot.
