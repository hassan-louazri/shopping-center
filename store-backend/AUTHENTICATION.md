# Database authentication and user management

Configure `spring.data.mongodb.uri` externally for the deployment database and
provide the external RSA files described in [JWT_KEYS.md](JWT_KEYS.md).
No demo accounts or default administrator credentials are installed.

`POST /token` is available in every profile. Its existing `username` parameter
now accepts the user's exact email (`mail`); `password` is the raw password.
HTTP Basic uses the same email/password pair. Both use MongoDB's `users`
collection. Their principal is the immutable user ID, and new JWT subjects use
that ID. The `accessToken` response, RS256 algorithm, issuer, scope format and
five-minute lifetime are unchanged.

## API policy

| Endpoint | Access |
| --- | --- |
| `POST /api/v1/users` | Public registration; always creates `USER`. |
| `GET /api/v1/users` | `ADMIN` only. |
| `GET /api/v1/users/{id}` | Owner with `USER`, or `ADMIN`. |
| `PUT /api/v1/users/{id}` | Owner with `USER`, or `ADMIN`; requires a valid full user request including a new password. |
| `DELETE /api/v1/users/{id}` | Owner with `USER`, or `ADMIN`. |
| `GET /api/v1/users/{id}/orders` | Owner with `USER`, or `ADMIN`. |
| `GET /api/v1/orders/{id}` | Order owner with `USER`, or `ADMIN`; closes the alternate read path. |
| `POST /api/v1/orders` | `USER` creating an order for their own ID, or `ADMIN`. |

Request fields remain `name`, `password`, `mail`, `phone`, `country`, `address`.
User responses contain `id`, `name`, `mail`, `phone`, `country`, `address`, `role`;
they never contain raw passwords or hashes. Submitted IDs, roles, authorities
and hashes cannot override server-managed values. Updates preserve the existing
ID and role. Changing an email does not change the authentication principal.
Emails are case-sensitive, as in the existing repository query.

Passwords must be nonblank, at least eight characters and at most 72 UTF-8 bytes.
Creation and updates encode them with BCrypt cost 12 into `passwordHash`.
Overlong login passwords are rejected rather than truncated. Only `USER` and
`ADMIN` database roles are accepted; an administrator also has `USER` authority.

Sessions remain stateless. Basic writes and anonymous registration require the
`XSRF-TOKEN` cookie plus its value in the `X-XSRF-TOKEN` header. Obtain the cookie
with a GET (an anonymous `GET /api/v1/users` returns 401 and still supplies it).
Bearer requests and `POST /token` retain their existing CSRF exemption.

## Existing data and first administrator

Legacy `password` fields are ignored, including values that happen to look like
BCrypt hashes. Missing, plaintext or malformed `passwordHash` values fail login.
There is no automatic conversion, fallback or password seeding. Existing users
need an explicit password reset through a trusted administrator or a separately
verified recovery process. An authenticated administrator's full user update
stores a new hash and removes the legacy field when MongoDB replaces the record.
Do not copy legacy password values into `passwordHash`.

For the first administrator, register a new account, verify its ownership through
your trusted deployment process, and explicitly set that account's `role` to
`ADMIN` using privileged database access. No HTTP endpoint assigns roles. Never
commit bootstrap credentials or password hashes.

The unique `mail` index is created at startup. MongoDB must be reachable and the
application database account must have index-creation permission. Resolve
duplicate/missing emails in existing data before rollout; index conflicts fail
startup rather than allowing ambiguous credentials. No data cleanup is automated.

Existing JWTs remain valid until expiry; password changes, account deletion and
database role changes do not revoke an already issued stateless token. Before
deploying this principal change, expire existing tokens or rotate the external
RSA pair to invalidate them immediately. In particular, old demo-account tokens
must not be carried into the new deployment.

Order replacement/cancellation, inventory permissions and transaction deployment
requirements are described in [ORDERS.md](ORDERS.md). They use the same immutable
principal and `USER`/`ADMIN` authorities described here.

## Verification

With JDK 17 and the existing dependencies:

```sh
mvn -o -Dtest=UserAuthenticationTest,UserServiceTest,UserControllerTest,JwtSecurityTest,DefaultSecurityTest,TestProfileSecurityTest,RsaKeyConfigurationTest test
mvn -o clean verify
```

Tests exercise the real security chain and user service with mocked MongoDB
repositories. They cover public registration, hashing, Basic/JWT parity, owner
and administrator access, role/ID/hash injection, password exposure, duplicate
credentials and legacy/malformed credentials. The context smoke test disables
index creation so the unit suite does not require a running MongoDB instance.

Verification results from the database-authentication refactor (before the order
and inventory changes): **137 tests passed**, with no failures or errors, and
`clean verify` produced the executable JAR. This environment used the existing
Byte Buddy 1.14.10 startup agent for Mockito, as described in [JWT_KEYS.md](JWT_KEYS.md).
The packaged application also passed HTTP checks against a disposable real
MongoDB under the default profile with external RSA files: hashed persistence,
unique-email enforcement, public registration, Basic/JWT authorization,
ownership through both order URLs, credential-free responses, legacy-password
rejection and an explicit administrator reset. No dependencies or RSA loader
logic changed in this task. The JAR contains neither key files nor test security.
