# Delivery plan

The first release serves one shop with many physical products. Customers pay at delivery or collection. The proof of a sale is a customer receipt, a shop handoff, an accurate stock count and a recorded cash payment.

| Stage | State | Acceptance evidence |
| --- | --- | --- |
| 1. Stabilize | API verified | Original backend 259 tests including 16 MongoDB cases. A new failing catalog access test reproduced the 401. All 32 focused checks passed after the fix. A packaged API smoke test verified registration, login, ordering and stock restoration. |
| 2. Modernize | Verified locally | The Linux launcher and the CI entry point work locally. Spring Boot 4.2.1 on Java 17 passed 262 checks, including 17 database tests. SvelteKit 3 passed type, unit and production build checks. See [decision 001](decisions/001-platform.md). |
| 3. Storefront | Verified locally | Four catalog and journal browser checks plus two account journeys passed. Profile updates preserve credentials. Invalid sessions keep the basket. The frontend build and type checks passed. |
| 4. Commerce | In progress | Both cash checkout methods, customer history, cancellation and lost-response recovery passed in Chromium. The 28 database tests include concurrent checkout, stock restoration, quote changes and account deletion. Next up are the work queue, payment recording and inventory management. |
| 5. Pilot | Pending | Test the packaged services, accessibility, recovery and release procedure. |

The starting Angular 16 application built with its lockfile. It contained a single product list, no authentication UI, a hardcoded API origin and generated tests. The sample shop uses fictional homewares, EUR and optional local imagery. No customer database or public deployment is involved.
