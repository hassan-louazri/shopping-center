# Shopping Center

Orma is a single-shop storefront for physical goods. Spring Boot owns accounts, catalog, inventory and order transactions. SvelteKit renders the web app. The included homewares and photos are demo content.

## Start locally

Use Bash, Node.js 22.17+ with npm, curl, tar and sha256sum on Linux x86-64. From the repository root run

```bash
./scripts/dev
```

Open [127.0.0.1:5173](http://127.0.0.1:5173). Ctrl+C stops the web process, API and database. The initial run downloads checksum-pinned JDK 17, Maven 3.9 and MongoDB 8 archives and installs locked npm and Maven dependencies. These need network access. Subsequent runs reuse the tools and keep local orders in `.shop/dev/db`. Nothing installs system-wide. The launcher binds to loopback only. Use a trusted workstation and synthetic data. It uses a single-node replica set for transactions, no database authentication and a new JWT key on every restart.

| Service | Development | Verification |
| --- | --- | --- |
| Storefront | 5173 | 15173 |
| Spring | 8080 | 18080 |
| MongoDB | 27078 | 27079 |

On another OS, supply Java 17, Maven 3.9+, the MongoDB 8 server and Bash with `wait -n` in PATH. The automated bootstrap is tested on Linux x86-64. Logs and caches live in `.shop/`. Optional local photography belongs in `store-frontend/static/images/` before the build. A fresh checkout uses original vector illustrations.

## Verify

Stop the development processes first so the builds have exclusive use of the output directories.

```bash
./scripts/check
```

This installs the npm lockfile, checks TypeScript and Svelte, runs Node tests, builds the site, installs Playwright Chromium, runs Maven verification including real database transactions, and tests the packaged shop in Chromium. The test database, logs and ports are separate. If the browser reports missing shared libraries, use a supported Linux CI image or workstation with Chromium runtime libraries.

[Delivery status](docs/ROADMAP.md) · [Platform decision](docs/decisions/001-platform.md) · [HTTP API](docs/API.md) · [Web development](store-frontend/README.md)
