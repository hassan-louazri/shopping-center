# Verifying the shop

Run `./scripts/check` from the repository root with development stopped. Use the prerequisites in [setup](../README.md#start-locally). On a warm Linux x86-64 checkout the full check takes about three minutes. Initial downloads, CPU and disk speed affect this. The [CI workflow](../.github/workflows/check.yml) uses the same command. Local success does not assert a hosted workflow ran.

## What the complete check verifies

1. Verify pinned tool archives on installation, install locked npm dependencies, type-check Svelte and TypeScript, run Node tests and build the adapter output. Install the Playwright Chromium headless shell using its cache.
2. Start a private single-node replica set on `127.0.0.1:27079`. Check the process ID and replica set membership before seeding a fresh `shop_test_` database. Maven runs unit, MVC, authorization, configuration and real transaction tests. Each integration suite uses its own database.
3. Inspect the executable jar for key material and test security classes. Start Spring in the prod profile on port 18080 with temporary test keys, EUR, a 4.50 delivery fee and `SHOP_DELIVERY_COUNTRIES=MA,FR,JP`. The list is a test fixture. Check liveness and readiness. Run the built Node server on port 15173.
4. Drive the shop in Chromium. Check discovery, saved items, registration and sign-in, profile updates, customer and staff permissions, delivery, pickup, printable receipts, cancellation, duplicate prevention, stale edits, last-unit inventory, narrow screens, keyboard navigation and automated accessibility. The customer and operator run in separate contexts for handoff. Stop the test database. Expect Spring liveness to stay up and both readiness endpoints to return 503. Restart MongoDB and check the shop recovers. Stop Spring and check the storefront response and order guidance during an API outage.
5. With writers stopped, dump the test database to a compressed in-memory archive. Restore it to a fresh namespace and compare BSON documents and indexes for every collection. Clean up both test databases on success. Stop only services owned by the launcher.

The launcher clears inherited `SPRING_*` settings in its own process and starts its local API with classpath configuration. The full check uses no public shop or development database. It may leave synthetic data after an interrupted run. A fresh run uses a unique database name. Development data in `.shop/dev/db` persists. Never point integration tests at customer infrastructure. PostgreSQL, Cloudflare and Resend are outside this drill.

## PostgreSQL schema

Run **`./scripts/check-postgres`** at the repository root. It takes about 2 seconds locally with PostgreSQL running. Use the [two local logins](DOCKER.md#connect-from-the-host), Bash, PostgreSQL 18 client tools and Python 3.10+ with the standard library. No installation, application processes or Docker administrator access are required for these checks.

1. [Catalog checks](../database/tests/catalog.sql) validate targets, ownership, constraints, triggers, indexes and cross-schema denial. Schema-only dumps must match after normalizing schema and owner names, random dump guards and [server-generated attribute versions](https://www.postgresql.org/message-id/E1xQQFr-000000003OT-3txh%40gemulon.postgresql.org) emitted by the older 18.3 client.
2. [Integrity tests](../database/tests/integrity.sql) write synthetic rows to every table in `test`. They check SQLSTATEs for invalid data, compare frozen receipts and allocations, exercise guest pickup, delivery, discounts, dispatch, collection, remittance, returns and refunds, force deferred checks and roll back.
3. [Concurrent sessions](../database/tests/races.py) wait for real blocking before releasing the first writer. Last-unit reservation, duplicate checkout and confirmation versus expiry must each have one winner. These tests commit uniquely tagged fixtures for visibility and remove only their own rows. An interrupted process can leave `race-` fixtures. Inspect them before any cleanup. Run one suite at a time.
4. [The ERD checker](../database/erd.py) regenerates in memory and compares every SVG with the live schema, including links and column membership. Run `python3 database/erd.py` after an intentional schema change.

During the [empty-schema rehearsal](database/SCHEMA.md#apply-and-verify), [query plans](../database/tests/plans.sql) used 10,000 orders, 5,000 articles and 5,000 settlements. The planner chose indexes for buyer history, staff queue, deadlines, receipt slug, checkout retry, active allocations, carrier balances, article slug and scheduled publication. Recheck with representative workloads before tuning.

The suite verifies database behavior and example SQL transactions. It cannot prove Spring authorization, promotion ordering, cumulative refund limits, browser recovery or production capacity. A populated restore to an independent instance remains part of [migration acceptance](decisions/002-perfumera.md#postgresql-acceptance-criteria).

## Perfumera preview

1. On the first local start, check that [Shop all](http://127.0.0.1:5173/shop) shows 12 perfumes across four scent families. Search for `Rose`. The three results should include Ward Atlas at €58 for 50 ml. Open the illustration or title and check the €116 per 100 ml comparison.
2. Follow a journal article to its scent family. Save a bottle, add two different perfumes to the bag and check the total against the bottle prices. Use a fresh test account in `perfumera_dev`.
3. In the shop desk, try a free-form description and the [optional format](../store-frontend/README.md#perfume-descriptions). Check the comparison appears only when the size is explicit. Use a distinct listing for each bottle size.

The [seed test](../store-frontend/tests/demo.test.ts) checks database names and repeat starts. [Catalog tests](../store-frontend/tests/catalog.test.ts) check unit pricing and malformed headings. The browser suite checks isolation from old demo cookies, image links, sold-out descriptions, mobile search and both cash flows.

## Checkout reliability regressions

- [Checkout](../store-frontend/tests/browser/checkout.spec.ts) simulates a committed sale with the response lost by restoring pre-submit cookies. Sign out, change users and return to the buyer. Only the buyer recovers the original receipt. Check profile isolation, address changes during method switches, the public delivery list and rejection of a modified country selector.
- [Shopping](../store-frontend/tests/browser/catalog.spec.ts) covers stale tabs, overlapping additions and saves, and a browser without Web Locks. The final assertions read the persisted bag or saved list.
- [Transactional delivery](../store-backend/src/test/java/com/storebackend/orderTests/OrderInventoryIntegrationTest.java) verifies a rejected country leaves stock and the checkout ID available for pickup. [Configuration tests](../store-backend/src/test/java/com/storebackend/config/DeliveryCountriesTest.java) cover invalid lists, unrestricted countries and aliases.

## Narrow checks

For the frontend from the root, with the launcher stopped, run

```bash
cd store-frontend
npm ci
npm run check
npm test
npm run build
```

For the backend on Linux x86-64 from a new shell at the root, run

```bash
./scripts/bootstrap
export JAVA_HOME="$PWD/.shop/tools/jdk"
export PATH="$JAVA_HOME/bin:$PWD/.shop/tools/maven/bin:$PATH"
mvn -f store-backend/pom.xml -Dmaven.repo.local="$PWD/.shop/maven-repository" \
  -Dtest=ApiValidationTest,OrderServiceTest,JwtSecurityTest test
```

Maven alone skips the database suite without `ORDER_TEST_MONGODB_URI`. See [transaction testing](../store-backend/ORDERS.md#verify). Use the root verification script for browser tests. It sets up the required isolated data, ports and application configuration. Playwright refuses the development ports and non-test databases before collecting tests.

## Manual acceptance

1. Follow [Try a sale](../README.md#try-a-sale) in two browser profiles. Verify a non-staff user cannot see the desk. Check that a paid order leaves the open queue and remains in both histories.
2. Add a test product with stock one. Reserve it for pickup. Verify staff see zero available units and cannot delete the product. Cancel before cash collection and confirm one unit returns.
3. Change a price from another tab and try a stale stock update. Verify that confirmation requires a fresh review. Check the five-minute session timeout and change accounts in another tab. A stale profile or checkout must discard the previous buyer’s data. Remove staff privileges and verify the next authenticated request returns to sign-in.
4. Test the small-screen menu, search and checkout by keyboard. Check zoom, reduced motion, visible focus, form errors and the print preview. Include assistive technology and other supported browsers in a live pilot review. The automated suite checks only Chromium.
5. Review printed receipts as customer data. Check the payment time against your cash log. Simulate downtime and follow the [recovery procedure](OPERATIONS.md#backup-and-recovery) in staging.

## Diagnostics

Startup logs are `.shop/dev/{api,web,mongo}.log` and `.shop/test/{api,web,mongo}.log`. Maven reports go to `store-backend/target/surefire-reports/`. Browser failure reports go to `store-frontend/test-results/`. These locations are local and ignored. Keep logs private and redact customer information and credentials before sharing diagnostics.

If a check fails, use the first failing assertion or startup exception. Review process and port ownership before retrying. A busy checkout indicates another launch is using the build outputs. Wait for it to finish or stop it with Ctrl+C. Never discard a database or remove its lock file to bypass a startup failure.

Keep the workstation awake during browser tests. One local run paused for over 11 minutes mid-scenario. The operator's five-minute session expired and the next edit correctly redirected to sign-in. The unchanged suite passed on an uninterrupted run. For real orders, verify the latest receipt before retrying any interrupted action.
