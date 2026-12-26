# Operating a single shop

Start with the [local sale walkthrough](../README.md#try-a-sale) and [verification guide](TESTING.md). These instructions cover the existing **Node, Spring and MongoDB pilot**. No live database, hosting account, DNS, public proxy or scheduled backup is provisioned by this repository.

**Production is pending a database migration.** The [local PostgreSQL service](DOCKER.md) has the verified [schema](database/SCHEMA.md). The current `prod` profile, staff commands and archive tools require MongoDB. A PostgreSQL release needs its own tested deployment, persistent storage, backup, restore and rollback procedures. The storefront uses the Node adapter today. Cloudflare and Resend are planned. Keep the proposed test domain out of live settings.

## Before a pilot

The database commands below apply to the MongoDB preview only. Use [PostgreSQL recovery guidance](DOCKER.md#persistence-and-recovery) for the separate local schemas.

1. Confirm Perfumera’s catalog, pricing, currency, service area, flat delivery fee, pickup instructions and contact channel. Replace sample listings with verified bottle sizes, descriptions and images. Review the journal and policies. Only list goods and destinations the operator can serve. Set `SHOP_DELIVERY_COUNTRIES` and verify the public list at `/delivery`. Staff must still check local coverage and address accuracy.
2. Confirm how staff will handle missed deliveries, cancellations, returns, taxes and customer data retention. Set a recovery point and downtime target. The software records full cash payments at handoff. It has no automated refunds, tax calculation, email, SMS or carrier service.
3. Provision an authenticated, backed-up MongoDB replica set. Restrict network and database access to the shop. Enable TLS for network connections. Use separate accounts for the API, backups, restoration and staff provisioning. The API needs transactions and index creation in its database. Preflight duplicates on `users.mail` and `products.name` and reconcile any [legacy orders](../store-backend/ORDERS.md#original-api-clients-and-existing-records).
4. Provision fresh external [signing keys](../store-backend/JWT_KEYS.md). The old key is in repository history. Never use development keys, credentials or the development database for customer data.
5. Put a trusted HTTPS proxy in front of Node. Rate-limit login and registration, limit request size, restrict hosts, preserve Origin, reject untrusted forwarding headers and avoid logging cookies, tokens, request bodies and customer details. Never cache account, order, checkout, admin or server page responses. Keep the Java API, actuator and MongoDB private.

## Build and run

Build a clean revision on an isolated runner with `./scripts/check`. Place licensed product images under `store-frontend/static/images` **before** the build, or use trusted HTTPS URLs in the catalog. Inspect the production output. Release the executable `store-backend/target/store-backend-0.1.0-SNAPSHOT.jar`, `store-frontend/dist/` and the web `package.json` together. Keep a manifest with the revision, configuration version and checksums. Never publish the checkout, build caches, source maps for the server, test logs, keys or `.shop` as a static site.

The local release smoke test used loopback services and a copy of the jar, web build and package manifest without source or `node_modules`. For a pilot, use separate unprivileged service accounts. Give each process only its own settings. Start the API first, wait for readiness, then run the Node service behind the proxy. The commands below use the build paths from this repository. Use equivalent paths in a release directory.

```bash
java -jar store-backend/target/store-backend-0.1.0-SNAPSHOT.jar
```

```bash
node store-frontend/dist
```

Use a supervisor for restarts, graceful termination and restricted logs. If a deployment fails, drain writes and return to the previous compatible binaries and configuration. Check stored data compatibility before rollback. Do not deploy an old code version that treats completed or reserved orders differently. Preserve the current database and reconcile any orders accepted during the transition.

## Production configuration

Supply secrets through the service manager or secret store. The example [Spring properties](../store-backend/.application.properties.example) contain no credentials. No script installs system packages or configures a production database.

| Spring setting | Meaning |
| --- | --- |
| `SPRING_PROFILES_ACTIVE=prod` | Requires the production settings below. The local launcher uses dev for interactive development. |
| `SPRING_MONGODB_URI` | Authenticated URI with explicit database name, replica set and TLS settings. Include `serverSelectionTimeoutMS=2000` to match the local launcher. Adjust to the cluster and failover policy. Use a separate test cluster for tests. |
| `RSA_PRIVATE_KEY` and `RSA_PUBLIC_KEY` | Matching external PEM files identified by `file:` URIs. Leave ephemeral generation disabled. |
| `SHOP_CURRENCY` | One two-decimal currency code, for example `EUR`. Prices are stored without a per-product currency. Changing this setting does not convert the catalog. |
| `SHOP_DELIVERY_COUNTRIES` | Comma-separated ISO 3166-1 alpha-2 codes such as `MA,FR`. Omitted or `*` allows all countries. An empty value, unknown code or empty entry fails startup. Applies to new delivery checkouts only. Restart Spring to change it. |
| `SHOP_PICKUP` | Public, nonblank location or collection instructions. Never put a private access code here. |
| `ORDER_SHIPPING_COST` | Flat fee from 0 to 9,999,999.99 in whole cents, for example `4.50`. Pickup is free. |
| `API_BIND` and `SERVER_PORT` | Default to `127.0.0.1` and `8080` in prod. Only expose the API to the web service and monitoring. |

| Node setting | Example value and behavior |
| --- | --- |
| `ORIGIN` | Exact public HTTPS origin, e.g. `https://shop.example.org`, with no path or trailing slash. See [SvelteKit’s Node adapter](https://svelte.dev/docs/kit/adapter-node). |
| `HOST` and `PORT` | An explicit bind address is required. Use `127.0.0.1` and `3000` behind a local proxy. |
| `SHOP_API_URL` | The private Spring origin, e.g. `http://127.0.0.1:8080`. Use a protected network and HTTPS if crossing hosts. |
| `BODY_SIZE_LIMIT` | `128K` is sufficient for current forms. The shop links to images and accepts no file uploads. |

The packaged server checks `HOST`, `ORIGIN` and `SHOP_API_URL` [at startup](https://svelte.dev/docs/kit/hooks#init). Supply two distinct, canonical origins. HTTP is limited to `localhost`, `127.0.0.1` or `[::1]`. Use HTTPS elsewhere. Omit paths, embedded credentials, query strings, trailing slashes and default port suffixes.

## First operator

`./scripts/admin` works only with the local development database and verifies the running MongoDB process. For a real pilot, use a separate privileged database session with an audit trail.

1. Register the operator privately via the storefront. Verify identity and ownership out of band. Registration does not verify email addresses.
2. In the correct application database, match the independently verified immutable account ID and exact email. Confirm one USER record and no unexpected role. Do not rely on email alone.
3. A privileged operator can update that record using a narrow filter in the MongoDB shell. Set `verifiedId` to the actual BSON ID with its original type and `verifiedMail` to the confirmed email before running this example. Do not use upsert.

```javascript
const result = db.users.updateOne(
  { _id: verifiedId, mail: verifiedMail, role: "USER" },
  { $set: { role: "ADMIN" }, $inc: { credentialVersion: 1 } }
)
if (result.modifiedCount !== 1) throw new Error("Stop and review the account")
```

4. Sign out and sign back in. Verify access to `/admin` and confirm a separate buyer is denied. Use individual staff accounts and review access when roles change.
5. For offboarding, repeat the identity and database checks, match `ADMIN` and set `USER`, keeping the version increment. Confirm exactly one record changed. Check the next request with the old session is denied. A role change alone could allow the old token again if the role were restored within five minutes.

## Checks and incident handling

| Check | Expected | Action on failure |
| --- | --- | --- |
| `GET /health` on Node | 200 and `Ready` | A 503 means API readiness failed or timed out. Drain traffic and inspect both services. |
| `GET /actuator/health/liveness` on Spring | 200 and status UP | Check JVM health, memory and startup logs. Restart only an unhealthy process. |
| `GET /actuator/health/readiness` on Spring | 200 and status UP | Check the writable replica-set primary, connection settings, network and database health. Avoid restart loops during elections. |
| Fresh order and cancellation in staging | One receipt, one stock change, stock restored on cancellation | Check index creation, transaction permissions, API logs and concurrency conflicts. |

The public health probe allows three seconds for Spring. Web requests normally allow ten seconds per API call. The [MongoDB driver’s server selection timeout](https://www.mongodb.com/docs/drivers/java/sync/current/connection/specify-connection-options/cluster-settings/) defaults to 30 seconds. A shorter selection window returns errors sooner when a primary disappears. Expect temporary unavailability during longer elections. It does not bound the duration of an operation already in progress.

Monitor response time, 5xx rates, login failures, database disk and replication health, backup age and the oldest open order. Set alert thresholds against agreed shop hours and recovery targets. For an uncertain order or payment result, check the receipt and queue before retrying. Never collect money a second time based on a timeout. A 409 means another action won or the reviewed data changed. Reload and compare. Escalate any disagreement between cash, order history and inventory to the shop operator.

## Backup and recovery

The archive commands below apply only to MongoDB. Keep the previous development database `shop_dev` separate from `perfumera_dev`. The local launcher uses the same storage directory for both. Deleting that directory loses both databases.

The local [restore drill](TESTING.md#what-the-complete-check-verifies) proves an archive can round-trip the test data. Production needs scheduled snapshots or point-in-time recovery with independent, encrypted storage and restore testing. Back up the shop media, release manifest and service configuration separately. Manage signing keys through the secret store. Never include credentials or customer exports in Git.

### Quiesced archive

When using a logical backup for a small pilot, stop **all writers** and wait for in-flight transactions to finish. A single-database dump with ongoing writes is not a consistent inventory snapshot. Record the cutoff time, release revision, collection counts, indexes and latest paid order reference in the restricted operations log. The following is an example for an application database named `shop`. Use a new empty directory on encrypted storage. The referenced, owner-only YAML files contain `uri` values injected by the operator’s secret store. They identify separate source and restore deployments. See [mongodump options](https://www.mongodb.com/docs/database-tools/mongodump/).

```bash
set -euo pipefail
umask 077
backup=$(mktemp -d /secure/backups/shop.XXXXXXXX)
mongodump --config=/run/secrets/shop-backup.yml --db=shop \
  --gzip --archive="$backup/shop.archive.gz"
cd "$backup"
sha256sum shop.archive.gz > SHA256SUMS
sha256sum --check SHA256SUMS
```

Record the checksum in a separate protected location, retain a verified off-host copy and resume writes after the snapshot succeeds. Compression provides no encryption. Restrict and expire copies according to the shop’s retention policy.

### Recovery drill and cutover

1. Restore a verified archive into an empty, isolated, compatible replica set. Confirm the target with a second operator. The example uses `shop_restore` in a separate cluster, with no live clients. Run it from the archive directory after comparing the manifest with the independently stored checksum. See [namespace remapping](https://www.mongodb.com/docs/database-tools/mongorestore/).

```bash
sha256sum --check SHA256SUMS &&
  mongorestore --config=/run/secrets/shop-restore.yml --stopOnError \
    --gzip --archive=shop.archive.gz --nsFrom='shop.*' --nsTo='shop_restore.*'
```

2. Compare document counts and indexes, especially unique mail and product names. Check recent receipts, payment times, open reservations, available stock, account access and the queue against the cutoff. Verify the correct currency, media, delivery countries and pickup details. Run smoke checks on a disposable copy.
3. For a real recovery, keep traffic drained. Preserve the failed database and capture post-cutoff changes. Reconcile sales, cancellations and physical cash since the backup with staff before accepting writes. Prevent two active writers on different copies.
4. Point the API at the approved restored database. Verify both probes, the public origin, sign-in and the shop desk. Reopen gradually and monitor mismatches. Record actual recovery time and data loss against targets. Keep the former database isolated until the operator signs off.
