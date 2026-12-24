# Delivery plan

The first release serves one shop with many physical products. Customers pay at delivery or collection. The proof of a sale is a customer receipt, a shop handoff, an accurate stock count and a recorded cash payment.

| Stage | State | Acceptance evidence |
| --- | --- | --- |
| 1. Stabilize | API verified | Original backend 259 tests including 16 MongoDB cases. A new failing catalog access test reproduced the 401. All 32 focused checks passed after the fix. A packaged API smoke test verified registration, login, ordering and stock restoration. |
| 2. Modernize | Stack verified | Spring Boot 4.2.1 on Java 17 passed 260 checks. The SvelteKit 3 switch has a typed build and unit checks. See [decision 001](decisions/001-platform.md). |
| 3. Storefront | In progress | The packaged site passed three browser journeys on the real API, including mobile filters, saved items, bag persistence and a cross-site request rejection. Next up are the journal, local startup and customer access. |
| 4. Commerce | Pending | Place, track and fulfill both delivery and pickup orders. Record payment once. |
| 5. Pilot | Pending | Test the packaged services, accessibility, recovery and release procedure. |

The starting Angular 16 application built with its lockfile. It contained a single product list, no authentication UI, a hardcoded API origin and generated tests. The sample shop uses fictional homewares, EUR and optional local imagery. No customer database or public deployment is involved.
