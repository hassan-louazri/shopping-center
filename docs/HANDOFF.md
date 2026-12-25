# Engineering handoff

Use [Start locally](../README.md#start-locally) to run the shop. Use [Try a sale](../README.md#try-a-sale) to follow one order as both a customer and an operator. [The roadmap](ROADMAP.md) records acceptance and the next decision.

## Scope and operating model

Perfumera manages a perfume catalog, receives cash orders and records handoff. Customers register, save contact details, choose delivery or pickup, place a multi-product order, print the receipt and follow its status. Staff publish products, edit stock, work through the oldest open orders, confirm cash or cancel. The journal links three fragrance guides to scent families. Content is maintained in source.

Start with a new test account. The launcher seeds `perfumera_dev` and the staff command targets that database. The earlier `shop_dev` database, old device lists and local photos remain separate. No previous data is migrated. Use a clean checkout for release builds because Vite copies local static files into the output, including unused photos.

The main correctness constraint is that every unit is reserved once and returned at most once. A buyer retry reuses the same checkout ID. An uncertain payment result requires checking the receipt before collecting cash again. Read [architecture](ARCHITECTURE.md), [orders and inventory](../store-backend/ORDERS.md) and [the HTTP API](API.md) before changing either rule.

## Verification notes

Perfumera passed `./scripts/check` from a fresh archive of `7ddbf93`. All 165 tracked files and executable modes matched the commit. The integration tree at `4f43d47` matched that snapshot.

| Check | Result |
| --- | --- |
| Build and automated tests | Zero Svelte diagnostics. All 306 Java tests including 33 database cases, 14 Node tests and 32 Chromium scenarios passed. |
| Packaged services | Both cash methods passed. Database restart, API outage and archive recovery passed. All restored documents and indexes matched. |
| Interactive launcher | A separate run of `./scripts/dev` and `./scripts/admin` verified registration, staff access and a mobile pickup of Ward Atlas and Zahr Neroli. Both receipts showed the €100 order as paid. |

### Earlier checks

- Milestone 6 used a fresh `git archive` of `42b9743` with shared tool and dependency caches. The local `./scripts/check` passed 306 Java, 12 Node and 30 browser tests, database restart, API outage and archive restoration. The application tree at integration merge `3dee31f` matched that snapshot. An earlier ad hoc run using Vite dev instead of the packaged server failed the delayed-script and stale-quote scenarios. Both passed unchanged in the packaged runs. Use the packaged harness for browser acceptance.
- The interrupted run at `549b245` finished with 289 Java, 10 Node and 18 browser tests. It also finished the API outage and database restore checks. A fresh index checkout at `d441293` passed 297 Java, 12 Node and 20 browser tests. The Milestone 5 application change at `741c281` added checkout recovery after sign-in. See [current acceptance](ROADMAP.md) and [how to repeat the checks](TESTING.md).
- The clean builds used a new empty directory, the committed index, verified file contents and executable modes, and shared dependency caches. No previous build output, local photos or development data were copied into the production-profile runs. The pinned archives were verified, npm ran a locked install and Maven compiled the Java sources. Synthetic users, orders and operator permissions were isolated to loopback tests.
- A separate development smoke test used the local photos and alternate loopback ports because the main checkout already had a running shop. It verified startup, search, creation and promotion of a new account via `./scripts/admin`, sign-out, operator sign-in, the desk, rejection of a second launcher and orderly shutdown.
- The standalone release smoke test used a jar, `dist/` and `package.json` without source or installed Node packages. It served the catalog through Spring with a URI-selected database. Removing MongoDB left liveness up while readiness and the storefront returned 503 in about two seconds with the documented selection timeout. Both recovered after the database restarted. Five invalid Node configurations stopped before listening.
- The automated archive drill compares raw BSON documents and indexes in a new database. A separate on-disk exercise verified gzip, a SHA-256 manifest, private tool configuration files, namespace remapping and the 12 demo products. No customer database or external services were used for these drills.

## Pilot decisions and limits

| Area | Before accepting customers |
| --- | --- |
| Product and operations | Review the Perfumera design. Replace the fictional catalog and verify imagery, prices and copy. Specify currency, service area, delivery fee, pickup, contact, taxes, returns, missed deliveries and data retention. Set `SHOP_DELIVERY_COUNTRIES` explicitly for restricted delivery. Staff still check street addresses and local zones. |
| Staff and accounts | Use individually verified staff accounts. Email ownership and password recovery are manual. Sessions last five minutes. Unsaved drafts may be lost at expiry. Sign-out clears the browser token. Read [access and revocation](../store-backend/AUTHENTICATION.md). |
| Infrastructure | The historical signing key is compromised. [Replace it](../store-backend/JWT_KEYS.md) wherever it was used. Implement the [PostgreSQL migration](decisions/002-perfumera.md) before production. Confirm hosting and media storage. Provide TLS, rate limits, a private authenticated database, monitoring, scheduled backups and tested recovery. Keep the local launcher restricted to development. |
| Test scope | Local Chromium includes narrow layouts, keyboard scenarios, script-free journeys and automated accessibility checks. Test other browsers, physical devices and assistive technology. Exercise real proxy, database failover and recovery infrastructure in staging. No hosted CI, public rollout or load qualification was performed. |
| Business scope | Staff refresh the desk and arrange handoff manually. No card gateway, automated messaging, refunds, multi-vendor settlement or carrier integration. Reconcile legacy orders and prices before importing existing data. |

Follow [deployment and recovery](OPERATIONS.md) for the operational checklist. Development data is stored in `.shop/dev/db`. Stop the launcher gracefully before rebuilding in the same directory. A backend already running during a source change needs a restart to pick up the new jar.

## Local Git history

`chore/repo-modernization` is the integration branch. The starting revision was `d485713`. The original `master` remains at `cface2f`. Commit `9f2de1b` preserves the initial 19 working-tree changes separately. The retained files match the starting snapshot byte for byte, and the removed exception handler was already absent. Feature branches were merged locally with merge commits. No remote operations or history rewriting were used.

| Local branch | Commits in order | Merge | Purpose |
| --- | --- | --- | --- |
| `fix/api-validation` | `9f2de1b` | `3a848fe` | Preserve existing validation work |
| `fix/catalog-access` | `92d7c79`, `c0bb005` | `92ca8ed` | Public reads, protected writes and account regressions |
| `chore/spring-upgrade` | `8a664a9` | `6dc8161` | Spring Boot 4 migration |
| `chore/dev-environment` | `54a452d` | `ac8a3db` | Pinned local toolchain |
| `feat/catalog` | `2e9bd34` | `21b4e4b` | Catalog queries and shop settings |
| `feat/storefront` | `a0f5997`, `588bfc7` | `19ad7da` | SvelteKit storefront and browser checks |
| `feat/journal` | `57fff37` | `a764edd` | Shoppable articles |
| `chore/local-runtime` | `9c22bd5` | `f4b37f8` | Local launcher and CI entry point |
| `feat/customer-accounts` | `ee3896f`, `4d643a0` | `266cf79` | Account API, sessions and contact forms |
| `feat/checkout` | `e625fa8`, `298847b` | `ad5c811` | Reservation, checkout, receipt and cancellation |
| `feat/fulfillment` | `2ca6ae1`, `bddb4e7` | `b08b42a` | Shop desk and payment transitions |
| `feat/inventory` | `8d78764`, `0204e5b` | `bf06630` | Protected product editing and removal |
| `test/accessibility` | `6fc303b` | `602ede2` | Mobile, accessibility and keyboard coverage |
| `chore/pilot-operations` | `2c85d98`, `28e2ff3` | `db6648b` | Probes, packaging, outage and restore |
| `fix/form-hydration` | `1ed1410` | `ff4134e` | Preserve input typed before scripts load |
| `test/stock-handoff` | `e13b55b` | `d79604f` | Last unit, no scripts and staff cancellation |
| `fix/navigation` | `f4c4585` | `0aeafd2` | Mobile navigation without scripts |
| `feat/receipts` | `e44fddd` | `549b245` | Printable orders and cash timestamp |
| `docs/operator-guide` | `9ca159c` | `f692f4d` | Setup, API and operator guides |
| `fix/test-isolation` | `b3af8fe` | `d5f690d` | Test endpoint and environment isolation |
| `fix/session-permissions` | `035ed3e` | `9b354e2` | Current permissions, credentials and token expiry |
| `fix/account-switch` | `9e425e7` | `660faec` | Reject forms from a previous account |
| `chore/release-verification` | `86569d5` | `310b94c` | Database outage and restart drill |
| `fix/web-startup` | `82a8b89` | `7e1dce3` | Explicit production origins |
| `fix/checkout-limits` | `d00e80e` | `d441293` | Delivery charge precision |
| `fix/checkout-resume` | `1a6e792` | `741c281` | Pickup survives reauthentication |
| `docs/engineering-handoff` | `78cef14` | `6e9f2c6` | Milestones 1 to 5 |
| `fix/checkout-recovery` | `5a250e6` | `e73f788` | Recover an unchanged purchase after sign-out |
| `fix/delivery-draft` | `0c08d6d` | `75bd9cf` | Preserve address edits for one buyer and bag |
| `fix/bag-quantity` | `bcf8bcd` | `984b5c5` | Relative quantity buttons |
| `fix/saved-items` | `0fc1f80` | `8a2d522` | Idempotent Save and Unsave |
| `feat/delivery-countries` | `ed51efb`, `e69ee44` | `f042d76` | Delivery coverage, checkout and public information |
| `fix/concurrent-shopping` | `42b9743` | `3dee31f` | Serialize overlapping bag and saved-list writes |
| `docs/milestone-6` | `aa446df`, `24ab21b` | `8096dde` | Configuration, verification and handoff |
| `feat/perfumera-catalog` | `af222b5` | `3b2b372` | Isolated local data, perfume seed and commerce fixtures |
| `feat/perfumera-brand` | `c3bc7d2` | `a3fb578` | Perfumera identity, accessible links, illustrations and journal |
| `feat/perfume-details` | `7ddbf93` | `4f43d47` | Notes, bottle sizes, price comparisons and mobile filters |
| `docs/perfumera` | `bf25c04`, branch tip | First merge after `4f43d47` | Setup, decision 002, verification and local handoff |

To see the exact documentation commit, integration tip and complete local history, run

```bash
git log -1 --oneline docs/perfumera
git log -1 --oneline chore/repo-modernization
git log --graph --decorate --oneline d485713..chore/repo-modernization
```
