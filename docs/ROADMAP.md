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

## PostgreSQL schema · Verified 26 December 2026

[Baseline 001](../database/001_schema.sql) is installed in both isolated local schemas on PostgreSQL 18.7. Each has 62 tables, 101 foreign keys and 150 indexes. The [physical reference](database/SCHEMA.md) and [interactive SVG overview](database/erd/overview.svg) cover all 408 columns through 12 domain sheets. The MongoDB preview remains the only runnable application.

`./scripts/check-postgres` passed schema comparison, access checks, integrity tests and two-session races for the last unit, duplicate checkout and confirmation versus expiry. The initial rehearsal checked nine query plans. A schema-only export replayed successfully in an empty schema and was rolled back. Both schemas finished empty. This does not establish populated recovery or production capacity. See [verification](TESTING.md#postgresql-schema) and [local operations](DOCKER.md).

## Next action

**Agree on the application migration plan and dependencies before coding.** [Decision 002](decisions/002-perfumera.md#postgresql-rollout) calls for migrating existing behavior with fresh data before enabling additional features. Keep the MongoDB preview separate.

1. Choose the Spring persistence approach and schema deployment procedure. Plan least-privilege runtime access, fixtures and the treatment of the legacy order endpoints.
2. Map current accounts, catalog and cash journeys to the schema. Coordinate slug routing, UUIDv4 retries, version checks and explicit market prices across Spring and SvelteKit. Repeat [application acceptance checks](decisions/002-perfumera.md#postgresql-acceptance-criteria) including a populated restore and rollback on an independent instance.
3. After migration, review the [preview walkthrough](TESTING.md#perfumera-preview) and [practice sale](../README.md#try-a-sale). Introduce guest tracking, synchronized lists and other new behavior only in approved increments.

Before activating each policy, settle delivery fees and thresholds, closed-day and cutoff handling, guest-link lifetime and retention, overlapping offer tie-breaks, zero-balance handoffs, return eligibility and delivery-fee refunds. Hosting, the live catalog and public deployment remain open. Follow the [operational checklist](OPERATIONS.md#before-a-pilot), rotate any historical keys still in use and repeat [staging acceptance](TESTING.md#manual-acceptance) before using real data.
