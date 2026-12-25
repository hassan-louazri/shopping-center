# 002. Perfumera preview and production direction

Recorded on 2026-12-25. Supersedes the production database choice in [decision 001](001-platform.md). The runnable pilot still uses MongoDB.

## Shop and market

Perfumera is a single perfume shop. The first design takes inspiration from North Africa and the Middle East. Warm brass, plum, geometric patterns and original bottle illustrations are a starting point for review. Show fragrance notes, bottle sizes and comparable prices. The 12 samples, prices, illustrations and three articles are fictional. Verify provenance, product descriptions, pricing and image rights before publishing a real catalog.

The selling region, currency, languages and delivery terms remain open. EUR, free delivery and unrestricted countries are local defaults. The countries and fee in the automated checks are fixtures.

## Infrastructure

| Decision | Effect on the current build |
| --- | --- |
| Use containerized PostgreSQL in production | A separate migration is required. Spring, the launchers, staff promotion, integration tests and recovery drill still use a MongoDB replica set. Changing the URI cannot switch engines. |
| Consider Vercel for the storefront | The current release runs SvelteKit with the Node adapter. Confirm hosting and private connectivity to Spring before choosing a deployment adapter. Placement of Spring and the database remains open. |
| Keep image storage undecided | Continue with source illustrations, licensed local files or trusted HTTPS URLs. No uploads or storage credentials are needed for a preview. |
| Consider `graperesults.com` for testing only | Replace it before launch. No domain ownership, DNS, email sender or hosting connection is assumed. No provider is configured and the shop sends no email. |

## PostgreSQL acceptance criteria

1. Agree on the migration and data scope. Use a disposable container with persistent storage in development and tests. Version the schema and preserve external IDs, unique account and product fields, exact prices, receipt snapshots and optimistic versions.
2. Move account, catalog, reservation, cancellation and fulfillment operations together. Keep the HTTP contract and enforce checkout uniqueness and stock invariants in database transactions.
3. Repeat the concurrent last-unit, idempotent checkout, stale edit and cancellation versus payment tests against PostgreSQL. Exercise both cash journeys, staff provisioning and database outage recovery.
4. Rehearse backup, restoration and rollback on an isolated copy. Verify records, constraints, indexes and stock totals before switching writers. If any real data must move, reconcile it separately and retain a recovery copy. No customer import is planned for this preview.

See the [roadmap](../ROADMAP.md) for current status and [operations](../OPERATIONS.md) for the existing MongoDB pilot.
