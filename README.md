# Perfumera

Perfumera is a single-shop perfume storefront inspired by North Africa and the Middle East. Browse four scent families, compare bottle prices, read the journal and pay in cash at delivery or pickup. Spring Boot owns accounts, catalog, inventory and order transactions. SvelteKit renders the shop.

**Local preview only.** The sample perfumes, prices and journal are fictional. The running shop uses a MongoDB replica set. The [PostgreSQL schema](docs/database/SCHEMA.md) is verified locally. Application migration is [next](docs/ROADMAP.md#next-action). The launch market is Morocco with MAD pricing. The preview still defaults to EUR. Spring and production database hosting remain open.

## Start locally

Use Bash 4.3+, Node.js 22.17+ with npm, curl, tar, gzip and sha256sum on Linux x86-64. From the repository root run

```bash
./scripts/dev
```

Open [127.0.0.1:5173](http://127.0.0.1:5173). Ctrl+C stops the web process, API and database. The initial run downloads checksum-pinned JDK 17, Maven 3.9 and MongoDB 8 archives and installs locked npm and Maven dependencies. These need network access. Subsequent runs reuse the tools and keep local orders in `.shop/dev/db`. Nothing installs system-wide. The launcher binds to loopback only. Use a trusted workstation and synthetic data. It uses a single-node replica set for transactions, no database authentication and a new JWT key on every restart.

| Service | Development | Verification |
| --- | --- | --- |
| Storefront | 5173 | 15173 |
| Spring | 8080 | 18080 |
| MongoDB | 27078 | 27079 |

On another platform, supply Java 17, Maven 3.9+, MongoDB 8 and Bash with `wait -n` in PATH. Verification also needs MongoDB Database Tools with `mongodump` and `mongorestore`. The automatic installer targets Linux x86-64. Logs and Java tools live in `.shop/`. npm and Playwright also use their normal caches. A fresh checkout uses original vector illustrations. Place licensed local images in `store-frontend/static/images/` before startup or building.

Development defaults to EUR, unrestricted countries, free delivery and pickup by appointment. To try a flat fee, delivery to two countries and different pickup instructions, run

```bash
SHOP_DELIVERY_COUNTRIES=MA,FR ORDER_SHIPPING_COST=4.50 SHOP_PICKUP='Collect at the front desk' ./scripts/dev
```

Open [Delivery & pickup](http://127.0.0.1:5173/delivery) and expand **Where we deliver**. The example allows Morocco and France. Set your own two-letter country codes before taking orders. This setting cannot restrict cities or postal codes.

The first start seeds 12 perfumes in `perfumera_dev`. Later starts preserve your edits. If you used the previous demo, create a new test account. Its `shop_dev` database remains separate in the same data directory. No old accounts, staff roles, orders, bags or saved items carry over. Keep the directory intact.

Use a fresh database for a different currency. Changing `SHOP_CURRENCY` reinterprets existing product prices without converting them.

## Try a sale

1. Register a shop operator at [Create account](http://127.0.0.1:5173/sign-in?create=1). Use a test email and a fresh password.
2. Leave the shop running. In a second terminal run `./scripts/admin` and enter that exact email. The command checks the local database process before granting the role. Sign out and back in to obtain staff permissions.
3. In a private window, shop as a separate customer. Add Ward Atlas and Zahr Neroli. Choose checkout and register. The bag survives registration. On a fresh demo, one of each totals €100 for pickup. You can also choose home delivery.
4. Open [Shop desk](http://127.0.0.1:5173/admin) in the staff window. Refresh the queue, open the order, arrange handoff by phone, start preparing and mark it ready.
5. Confirm cash only after collecting it and handing over the goods. The order moves to Completed. Refresh the customer receipt to see the payment time. Use **Print order** for a paper copy.

No online card processing or automatic calls, texts or emails are configured. Use a new test checkout to try cancellation. Sessions last five minutes. If prompted, sign in again with the same account. The browser keeps the bag and returns you to the selected checkout method. Review the details again before submitting. Switching between delivery and pickup in the same checkout preserves address edits with JavaScript enabled. Reloading the page or signing in again discards unsaved text. If you lose confirmation, check **My orders** or reopen the unchanged bag with the same account before editing it. Staff should check the latest order status before repeating a payment action.

Use **Shop desk → Products** to add stock, publish or edit perfumes and choose featured bottles. A new category becomes a scent family in the shop filters. Zero stock keeps a sold-out listing visible. Removal needs confirmation and is blocked while any open order reserves the product. Reload a stale edit before retrying.

For a bottle price comparison, start the description with these two lines and add the story below them.

```text
Eau de parfum · 50 ml
Rose · Pink pepper · Musk
```

The card shows the size and notes. The detail page shows the price per 100 ml alongside the bottle price. Free-form descriptions work too. See the [format and supported concentrations](store-frontend/README.md#perfume-descriptions).

## Verify

Stop the development processes first so the builds have exclusive use of the output directories.

```bash
./scripts/check
```

This runs type, unit, database, packaging, browser, outage and restore checks. The test database, logs and ports are separate. If the browser reports missing shared libraries, use a supported Linux CI image or workstation with Chromium runtime libraries. For troubleshooting and focused checks see [Testing](docs/TESTING.md).

Verify PostgreSQL separately with `./scripts/check-postgres`. See [local access](docs/DOCKER.md) and the [entity-relationship diagram](docs/database/erd/overview.svg). The preview and `./scripts/check` still use MongoDB.

## Developer guides

[Delivery status](docs/ROADMAP.md) · [Engineering handoff and commit history](docs/HANDOFF.md) · [Architecture](docs/ARCHITECTURE.md) · [Platform decision](docs/decisions/001-platform.md) · [HTTP API](docs/API.md) · [Web development](store-frontend/README.md) · [Operations and recovery](docs/OPERATIONS.md)
