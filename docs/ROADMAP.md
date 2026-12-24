# Delivery plan

The first five milestones and the Milestone 6 reliability work are verified for a local pilot of one shop selling many physical products. The acceptance test is a customer receipt, an accurate stock count, a shop handoff and one recorded cash payment at delivery or collection. No public deployment has been made.

| Milestone | Result | Acceptance evidence |
| --- | --- | --- |
| 1. Stabilize | Verified | Preserved the 19 existing changes. The starting backend passed 259 tests including 16 MongoDB cases. A failing regression reproduced the catalog 401. All 32 focused checks passed after the fix. A packaged API smoke test covered registration, login, ordering and stock restoration. |
| 2. Modernize | Verified | Spring Boot 4.2.1 on Java 17, MongoDB 8, SvelteKit 3 and the pinned local toolchain work together. Fresh installation, launch, staff onboarding and exclusive build access passed locally. The CI entry point was exercised on this workstation. See [decision 001](decisions/001-platform.md). |
| 3. Storefront | Verified | Public catalog and product pages, search, filters, saved items, bag, three journal articles, registration, contact changes and sign-in. Browser scenarios cover script-free navigation, delayed loading, small viewports, expired sessions and switching accounts. |
| 4. Commerce | Verified | Separate customer and operator contexts completed both cash-sale methods. Verified stock reservation, immutable receipts, last-unit inventory, customer and staff cancellations, stale edits, lost-response recovery, concurrent payment versus cancellation and printable receipts. |
| 5. Pilot | Verified locally | At `741c281` a fresh checkout passed 297 Java tests including 32 MongoDB integration cases, 12 Node tests and 21 Chromium scenarios. Zero Svelte diagnostics. Production startup, permission changes, keyboard and automated accessibility checks, database and API outages and archive recovery passed. |
| 6. Reliability and pilot readiness | Verified locally | At `42b9743`, 306 Java tests including 33 MongoDB cases, 12 Node tests and 30 Chromium scenarios passed. Covered lost confirmation across logout, edited delivery addresses, account switches, stale tabs, simultaneous bag and saved-list writes, configurable delivery countries, both cash handoffs, outages and restore. |

## Current decision

Keep this as a single-shop cash pilot. The original Angular 16 app was a single product list. Spring now owns inventory, pricing, authorization and fulfillment. The web server handles browser sessions and presentation. The demo uses fictional Orma homewares, EUR and optional local photos. A clean checkout uses the included illustrations. See [architecture](ARCHITECTURE.md), [API](API.md) and [engineering handoff](HANDOFF.md).

## Next action

Run [one practice sale](../README.md#try-a-sale) with the intended operator. Decide the real catalog, service area, currency, delivery charge and handoff procedures. Before accepting real data, complete the [operational checklist](OPERATIONS.md#before-a-pilot), rotate any historical keys still in use, and repeat [acceptance testing](TESTING.md#manual-acceptance) in the chosen staging environment. Delivery defaults to all countries. Set `SHOP_DELIVERY_COUNTRIES` before a restricted pilot. Without JavaScript, changing methods reloads the form. Without Web Locks and `Promise.withResolvers`, use one tab for edits.

Automated email verification, password reset, notifications and hosted image uploads remain separate work. Choose a sender and recovery policy before connecting email. Decide whether the existing image URLs meet the operator’s needs before introducing storage. There is no public deployment, customer import or scheduled production backup here.
