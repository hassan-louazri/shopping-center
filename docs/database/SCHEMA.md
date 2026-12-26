# Perfumera · PostgreSQL schema

**Baseline 001 · Verified 26 December 2026 on PostgreSQL 18.7.** The [SQL](../../database/001_schema.sql) defines 62 tables, 408 columns, 101 foreign keys and 150 indexes. The isolated `dev` and `test` schemas have identical definitions. The [running storefront](../ARCHITECTURE.md) still uses MongoDB. No customer data, policy rows or sample catalog are installed.

[Full ERD](erd/overview.svg) · [Business decisions](../decisions/002-perfumera.md) · [Operations](../DOCKER.md) · [Verification](../TESTING.md#postgresql-schema) · [Rollout](../ROADMAP.md#next-action)

## Apply and verify

On this workstation run **`./scripts/check-postgres`**. The baseline is already applied. Use the following only for new empty schemas after [provisioning and exporting the connection variables](../DOCKER.md#connect-from-the-host). Run from the repository root. Stop at the first failure.

```bash
(
  set -e
  psql -Xwq -U perfumera_test -v rehearsing=true -f database/tests/integrity.sql
  psql -Xw -U perfumera_test -v target=test -f database/apply.sql
  psql -Xwq -U perfumera_test -v rehearsing=false -f database/tests/integrity.sql
  psql -Xw -U perfumera_dev -v target=dev -f database/apply.sql
  ./scripts/check-postgres
)
```

The rehearsal creates the schema, checks fixtures and prints query plans in one rollback transaction. [apply.sql](../../database/apply.sql) checks the database, PostgreSQL major version, login, role privileges, schema ownership and search path, takes a transaction advisory lock, refuses an occupied schema and commits the baseline atomically per schema. The two logins commit independently. If one fails, investigate that schema and preserve the successful one.

Keep applied migrations immutable. Use a new numbered SQL file for the next change. Verify its starting state, rehearse it and apply it to test before development. The current wrapper is for fresh installations. There is no migration service or automatic downgrade.

## Read the diagrams

Open the [overview SVG](erd/overview.svg) directly in a browser. Select a table to open its detail sheet. Dashed boxes repeat parents from other domains. Each F number is on the referencing side. Its detail row pairs child and parent columns in order. Parallel lines are distinct constraints. For example, a movement always needs an inventory row, and a receipt also matches that row’s cost currency.

| Foundations | Shopping | Fulfillment |
| --- | --- | --- |
| [01 Markets and delivery](erd/markets.svg) | [05 Images and localized copy](erd/media.svg) | [09 Inventory and movements](erd/inventory.svg) |
| [02 Accounts and access](erd/accounts.svg) | [06 Editorial journal](erd/journal.svg) | [10 Shipments and custody](erd/shipments.svg) |
| [03 Catalog and pricing](erd/catalog.svg) | [07 Orders and receipts](erd/orders.svg) | [11 Payments and settlements](erd/payments.svg) |
| [04 Fragrance composition](erd/fragrance.svg) | [08 Promotions and allocations](erd/offers.svg) | [12 Returns and refunds](erd/returns.svg) |

The diagrams show database cardinalities at commit. A receipt needs a contact. An order may have zero lines at the SQL level. Spring must require a nonempty purchase. Optionality describes each foreign key independently, including conditional references such as guest grants and delivery destinations. See the SQL for composite uniqueness, partial indexes and row checks.

Edit the layout in [erd.py](../../database/erd.py). [erd.sql](../../database/erd.sql) reads the live `dev` catalog in a read-only snapshot. Run `python3 database/erd.py` to regenerate all 13 SVGs, then `./scripts/check-postgres` to detect drift. Keep the SVGs with the generator. They contain no row data and use no online renderer.

## Enforcement boundary

The [database constraints](https://www.postgresql.org/docs/18/ddl-constraints.html) protect local facts. The service must perform multi-row work in one transaction. Business examples below describe the intended service behavior.

| Area | PostgreSQL enforces | Future Spring implementation |
| --- | --- | --- |
| Publishing | Unique page and slug, formulation ownership, positive sizes and prices, at most one primary family, typed set components, ready article fields | Require a matching page, primary family, nonempty sets, publishable French copy and market price. Filter drafts, schedules and staff-only material. |
| Identity | One saved address, explicit STAFF grants, unique email and merge key, account or guest ownership, required contact, conditional address and email | Validate inputs, check current role and credential version, merge once, authenticate retries, issue and revoke tracking grants, redact sensitive fields. |
| Checkout | Unique UUIDv4 request, immutable line and discount records, fixed snapshot fields, one code per order and one allocation per line matching its gross less net | Compare original terms before replay. Reprice, resolve eligibility and precedence, compute delivery, cap redemptions and reconcile totals and allocations. |
| Stock and lifecycle | Nonnegative balances, generated availability, cost currency, fixed allocation identity and quantity, movement shape, unique operation keys and event sequences | Lock in stable order, check aggregate stock, bump versions, maintain moving costs and ledgers, authorize transitions, calculate deadlines and release or issue once. |
| Fulfillment | Matching order, origin, line, carrier and currency, completed-sale returns, collected-payment references, one settlement per payment | Check custody and cumulative shipped, returned, paid and refunded amounts under lock. Inspect goods, reconcile remittances and preserve a full event trail. |

## Catalog and journal

### Product identity

| Table | Relationship | Key data and constraints |
| --- | --- | --- |
| `brands` | Optional logo from `images` | Official name, origin country, archive time. |
| `products` | One brand per family | Official family name, optional collection and publication state. Distinguish products within a brand. |
| `product_pages` | One product, optional concentration | Unique, non-null full slug. One page per (product, page kind, concentration). Kinds are fragrance and gift set. A set page has no concentration. |
| `fragrances` | One product, optional concentration | Named formulation, release year, manufacturer audience. Allow several formulations of the same concentration. |
| `product_variants` | One product, optional fragrance belonging to that product | Unique SKU and optional unique barcode. Bottle and refill require a formulation and positive volume in ml. A set can span fragrances. Support featured, draft, published and archived listings. |
| `bundle_components` | Two references to `product_variants` | Unique (bundle, component), positive units per set. No self-reference. Generated discriminators and composite foreign keys reject nested sets. Check nonempty composition before publishing. |
| `product_prices` | One row per (variant, market) | Positive price in the market currency. The listing needs a price to sell in that market. Record changes in the audit log. |

Use a composite reference to keep the formulation and product consistent. Localized display names may repeat. A fragrance can exist without a sellable listing, for example as an inspiration reference.

**Why a page table?** One family can have several concentration pages. Several formulations and sizes can share a page. Storing the full slug once on `product_pages` lets staff retire or replace a formulation without transferring its URL. A set can span several concentrations and still have a page. Staff-only references need no page.

**Page membership.** Use [`UNIQUE NULLS NOT DISTINCT`](https://www.postgresql.org/docs/18/indexes-unique.html) on `(product_id, page_kind, concentration_id)` so two missing concentrations cannot create duplicate pages of the same kind. For bottles and refills, match the product and formulation concentration, including a match between two unspecified concentrations. For gift sets, match the set's product and packaging type regardless of component concentrations. Derive membership from these keys without storing another page reference on each size.

Require a matching page before publishing a variant. Show only published products with published, priced variants in the selected market. Keep sold-out variants visible. Distinguish formulations, packaging and sizes through the selected variant UUID. Never infer a variant from volume alone.

### Fragrance descriptions

| Table | Relationship | Key data and constraints |
| --- | --- | --- |
| `concentrations` | Referenced by fragrances and product pages | Stable code and official name, such as EDP. |
| `perfumers` | Linked through `fragrance_perfumers` | Credited name. People can share a name. |
| `fragrance_perfumers` | (fragrance, perfumer) | A formulation may credit several perfumers. |
| `fragrance_families` | Linked through `fragrance_family_memberships` | Stable code for a scent family such as floral. |
| `fragrance_family_memberships` | (fragrance, family) | One primary family for the existing category filter on published listings. |
| `notes` | Linked through `fragrance_notes` | Stable code for a note such as rose. |
| `fragrance_notes` | (fragrance, note, position) | Top, heart, base or unspecified. Preserve display order. Existing sample descriptions do not establish a note pyramid. |
| `fragrance_inspirations` | Directed pair of fragrances | Optional, staff only, no self-reference. Omit from public responses. |

### Localized text and images

Use one translation per (parent, locale). Support `fr`, `ar` and `en` independently of market. Resolve missing published text in French, then use the official name where applicable. Never fall back to draft content.

| Table | Relationship | Key data and constraints |
| --- | --- | --- |
| `brand_translations` | Brand and locale | Description and optional localized name. |
| `product_translations` | Product and locale | Product story and optional localized name. |
| `fragrance_translations` | Fragrance and locale | Formulation description and display name. |
| `fragrance_family_translations` | Scent family and locale | Localized filter label. |
| `note_translations` | Note and locale | Localized note name. |
| `images` | Referenced by catalog, brand or article | Unique R2 object key. Use synthetic assets for local fixtures. |
| `image_translations` | Image and locale | Alternative text. |
| `catalog_images` | One image and exactly one product, fragrance or variant | Ordered gallery with a unique position per owner. Prefer variant, then formulation, then product. |

### Staff-managed journal

| Table | Relationship | Key data and constraints |
| --- | --- | --- |
| `articles` | Author in `users`, optional cover in `images` | Unique slug, draft, published or archived state, publication instant and edit version. |
| `article_translations` | Article and locale | Title, introduction and body. A translation must be ready before public display. |
| `article_products` | (article, product) | Ordered product links. Offer the family's published pages in the selected market. Exclude archived products. |

Only release a published article once `publish_at` arrives. A draft stays hidden even after the scheduled time. Require publishable French copy. Check state, time and translation readiness on both list and detail reads. The [current journal](../../store-frontend/src/lib/journal.ts) illustrates slugs such as `rose-three-ways`. The future dashboard must authorize staff edits, product links and publication. No external CMS is required.

## Customers and access

| Table | Relationship | Key data and constraints |
| --- | --- | --- |
| `users` | Account root | Unique email for active accounts, full name, phone, password hash, credential version and one role. Use the account UUID for authentication and ownership checks. |
| `addresses` | Zero or one per user via unique `user_id` | Street, city, postal code as text, country code and optional nonsensitive building details. Required only at delivery checkout. |
| `permissions` | Permission directory | Unique action code. ADMIN has all actions. USER has customer access. |
| `staff_permissions` | (staff user, permission) | Explicit grants only. STAFF starts with none. Remove grants on role change and check current access on each protected action. |
| `cart_items` | (user, variant) | Positive quantity. One active cart per customer. Reprice in the selected market. No stock hold. |
| `wishlist_items` | (user, variant) | Time saved. One personal list. |
| `guest_merges` | One user per globally unique browser merge key | Durable claim and merge instant. Prevent a retried or cross-account sign-in from consuming the guest basket twice. |
| `audit_events` | Actor in `users` or identified system action | Action, time, target kind and stable ID, allowlisted changes and reason. No free-form dump of records. |

Guests keep carts and wishlists in the browser. On sign-in, automatically add guest quantities to account quantities for the same variant and take the union of wishlist variants. Recheck current market prices, availability and the [existing limits](../../store-frontend/src/lib/bag.ts#L4) of 20 distinct cart lines and 99 units per line. Notify the buyer of conflicts without silently dropping items. A merge reserves no stock.

Claim a stable key for the browser basket with `INSERT ... ON CONFLICT DO NOTHING RETURNING user_id` in the same transaction as both list writes. Only the successful insert can apply quantities. A new basket needs a new key. Clear the merged browser state only after the account update succeeds. Prevent a later sign-in to a different account from inheriting a previously merged basket. The merge must leave existing orders and their ownership unchanged.

The schema permits an anonymized identity row for ownership and actor references only when role is `USER` and email, name, phone and password hash are all null. Explicitly clear addresses, grants and personal lists in the same transaction. Keep account deletion blocked for accounts with orders until the retention policy and new behavior are approved. Apply the same retention review to order contacts. Exclude email, phone, credentials, tokens and delivery secrets from audit changes. Audit permission and price changes, archival, stock adjustments, refunds and material configuration edits.

## Markets and delivery

| Table | Relationship | Key data and constraints |
| --- | --- | --- |
| `markets` | Root for prices, delivery and promotions | Unique market code, country, currency, time zone, open weekdays, confirmation and pickup limits, attempt limit. Launch with Morocco, MAD and `Africa/Casablanca`. |
| `market_holidays` | (market, local date) | Excluded day and label. |
| `delivery_zones` | One market | Fee and optional free-delivery threshold, nonnegative amounts in the market currency. |
| `delivery_cities` | One zone within a market | Stable city code, name and `is_free_delivery` override. Casablanca starts free. Use a city key at checkout to avoid spelling-dependent pricing. |

Snapshot the destination and fee when placing an order. Moving a city to another zone must leave existing receipts unchanged. Composite foreign keys prevent reinterpreting existing prices, zones, promotions or receipts in a new currency. For expansion, add a market and price it separately. A change of display language cannot change the quote.

The seven bits of `markets.open_weekdays` start with Monday. The default `1111110` opens Monday through Saturday. Exclude configured holidays. Calculate deadlines in local time and persist the resulting instants. Allow two business days from placement and six from pickup readiness under this calendar. Only placed orders and ready pickups carry a non-null `reservation_deadline`. Clear it on confirmation and when a pickup leaves readiness. Store manual extensions with old and new deadlines, actor and reason. Under a same-local-time rule, Friday at 15:00 plus two business days is Monday at 15:00, or Tuesday if Monday is a holiday. Agree on closed-day submissions and closing-time cutoffs before implementation.

## Stock and bundles

| Table | Relationship | Key data and constraints |
| --- | --- | --- |
| `locations` | One market initially per stock location | Stock point code, name and pickup instructions. Begin with one location. |
| `inventory` | (location, physical variant) | Physical, reserved and unavailable quantities, moving average unit cost, cost currency and version. |
| `stock_movements` | One inventory balance, actor and optional order component | Append-only deltas to each balance, event type, time, reason and operation key. A receipt movement includes quantity received, unit cost and optional batch code. |
| `order_item_components` | One order item and one (location, physical variant) | Frozen units per purchased item, quantity allocated, origin, reservation state and historical cost when issued. One component for a normal bottle. One per distinct component of a bundle at the location. |

Manual receipts fit the movement ledger. No supplier or purchase-order tables at launch. Calculate the new weighted average from existing physical value plus incoming value, divided by the new physical quantity. Reservations leave cost unchanged. Preserve the cost of dispatched or collected units when computing historical margins. Store cost currency separately from selling currency. Do not mix currencies in a single average.

**`inventory.available` = physical − reserved − unavailable.** PostgreSQL computes this virtual column on read. All three balances must be nonnegative and the two deductions together cannot exceed physical units. A stock correction appends a compensating movement. Keep balance updates and movement inserts in one transaction.

Suppose a set contains one A and two B. A shopper orders a set plus one loose B. The receipt has two lines. The frozen allocation has three rows. Aggregate demand before writing stock.

| Event | A available | B available | Reason |
| --- | ---: | ---: | --- |
| Opening stock | 4 | 3 | All units sellable |
| Checkout | 3 | 0 | Hold one A and three B |
| Dispatch | 3 | 0 | Decrease physical and reserved together. Four units enter transit. |
| Failed delivery | 3 | 0 | The courier still holds the parcel. |
| Received back | 3 | 0 | Move returned units to physical and unavailable together. |
| Inspection | 4 | 2 | Release one A and two B. One damaged B remains unavailable. |

If only two B were available at checkout, reject the whole order without reserving A. If instead staff edit the set before a pre-dispatch cancellation, release the three B originally reserved exactly once. The set itself never owns a balance. For a single location, its sellable count is the smallest whole number of sets any component can supply.

## Orders and receipts

| Table | Relationship | Key data and constraints |
| --- | --- | --- |
| `orders` | One market, optional account, pickup location when applicable | Unique receipt slug, unique readable reference, buyer kind, guest retry proof digest where required, unique `checkout_request_id` (UUIDv4), method, status, version, currency, original totals, fee, placement time, reservation deadline and pickup instructions. |
| `order_contacts` | Exactly one per order, enforced at commit by the deferred `orders_require_contact` foreign key | Full name and phone snapshot. Require an email address for every guest order, including pickup. For delivery, save the quoted city and postal address independently of the profile. Omit delivery fields on pickup. |
| `delivery_instructions` | At most one per delivery order | Sensitive access notes with a separate removal deadline. Never include them in printouts or permanent history. |
| `guest_order_links` | One guest order per grant | Unique token digest, expiry and revocation. The bearer secret stays out of the database, events and logs. |
| `order_items` | Ordered lines under one order, each linked to a sellable variant | Primary key (order, line number). Save SKU, display name, image reference, quantity, unit price and line net amount. Keep original names and prices after archival. |
| `order_events` | Many per order | Append-only sequence, status before and after, time, actor type, optional account and reason. Include deadline extensions and cancellation requests and their outcomes. |

**Guest tracking.** Validate guest email before reserving stock. After commit, send the private tracking link through Resend to the email captured on the order. If delivery fails, retry the message without placing the order again. Keep the receipt slug separate from the access secret. Matching an account email never attaches a guest order to that account. The suggested link cutoff of 30 days after completion or cancellation still needs confirmation before activation.

Keep a guest checkout retry bound to its original browser or independently verified guest grant. Never use a checkout UUID, email, phone, slug or printed reference by itself as proof of ownership. A guest tracking grant is limited to its order. Define separate authorization for guest actions before launch.

**Checkout boundary.** Verify ownership and check for a matching replay before touching stock or applying today's prices. Reject a reused key with a different buyer or request. For a new sale, recheck the quote, lock the relevant offer and stock rows in a consistent order, check aggregate demand and redemption limits, then commit the order, allocations, movements, discounts and event together. Insert `orders` before `order_contacts` in the same transaction. `orders.subtotal` is gross merchandise. The stored total is subtotal less discount plus delivery. A duplicate-key race must roll back all its work before rechecking the committed receipt. Retain the actual reviewed terms needed to compare retries.

**Lifecycle.** Staff confirm a placed order, prepare it and mark it ready. A customer can cancel directly while placed and request cancellation through readiness. Authorized staff can cancel before handoff to driver or buyer. Serialize cancellation, expiry, extension, dispatch and collection against the same order version. After dispatch, follow shipment custody. A return after completion leaves the original sale intact.

## Promotions and rounding

| Table | Relationship | Key data and constraints |
| --- | --- | --- |
| `promotions` | One market | Product, code or automatic cart offer. Percentage or fixed amount, time window, minimum purchase, redemption limits and unique code within a market where applicable. |
| `promotion_products` | (promotion, product) | Eligible product families for targeted offers. |
| `order_discounts` | (order, promotion) | One recorded use, with a snapshot of kind, label, code where applicable and amount. Limit each order to one code. Count uses per order, never per item. |
| `order_item_discounts` | At most one per order item, linked to a discount on the same order | Original allocated amount. Eligible line allocations sum to the recorded use. A composite foreign key matches the positive allocation to the line’s generated discount. |

1. Price the quoted units in their market. Apply at most one merchandise discount to any line. Apply product offers first, then a code on eligible regular-priced items, then automatic offers on remaining eligible lines. Decide ties within an offer type deterministically before activating overlapping promotions.
2. Allocate a shared discount in proportion to eligible gross amounts. Work in integer cents. Assign leftover cents by descending fractional remainder, breaking ties by original line number. Save each allocation.
3. Waive the delivery fee when discounted merchandise reaches or exceeds the zone threshold. Free cities always pay zero delivery. Save the charged fee and total independently of subsequent promotions or zone changes.
4. For a partial return, calculate the cumulative net amount due for the total quantity returned on that line, less any previous refund for those units. Use a fixed cent rounding rule so returning every unit in separate requests refunds exactly the original line net.

**Example.** A set costs 600 MAD and a loose bottle costs 400 MAD. A 10% code gives discounts of 60 and 40 MAD. The 900 MAD net subtotal qualifies at a 900 MAD threshold and incurs the zone fee at a 950 MAD threshold. Casablanca pays zero in both cases. Returning only the loose bottle refunds 360 MAD in merchandise. The remaining set keeps its discount and can only be returned whole. Delivery-fee refunds require a separate policy.

For a 1.00 MAD shared discount across three equally priced lines, store 0.34, 0.33 and 0.33 MAD in line order. Replaying checkout must produce those same amounts even after the offer expires.

## Shipments, payments and returns

| Table | Relationship | Key data and constraints |
| --- | --- | --- |
| `carriers` | External courier directory | Name, active flag and delivery attempt policy override. |
| `shipments` | One delivery order, origin location and either shop driver or carrier at dispatch | Readable reference, tracking reference, status, dispatch time and actual delivery cost. One shipment initially in the application. The database permits multiple per order. |
| `shipment_items` | (shipment, order item component) | Quantity sent. Must belong to the same order and origin. Check cumulative units across shipments. |
| `shipment_events` | Ordered events per shipment | Time, actor, status, custody, attempt, failure reason and override reason. Manual updates initially. |
| `payments` | One order, optional collecting shipment | Method, amount, currency, state, unique operation key, collection time and operator. Initially full cash collection at pickup or delivery. |
| `carrier_settlements` | One external carrier | Reference, currency, reporting period, funds received and settlement state. |
| `settlement_items` | Settlement linked to a collected courier payment | Record gross collected, fee and net, matching carrier and currency. The payment primary key allows at most one settlement. |
| `returns` | One completed order per return | Reference, request time, reason, state and decision. Allow multiple partial returns. |
| `return_items` | (return, original order item) | Requested, accepted and received units, inspection outcome and merchandise amount. Check same order and remaining returnable quantity. |
| `refunds` | Original payment and related return where applicable | Reference, method, currency, amount, reason, operator, state, operation key and time. Reconcile refund amounts with accepted return items. |

A fully discounted order with free delivery can total zero. Payments require a positive amount. Define the zero-balance handoff before enabling such offers.

**Keep three separate facts.** Proof of delivery closes transit. Collecting cash settles the customer balance. Courier remittance settles the carrier balance. For 500 MAD collected and a 30 MAD courier fee, 470 MAD remains due from the courier until it remits. The customer may have paid zero delivery fees in Casablanca.

**Two ways back.** An undelivered parcel stays with the driver or carrier through a retry or return journey. Record each failure. Default to two attempts for an unreachable customer, with override. Refusal or an invalid destination can trigger an immediate return. For a completed sale, record the customer's full or partial return against the sold lines. In both cases, inspect received units before resale. Post each physical event once, including the individual components of a returned set.

A cash or bank-transfer refund references the payment. Lock the payment and relevant sale lines while checking cumulative refunded and pending amounts. Prevent concurrent refunds from exceeding either the captured payment or the returnable amount. Maintain the original receipt. No exchanges, store credit or loyalty balances in this scope.

## Migration notes

### Identifiers and browser URLs

Start with fresh PostgreSQL fixtures. Leave the MongoDB databases and files untouched. No old account, product, order or checkout keys need mapping. Keep preview session, cart, saved-item and checkout cookies separate from the new shop so stale keys cannot submit a purchase. Seed explicit synthetic prices in MAD.

| Purpose | Identifier | Example or use |
| --- | --- | --- |
| Browser navigation | One stable slug per page, unique within its route | `/product/ward-atlas-eau-de-parfum` and `/journal/rose_three_ways` |
| Database and private API | Principal record UUIDv7 | Spring can look up a specific variant at a UUID-based resource path. The storefront resolves a product slug server-side. |
| Inventory | SKU | `WARD-EDP-050` identifies a particular bottle. A bag uses the variant UUID. |
| Checkout retry | Frontend-generated UUIDv4 | Submit `requestId` in the checkout body. Store it independently as `orders.checkout_request_id`. |
| Communication | Human-readable business reference | Show `ORD-2026-000142` on the receipt and staff desk. Keep the reference out of the slug. |

**Slug rule.** Validate the entire decoded segment. Allow at most 120 characters, using only lowercase ASCII letters (`a` through `z`), `-` and `_`, with at least one letter. Reject uppercase letters, non-ASCII characters, digits (including encoded digits such as `%32`), spaces and other punctuation. Keep the same rule in routing, the API and PostgreSQL. The [bag ID validator](../../store-frontend/src/lib/bag.ts#L7) permits capitals and digits and remains separate. Resolve collisions with descriptive words and keep published slugs reserved after archival.

**Display names.** The slug rules apply only to the slug. Official and localized names have their own validation and can include Arabic script, accents, capitals, spaces, punctuation and digits. For example, the page at `/product/rose-d-ete-eau-de-parfum` can display “Rose d’été” in French and “وردة الصيف” in Arabic.

**Product route.** Use `/product/<slug>` for fragrances and gift sets. For example, `/product/ward-atlas-eau-de-parfum` and `/product/ward-atlas-eau-de-toilette` are separate pages. Look up the entire slug in `product_pages`. Never split on hyphens or infer concentration from the spelling. A shorter editorial slug such as `ward-atlas-edp` is valid. Renaming a product or concentration leaves its URL unchanged. A private receipt uses its own opaque lowercase slug.

**Lookup and access.** Require a slug for every published page. Enforce uniqueness per route with deterministic `C` collation. PostgreSQL [indexes unique constraints automatically](https://www.postgresql.org/docs/18/indexes-unique.html). Resolve a slug with a bound equality parameter in the query that loads the page. A [LIKE pattern](https://www.postgresql.org/docs/18/functions-matching.html) would treat the underscore in `ward_atlas` as a wildcard and could match `ward-atlas`. Check publication status on public reads. For every receipt read or action, verify ownership, staff permissions or a valid order-specific grant. A slug alone grants no access. Preserve [private, no-store responses](../../store-frontend/src/hooks.server.ts#L15) and keep private pages out of shared caches.

**Checkout recovery.** Today the [checkout service](../../store-backend/src/main/java/com/storebackend/service/OrderService.java#L108) derives the order ID from the retry key, and the [storefront redirect](../../store-frontend/src/routes/checkout/+page.server.ts#L12) exposes it in the address bar. Replace both that redirect and the recovery lookup. Reuse the original key in an authenticated request body after a lost response. Check the original buyer and purchase details before returning the existing receipt, even if stock has since sold out. Return a conflict on a mismatched replay. Redirect to the authorized receipt by slug. A new intended purchase gets a new key.

**Coordinated changes.** Update [product links](../../store-frontend/src/lib/catalog.ts#L57), [order links](../../store-frontend/src/lib/OrderList.svelte#L15), route loaders, form actions, sign-in return paths and receipt displays together. Check guest ownership and new statuses in the [order model](../../store-frontend/src/lib/orders.ts). Preserve stale-edit protection when product, price and inventory move into separate tables.

### Checks, types and retention

- `entity_id` is a UUID domain that accepts only [version 7](https://www.postgresql.org/docs/18/functions-uuid.html) for non-null values. Principal IDs default to `uuidv7()`. The independent checkout key requires v4. Business references are unique within their tables. Neither they nor slugs authorize access.
- `amount` is nonnegative finite `numeric(19,2)`. `unit_cost` is nonnegative finite `numeric(19,6)`. Validate before binding because [PostgreSQL rounds to the declared scale](https://www.postgresql.org/docs/18/datatype-numeric.html). Keep web prices and fees within safe integer cents. A settlement net is signed gross less fees.
- Country and currency domains use uppercase `varchar(2)` and `varchar(3)`. Languages use `ar`, `fr` or `en`. Use UTC sessions for `timestamptz` and market-local `date` holidays. Validate real country, currency and zone identifiers in the service. Active email uniqueness preserves exact equality. Decide on normalization before account migration.
- Default `NO ACTION` preserves references. Cascades are limited to dependent data such as translations, composition links, grants and lists. History tables reject changes through triggers. Update orders only through lifecycle fields. Avoid whole-row ORM writes that resubmit protected columns. The local owners can alter DDL. Give production writers narrower privileges.
- `edit_version` is a nonnegative bigint starting at zero. The writer must compare and advance it. A plain update does not detect stale input. Lock the order for transitions and the relevant promotion, inventory, payment and return rows in a consistent order. Use a stable operation key per ledger entry. Only the posting transaction can ensure balance changes and matching movements commit together.

For example, reserve each aggregated quantity with a conditional update. Bind parameters and require one returned row per expected balance. Roll back the **whole** checkout on a missing row or conflict.

```sql
UPDATE inventory
SET reserved = reserved + $1, version = version + 1
WHERE location_id = $2 AND variant_id = $3 AND version = $4
  AND $1 > 0 AND available >= $1
RETURNING version, available;
```

## Review checks

The [database checks](../TESTING.md#postgresql-schema) exercise the storage rules. Keep these end-to-end scenarios for the future application migration.

| Scenario | Required result |
| --- | --- |
| Choose 50 ml and 100 ml of one concentration, then switch concentrations | Sizes share one full slug and have independent variant UUIDs, prices and stock. Changing concentration changes the slug. An unpublished combination stays hidden. Two formulations of the same concentration share a page. |
| Retire the original formulation's last size while a second formulation remains on sale | The existing URL still loads the remaining listing. Reject a duplicate slug or a second slug for the same group. A mixed gift set resolves independently. |
| Check out as a guest for delivery or pickup | Missing email prevents checkout. Only the email captured for this order receives the link. A failed send and retry leave exactly one order and reservation. |
| Sign in with two units in the guest cart and one identical unit in the account | The account holds three units and one copy of each saved variant, even after a retry. Show price, availability and quantity conflicts. Switching accounts does not repeat the merge. |
| Visit a product, journal article and private receipt, including after sign-in | `ward_atlas` and `ward-atlas` resolve independently. Accept 120 lowercase letters and reject 121. Reject `Ward`, `éclat`, `ward-2`, `ward%32` and `_-`. Neither the resource UUID nor the checkout key appears in the browser URL or redirect chain. |
| Request a private receipt with a valid slug | A different customer and an expired guest grant cannot read the receipt or change the order. A cached response cannot bypass authorization. |
| Retry after losing the checkout response, including the last unit | One receipt, one stock hold, no second redemption. A different owner or payload cannot claim it. |
| Two buyers compete for a bottle used by a bundle | At most one consumes the last unit. A rejected multi-item sale leaves no partial holds. |
| A stale edit, cancellation, manual extension or payment races expiry | Exactly one eligible transition commits for the version. Never restore or collect twice. |
| A profile, price, bundle, promotion or carrier fee changes | Receipt amounts, stock allocations and earlier settlement facts remain unchanged. Sensitive instructions stay private. |
| Scheduled journal story with a draft translation | No public preview before the due instant. Afterward use only released content with French fallback. |
| Fresh installation and recovery | Apply the same approved schema to isolated `dev` and `test`. Test role isolation, restore to an independent instance, compare constraints, balances and receipts, then rehearse rollback. |

Reuse the [existing inventory regression cases](../../store-backend/src/test/java/com/storebackend/orderTests/OrderInventoryIntegrationTest.java) and [browser acceptance suite](../TESTING.md) during the [staged rollout](../decisions/002-perfumera.md#postgresql-rollout). Confirm policy values such as guest link lifetime, data retention, delivery amounts and returns before launching the corresponding features. No hosting, persistence library or migration tool is selected by this document.
