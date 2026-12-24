# Delivery plan

The first release serves one shop with many physical products. Customers pay at delivery or collection. The proof of a sale is a customer receipt, a shop handoff, an accurate stock count and a recorded cash payment.

| Stage | State | Acceptance evidence |
| --- | --- | --- |
| 1. Stabilize | API verified | Original backend 259 tests including 16 MongoDB cases. A new failing catalog access test reproduced the 401. All 32 focused checks passed after the fix. A packaged API smoke test verified registration, login, ordering and stock restoration. |
| 2. Modernize | Verified locally | The Linux launcher and the CI entry point work locally. Spring Boot 4.2.1 on Java 17 passed 262 checks, including 17 database tests. SvelteKit 3 passed type, unit and production build checks. See [decision 001](decisions/001-platform.md). |
| 3. Storefront | Verified locally | Four catalog and journal browser checks plus two account journeys passed. Profile updates preserve credentials. Invalid sessions keep the basket. The frontend build and type checks passed. |
| 4. Commerce | Verified locally | Delivery and pickup passed in separate buyer and staff browser contexts, from stock reservation to paid receipt. Verified inventory editing, category discovery, stale versions, customer cancellation and lost-response recovery. All 32 database tests passed including concurrent payment vs cancellation. |
| 5. Pilot | Final review | A fresh source build at `549b245` passed 289 Java tests, 10 Node tests and 18 browser scenarios. It covered accessibility, production settings, printable receipts, API outage guidance and a database restore. File-based restore also passed separately. |

Next work is to isolate direct browser test runs, tighten staff session handling, review remaining pilot risks and repeat the [full check](TESTING.md) from the final revision. See [architecture](ARCHITECTURE.md), [operations](OPERATIONS.md) and the [API](API.md).

The starting Angular 16 application built with its lockfile. It contained a single product list, no authentication UI, a hardcoded API origin and generated tests. The sample shop uses fictional homewares, EUR and optional local imagery. No customer database or public deployment is involved.
