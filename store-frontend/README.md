# Perfumera storefront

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

## Perfume descriptions

The [catalog helper](src/lib/catalog.ts) recognizes a first line such as `Eau de parfum · 50 ml`. Use Eau de parfum, Eau de toilette, Eau de cologne, Parfum or Extrait de parfum, a spaced middle dot and a whole number of ml from 1 to 9999. The match ignores case. On the next line, separate notes with ` · ` and keep the line within 80 characters for display on cards. The full description is always shown on the product page.

The price per 100 ml is for comparison only. The calculation uses the price in cents and rounds the result to the nearest cent. A description without a recognized heading gets no comparison. Keep gift sets and ambiguous sizes in free text. The API stores the original description. Checkout uses the actual price per bottle.

The local seed points to files such as `/images/ward.webp`. If a file is absent, [ProductImage](src/lib/ProductImage.svelte) renders an original bottle illustration. Add a licensed file with that name before building to replace the illustration. Review journal image descriptions if you replace the artwork.
