# 001. Keep a single Java service and render the shop with SvelteKit

Accepted on 2026-12-24. [Decision 002](002-perfumera.md) supersedes the production database choice. MongoDB remains the implemented pilot database.

The shop needs a browseable public catalog, a customer checkout and a private work queue. One operator owns all stock. Transactions already protect stock and order changes. Splitting the data or moving it to a new database would make those guarantees harder to preserve.

Keep Java 17, Spring Boot and MongoDB. Upgrade Boot to 4.2.1 and use its managed dependency versions. Remove ModelMapper, H2 and the development restart agent. The first two were unused. The [Boot 4 migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) explains the MongoDB property changes. Explicit Decimal128 mapping and integer input checks protect price and quantity behavior. Keep the existing short-lived JWT protocol. Only business roles belong in its scope.

Replace the single Angular 16 list with SvelteKit, Svelte 5 and TypeScript. The old page lacked a sign-in flow, cart, product routes and a usable test suite. The small amount of UI to migrate makes a switch reasonable. Use server rendering for the catalog and product pages. The trade-off is operating a Node process alongside Java. Only the web service needs a public address. Spring remains responsible for authorization, prices, inventory and every business transition.

Keep one currency per installation and defer seller onboarding, commissions and online payment processing. No independent seller has to be paid in a cash sale by this shop.
