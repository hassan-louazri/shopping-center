# Orma storefront

SvelteKit renders the shop and handles browser form actions. Node 22.17 or later is required. Java is the source of truth for users, inventory and orders.

Use [the root launcher](../README.md#start-locally) for the complete shop. For a frontend check run `npm ci`, `npm run check`, `npm test` and `npm run build` in this directory. Use `npm run dev` against a local Spring instance on port 8080. For the built adapter, with Spring already running, use

```bash
HOST=127.0.0.1 PORT=3000 ORIGIN=http://127.0.0.1:3000 \
  SHOP_API_URL=http://127.0.0.1:8080 npm start
```

For `npm run preview -- --host 127.0.0.1 --port 4173 --strictPort` supply the same settings with port 4173 in `ORIGIN` and `PORT`. Use the matching loopback address in the browser. For hosting, see [the production configuration](../docs/OPERATIONS.md#production-configuration). Keep Spring private.

- Catalog search, paging and filters use shareable URLs. Pages use server-rendered forms with progressive enhancement.
- The bag and saved list last 30 days on one device. Cookies store up to 20 product IDs and quantities per list. The API supplies all prices and availability.
- Local photographs are optional. Place licensed WebP, JPEG or PNG files under `static/images/` before building. Use the matching `/images/name.webp` path in the catalog. The demo has original SVG illustrations when photography is absent. Use only trusted HTTPS hosts for external catalog photos.

`npm run test:e2e` needs a packaged shop running against disposable data. The root verification script prepares this environment. Browser tests never target a live shop.
