# Orders and inventory

Use [checkout and fulfillment](../docs/API.md#checkout-and-receipts) for new clients. The [sale lifecycle](../docs/ARCHITECTURE.md#a-sale-from-click-to-cash) explains the buyer and staff workflows. This note covers the rules that must survive server changes.

## Reservation and payment

- A checkout is one MongoDB transaction. It validates the reviewed quote against the current catalog and configuration, writes the owning account, conditionally reserves each product and inserts the order. Every write rolls back on a rejected quote.
- Product quantity means **available to sell**. Payment never reduces stock a second time. Cancellation increases stock once and preserves the order. Staff cannot remove a listing with an active reservation.
- The order stores contact, handoff and product snapshots. Editing a product or profile leaves existing receipts alone. Confirmation of the full cash amount and completion are one versioned write. The private staff ID stays in MongoDB.
- Product changes and order transitions check the submitted version. On 409, read the latest version and inspect the change. A stale stock count must never overwrite a reservation. For a product with no stored version, send a null version on the first edit or `version=legacy` on deletion.
- Use one UUID v4 per reviewed checkout. The primary key is `co-` plus that UUID. On an uncertain 503, check the order first. An identical replay for the same buyer can retrieve the committed receipt. Never issue a new key just because a response timed out.

## Storage

[InventoryTransactionConfig](src/main/java/com/storebackend/config/InventoryTransactionConfig.java) uses primary snapshot reads and majority writes. The database must support transactions. Use a replica set with `replicaSet` in `SPRING_MONGODB_URI`. Standalone MongoDB cannot commit these changes. The readiness probe checks the server topology and writability. A successful probe does not prove permissions, so place and cancel a test order before opening a new environment.

Both account deletion and checkout write the same user document. This prevents deletion from racing an order into existence without an owner. A stored order, including a cancellation, blocks account deletion. The `ordersPlaced` counter is a write guard. Use order records for reporting.

For new delivery checkouts Spring enforces the [delivery country setting](../docs/OPERATIONS.md#production-configuration) before recording the order or reserving inventory. Pickup and replay of a matching receipt are unaffected. The operator still confirms the address by phone.

MongoDB stores new monetary fields as Decimal128. Java uses BigDecimal and rejects values that would require fractional-cent rounding. Both new catalog prices and the configured delivery fee are capped at 9,999,999.99. Together with checkout quantity limits, this keeps the web quote within safe integer cents. Total equals subtotal plus one flat delivery fee, or subtotal alone at pickup.

Available stock is an integer. Reservations update it with conditional increments and a version bump in sorted product-ID order. The service checks both overselling and integer overflow on release.

## Original API clients and existing records

The original `POST /api/v1/orders` accepts `{"user":"user-id","products":{"product-id":2}}` and returns 201. Owners can create their own orders. Administrators can create for other users. Each product must exist, and each quantity must be a positive integer. Product IDs cannot contain dots or begin with a dollar sign. The API calculates prices and the delivery fee. This path has no checkout UUID and no handoff or payment information. Use the checkout endpoint for a sale the shop can fulfill.

An owner or administrator can replace an original placed basket via `PUT /api/v1/orders/{id}` by sending its user, replacement products and current version. This recalculates prices and adjusts stock by the difference. An order cannot be transferred. A checkout receipt cannot be replaced. `DELETE` cancels a placed order, returns 204 and is harmless on a previously cancelled order. Staff use a status change for later cancellation before payment.

Older records without status are read-only. Their inventory was never reserved. Reconcile those records manually before considering a migration. Legacy numeric prices remain readable. Check existing product IDs, unique names, emails, prices and inventory against the [API limits](../docs/API.md) before rollout. No production migration runs automatically.

## Verify

From the root run `./scripts/check`. For a focused run in `store-backend` with Maven and a disposable replica set, use

```bash
ORDER_TEST_MONGODB_URI='mongodb://127.0.0.1:27017/?replicaSet=rs0' \
  mvn -Dtest=OrderInventoryIntegrationTest test
```

The integration class creates a UUID-named database, clears its own fixtures between tests and removes only that database afterward. It is skipped when `ORDER_TEST_MONGODB_URI` is absent. Do not point it at a customer cluster.
