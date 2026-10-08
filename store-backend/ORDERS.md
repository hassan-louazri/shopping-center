# Orders and inventory

Orders use database prices and a server-configured flat shipping charge:

```sh
export ORDER_SHIPPING_COST=1.25
```

The default is `0.00`. Prices and charges must be nonnegative two-decimal money
values (product prices must be positive). Prices, subtotals and shipping charges
use `BigDecimal` and BSON Decimal128; totals that cannot be represented exactly
are rejected rather than rounded. Order `total` is subtotal plus shipping.
Client `subtotal`, `shippingCost` and `total` fields are ignored.

## Requests and access

`POST /api/v1/orders` accepts a user ID and a nonempty product-ID/quantity map:

```json
{"user":"user-id","products":{"product-id":2}}
```

The user and every product must exist. IDs must be nonblank, and product IDs
cannot contain dots or start with `$`. Quantities must be positive JSON integers
within the Java integer range; fractional quantities are rejected. Stock must
cover the additional units reserved. Out-of-stock products may remain in the
catalog with quantity zero.

`GET /api/v1/orders/{id}`, `PUT /api/v1/orders/{id}` and
`DELETE /api/v1/orders/{id}` require the owner with `USER` authority or an `ADMIN`.
Creation for another user requires `ADMIN`. Ownership is also enforced in the
order service, before any mutation. Product creation, editing and deletion
require `ADMIN`; authenticated catalog reads retain their existing behavior.

`PUT` replaces the basket and recalculates every line at current database prices
and the configured shipping charge. Include the order's current `version`:

```json
{"user":"user-id","products":{"product-id":3},"version":0}
```

An order cannot be transferred to another user. `DELETE` cancels it, retains the
record with status `CANCELLED`, and restores stock exactly once. Repeated
cancellation is harmless; cancelled orders cannot be replaced. Successful
creation returns 201, replacement 200, and cancellation 204.

Product `PUT` still sets the available stock count, but must include the current
product `version` returned by GET. A stale version produces 409 and cannot reset
stock consumed by checkout. For an old product with a missing version, send
`null` (or omit it) once; its first mutation creates the version. Products reserved
by `PLACED` orders cannot be deleted until those orders are cancelled.

## Atomicity and deployment

Order insertion/replacement/cancellation and every corresponding inventory change
commit in one MongoDB transaction, with snapshot reads and majority writes.
Inventory updates use conditional `$inc`, including a stock-range check and
version increment. Order saves use optimistic versions. Product updates and
deletion participate in transactions, so they conflict with concurrent checkout.
There is no process-local lock or partial-update fallback.

Configure a transaction-capable replica set (or supported sharded cluster),
include `replicaSet` in `spring.data.mongodb.uri`, and provision the `users`,
`products` and `orders` collections before use. Standalone MongoDB cannot support
these multi-document mutations. See the [MongoDB transaction requirements](https://www.mongodb.com/docs/manual/data-modeling/enforce-consistency/transactions/).

Invalid input returns 400; missing orders return 404; insufficient stock, stale
versions, and confirmed transaction conflicts return 409. Database/transaction
unavailability or an unknown commit outcome returns 503. The server does not
automatically replay a whole transaction after an uncertain commit: check the
existing orders before resubmitting a creation request. HTTP request idempotency
keys are not part of this change.

Legacy orders lack a status and never reserved inventory under the old code.
They remain readable but cannot be replaced or cancelled. Do not mark them
`PLACED` without separately reconciling their inventory; no migration is automated.
Old numeric product/order prices remain readable, and new money writes use
Decimal128. Authentication, RSA key configuration and user-management logic are
unchanged.

## Tests

Use JDK 17. Unit/MVC tests run without MongoDB:

```sh
mvn -o -Dtest=OrderServiceTest,OrderSecurityTest,OrderControllerTest,ProductServiceTest,ProductControllerTest test
```

The real rollback/concurrency tests require an explicitly selected disposable
replica set. They create and drop only a unique `order-inventory-test-<UUID>`
database; they do not drop the database named in the connection URI:

```sh
export ORDER_TEST_MONGODB_URI='mongodb://127.0.0.1:27017/?replicaSet=rs0'
mvn -o -Dtest=OrderInventoryIntegrationTest test
mvn -o clean verify
```

Without this variable, the integration class is skipped. In this environment,
Mockito uses the existing Byte Buddy 1.14.10 startup agent, as described in
[JWT_KEYS.md](JWT_KEYS.md), without changing project dependencies.

Verification: **184 tests passed**, with no failures, errors or skipped tests;
`clean verify` built the executable JAR. This includes **16 real-MongoDB tests**
for rollback, decimal precision, stock overflow, concurrent checkout, competing
replacements, repeated cancellation, and product edits/deletion racing with
checkout. Packaged HTTP checks under the default profile with external RSA files
also passed for creation, replacement, cancellation, pricing, ownership,
inventory permissions, version conflicts and fractional-quantity rejection.
The quantity regression loads the production MVC configuration so the actual
message converters enforce the integer policy. Dependencies, authentication,
RSA loading and user-management service logic were unchanged in this task.
