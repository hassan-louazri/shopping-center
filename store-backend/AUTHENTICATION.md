# Accounts and access

Register a synthetic user and follow the [local operator setup](../README.md#try-a-sale) to try the shop. There are no built-in accounts. Production needs an external [signing key pair](JWT_KEYS.md) and a separately verified administrator.

## Identity

`POST /token` takes URL-encoded `username` (the exact, case-sensitive email) and `password` in the request body. Its JSON response contains `accessToken`, an RS256 JWT issued by `Store_Hsina` with a five-minute lifetime. The subject is the immutable MongoDB user ID. The scope is `USER` for a customer and includes `ADMIN` for staff. HTTP Basic uses the same database account. Both methods reject unknown roles and legacy or invalid credentials.

Spring uses BCrypt cost 12 for new passwords and stores the result in `passwordHash`. Passwords must be nonblank with at least eight characters and at most 72 UTF-8 bytes. Overlong passwords fail authentication. The response model excludes password, hash and internal counters. Registration always assigns USER. The API cannot set roles or replace account IDs.

## Policy

| Request | Access |
| --- | --- |
| POST `/api/v1/users` | Public with CSRF. Standard registration requires a full address. `?profile=basic` allows registration without one. |
| GET `/api/v1/users/me` and PUT `/api/v1/users/me/contact` | Signed-in user. Contact changes leave the password, email and role intact. |
| GET `/api/v1/users` | Staff only. |
| GET or PUT `/api/v1/users/{id}` | Owner or staff. A full replacement requires a valid password, email, phone, name, country and address. |
| DELETE `/api/v1/users/{id}` | Owner or staff. Account history blocks deletion. |
| GET `/api/v1/users/{id}/orders` | Owner or staff. Page size 20. |

For other endpoints see the [HTTP reference](../docs/API.md). The web app uses an HTTP-only SameSite=Lax session cookie. It sends the bearer token only to the private API. With no valid session, personal pages redirect to sign-in. The bag and saved items remain on that device. Do not share a browser profile between customers.

Basic writes and anonymous registration require the `XSRF-TOKEN` cookie from `GET /api/v1/shop` and the matching `X-XSRF-TOKEN` header. Bearer requests and token issuance have a separate path. Browser forms post to the SvelteKit origin, which verifies the Origin header. Use HTTPS on the public site and private transport for Spring.

## Existing data and staff access

1. Check existing users for missing or duplicate email addresses. Startup creates the unique mail index. The database account needs permission to create indexes.
2. Ignore old `password` values. They cannot authenticate, even if they resemble BCrypt. After independent identity verification, use a trusted administrative full update to set a new password. Never reuse plaintext values. No automated reset service or email verification is configured.
3. Register the first production operator privately, verify ownership and explicitly promote that exact record through the privileged process in [operations](../docs/OPERATIONS.md#first-operator). Review staff access regularly.
4. On every bearer request [Spring validates the JWT](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html) including issuer and mandatory expiry. Keep server clocks synchronized. The API checks the current account by ID and rejects a missing account, role mismatch or changed credential version. Password replacement increments `credentialVersion`. Older accounts and tokens without a version start at zero. Contact updates leave sessions intact.
5. Sign-out clears the browser cookie. A copied token can still work until expiry. To revoke all tokens for one account, increment its `credentialVersion` in the verified staff provisioning process. To revoke all sessions rotate the signing pair across all instances. Changes apply to subsequent requests, never to an action already authorized.

For focused tests run `mvn -Dtest=UserAuthenticationTest,UserServiceTest,UserControllerTest,JwtSecurityTest,DefaultSecurityTest,TestProfileSecurityTest test` from this directory with Java 17 and Maven 3.9. Use `./scripts/check` from the root for end-to-end verification against a private replica set.
