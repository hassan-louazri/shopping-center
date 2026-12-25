# Delivery plan

Perfumera is ready for local review. One shop sells several perfumes. The acceptance test is a customer receipt, an accurate stock count, a shop handoff and one recorded cash payment at delivery or collection. No public deployment has been made.

| Milestone | Result | Acceptance evidence |
| --- | --- | --- |
| 1. Stabilize | Verified | Preserved the 19 existing changes. The starting backend passed 259 tests including 16 MongoDB cases. A failing regression reproduced the catalog 401. All 32 focused checks passed after the fix. A packaged API smoke test covered registration, login, ordering and stock restoration. |
| 2. Modernize | Verified | Spring Boot 4.2.1 on Java 17, MongoDB 8, SvelteKit 3 and the pinned local toolchain work together. Fresh installation, launch, staff onboarding and exclusive build access passed locally. The CI entry point was exercised on this workstation. See [decision 001](decisions/001-platform.md). |
| 3. Storefront | Verified | Public catalog and product pages, search, filters, saved items, bag, three journal articles, registration, contact changes and sign-in. Browser scenarios cover script-free navigation, delayed loading, small viewports, expired sessions and switching accounts. |
| 4. Commerce | Verified | Separate customer and operator contexts completed both cash-sale methods. Verified stock reservation, immutable receipts, last-unit inventory, customer and staff cancellations, stale edits, lost-response recovery, concurrent payment versus cancellation and printable receipts. |
| 5. Pilot | Verified locally | At `741c281` a fresh checkout passed 297 Java tests including 32 MongoDB integration cases, 12 Node tests and 21 Chromium scenarios. Zero Svelte diagnostics. Production startup, permission changes, keyboard and automated accessibility checks, database and API outages and archive recovery passed. |
| 6. Reliability and pilot readiness | Verified locally | At `42b9743`, 306 Java tests including 33 MongoDB cases, 12 Node tests and 30 Chromium scenarios passed. Covered lost confirmation across logout, edited delivery addresses, account switches, stale tabs, simultaneous bag and saved-list writes, configurable delivery countries, both cash handoffs, outages and restore. |

## Perfumera preview

The design draws on Middle Eastern and North African motifs. The preview includes 12 fictional perfumes in four scent families, three fragrance guides, original illustrations and price comparisons per 100 ml. It uses a separate `perfumera_dev` database and leaves the old shop intact.

A clean snapshot at `7ddbf93` passed 306 Java tests including 33 MongoDB integration cases, 14 Node tests and 32 Chromium scenarios. The packaged shop passed database restart, API outage and archive restore checks. A separate development run completed a two-bottle cash pickup. See [engineering handoff](HANDOFF.md).

## Next action

Try the [preview walkthrough](TESTING.md#perfumera-preview) and [one practice sale](../README.md#try-a-sale). Review the branding, catalog and both sides of the handoff. The target market, currency, delivery rules and real product range remain open. The preview still defaults to EUR, free delivery and all countries.

The next proposed engineering milestone is the [containerized PostgreSQL migration](decisions/002-perfumera.md#postgresql-acceptance-criteria). Agree on data scope and dependencies before implementation. The current shop requires MongoDB in all profiles. Vercel remains a candidate for the web app. Image storage, Spring hosting, a sender and account recovery policy are open. The provisional test domain is recorded in [decision 002](decisions/002-perfumera.md) only.

Before using real data, complete the [operational checklist](OPERATIONS.md#before-a-pilot) for the chosen stack, rotate any historical keys still in use and repeat [acceptance testing](TESTING.md#manual-acceptance) in staging. There is no public deployment, customer import or scheduled production backup here.
