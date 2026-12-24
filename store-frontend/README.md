# Orma storefront

SvelteKit renders the shop and handles browser form actions. Node 22.17 or later is required. Java is the source of truth for users, inventory and orders.

Run `npm ci`, `npm run check`, `npm test` and `npm run build` here for a frontend check. Use `npm run dev` against a local Spring instance on port 8080. The Node adapter runs with `node dist`. Set `SHOP_API_URL` to Spring's private origin and `ORIGIN` to the public storefront origin when hosting it. Keep these server settings out of client code.

- Catalog search, paging and filters use shareable URLs. Pages use server-rendered forms with progressive enhancement.
- The bag and saved list last 30 days on one device. Cookies store up to 20 product IDs and quantities per list. The API supplies all prices and availability.
- Local photographs are optional. Place licensed WebP, JPEG or PNG files under `static/images/` before building. Use the matching `/images/name.webp` path in the catalog. The demo has original SVG illustrations when photography is absent. Use only trusted HTTPS hosts for external catalog photos.

`npm run test:e2e` needs a packaged shop running against disposable data. The root verification script prepares this environment. Browser tests never target a live shop.
