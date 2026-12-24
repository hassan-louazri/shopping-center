# Delivery plan

The first release serves one shop with many physical products. Customers pay at delivery or collection. The proof of a sale is a customer receipt, a shop handoff, an accurate stock count and a recorded cash payment.

| Stage | State | Acceptance evidence |
| --- | --- | --- |
| 1. Stabilize | API verified | Original backend 259 tests including 16 MongoDB cases. A new failing catalog access test reproduced the 401. All 32 focused checks passed after the fix. A packaged API smoke test verified registration, login, ordering and stock restoration. |
| 2. Modernize | In progress | Upgrade the Java stack, replace the single Angular list with a typed storefront, run repeatable checks. |
| 3. Storefront | Pending | Browse, filter, inspect products, manage a cart and sign in across screen sizes. |
| 4. Commerce | Pending | Place, track and fulfill both delivery and pickup orders. Record payment once. |
| 5. Pilot | Pending | Test the packaged services, accessibility, recovery and release procedure. |

The starting Angular 16 application built with its lockfile. It contained a single product list, no authentication UI, a hardcoded API origin and generated tests. The replacement will verify the browser connection directly against Spring. No customer database or public deployment is involved.
