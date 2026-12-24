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

## Try a sale

1. Register a shop operator at [Create account](http://127.0.0.1:5173/sign-in?create=1). Use a test email and a fresh password.
2. Leave the shop running. In a second terminal run `./scripts/admin` and enter that exact email. The command checks the local database process before granting the role. Sign out and back in to obtain staff permissions.
3. In a private window, shop as a separate customer. Add a few pieces and go through checkout. Choose home delivery or free pickup. Registration preserves the bag.
4. Open [Shop desk](http://127.0.0.1:5173/admin) in the staff window. Refresh the queue, open the order, arrange handoff by phone, start preparing and mark it ready.
5. Confirm cash only after collecting it and handing over the goods. The order moves to Completed. Refresh the customer receipt to see the payment.

No online card processing or automatic calls, texts or emails are configured. Use a new test checkout to try cancellation. Sessions last five minutes. The bag remains on that browser when a session expires.

Use **Shop desk → Products** to add stock, publish or edit products and mark pieces as featured. Typing a new category adds it to the shop filters. Zero stock keeps a sold-out listing visible. Removal needs confirmation and is blocked while any open order reserves the product. Reload a stale edit before retrying.

## Verify

Stop the development processes first so the builds have exclusive use of the output directories.

```bash
./scripts/check
```

This installs the npm lockfile, checks TypeScript and Svelte, runs Node tests, builds the site, installs Playwright Chromium, runs Maven verification including real database transactions, and tests the packaged shop in Chromium. The test database, logs and ports are separate. If the browser reports missing shared libraries, use a supported Linux CI image or workstation with Chromium runtime libraries.

[Delivery status](docs/ROADMAP.md) · [Platform decision](docs/decisions/001-platform.md) · [HTTP API](docs/API.md) · [Web development](store-frontend/README.md)
