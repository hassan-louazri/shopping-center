# JWT signing keys

The committed RSA pair has been removed from the working tree. Git history is
unchanged, so treat that private key as compromised: provision a new pair in your
secret manager and replace it in every deployment. Previously issued tokens will
stop verifying after the replacement; clients must sign in again.

## External configuration

Provide a matching RSA pair of at least 2048 bits as external PEM files: an
unencrypted PKCS#8 private key (`BEGIN PRIVATE KEY`) and an X.509 public key
(`BEGIN PUBLIC KEY`). Mount the files from a secret manager outside the checkout
and restrict private-key access to the application account (for example, mode
`0600`). Never put PEM contents in properties, environment variables, logs, or
source control.

```sh
export RSA_PRIVATE_KEY=file:/run/secrets/store-jwt-private.pem
export RSA_PUBLIC_KEY=file:/run/secrets/store-jwt-public.pem
export RSA_GENERATE_EPHEMERAL_KEY=false
```

Equivalent external Spring properties are `rsa.private-key`, `rsa.public-key`,
and `rsa.generate-ephemeral-key`. Only `file:` URIs are accepted; classpath and
network locations are rejected. Missing, partial, unreadable, malformed, weak,
or mismatched pairs fail startup. Configured files are never silently replaced
with generated keys. All instances must use the same pair to share tokens.

Security and RSA key loading apply to every profile, including the default and
`test`. No profile is enabled by the checked-in properties. Missing keys fail
startup unless the explicitly enabled, sole-`dev` generation mode below is used.
The permissive configuration exists only under `src/test/java`, as an explicitly
imported `@TestConfiguration` for isolated controller tests. It is not packaged
and selecting the `test` profile never disables production security.

All requests require authentication except exact `POST /token` and public
`POST /api/v1/users` registration. Authentication now uses database accounts in
every profile; demo accounts have been removed. The token response, RSA algorithm,
issuer and five-minute lifetime are unchanged; subjects now use immutable user
IDs. See [AUTHENTICATION.md](AUTHENTICATION.md) for roles, ownership and migration.

Both Basic and JWT use plain `USER`/`ADMIN` authorities. The user-list endpoint
requires `ADMIN` under either scheme. Sessions remain stateless. Basic write
requests require CSRF protection: obtain the `XSRF-TOKEN` cookie with a GET,
then submit that cookie and its value in the `X-XSRF-TOKEN` header. Bearer-token
requests and the credential-based token endpoint do not require a CSRF token.

## Local development

To run the existing authentication endpoints without persistent key files:

```sh
SPRING_PROFILES_ACTIVE=dev RSA_GENERATE_EPHEMERAL_KEY=true mvn spring-boot:run
```

Leave `RSA_PRIVATE_KEY` and `RSA_PUBLIC_KEY` unset for this mode. Generation is
explicitly opt-in and allowed only when `dev` is the sole active profile. A fresh
2048-bit pair exists only in memory; nothing is written or logged. Restarting the
application invalidates its tokens. Use external files instead for persistent
development keys or multiple instances.

## Locations found during the audit

| Location | Previous role / change |
| --- | --- |
| `src/main/resources/certs/pri.pem` | Committed signing secret; removed. |
| `src/main/resources/certs/pub.pem` | Matching verification key; removed with the compromised pair. |
| `src/main/resources/application.properties` | Loaded both PEMs from the classpath; now takes external file URIs from environment placeholders, with generation disabled by default. |
| `.application.properties.example` | Referenced RSA properties; now documents external configuration without secrets. |
| `config/RsakeysConfig.java` | Bound classpath PEM locations directly to key objects; now only holds loaded key material. |
| `StoreBackendApplication.java` | Registered that property binding; registration removed. |
| `config/RsaKeyConfiguration.java` | New shared external loader and explicitly gated in-memory development generator. |
| `security/SecurityConfig.java` | Uses the private key in the Nimbus encoder/JWK and the paired public key in the decoder/resource-server filter; now secures every profile, with method authorization and consistent Basic/JWT authorities. |
| `controller/AuthController.java` | Uses that encoder for `POST /token`; available in every profile with database credentials. Response, scope format, issuer and five-minute lifetime are unchanged. |
| `security/GenerateKeyPair.java` | Ungated utility wrote `pri.pem` and `pub.pem` to the working directory; removed. |
| `pom.xml` | Bouncy Castle existed only for that utility; dependency removed. Resource packaging previously included the PEM pair. |
| Repository `.gitignore` | Now ignores PEM/key/keystore files and local `.env` secrets. Ignore rules are defense in depth; do not force-add secrets. |
| Controller tests | Explicitly import the test-only bypass into MVC slices; security regression tests instead load the real filter chain and temporary keys. |
| `security/TestSecurityConfig.java` | Removed from production sources and moved to `src/test/java` as `@TestConfiguration`; no dummy decoder or profile-based bypass. |

No other loaders, generators, key references, frontend JWT consumers, or deployment
key configuration were found in tracked application source. All Java paths in the
table are relative to `src/main/java/com/storebackend/`.

## Verification

Use JDK 17 (the project's configured Java version):

```sh
mvn -o -Dtest=RsaKeyConfigurationTest,JwtSecurityTest,DefaultSecurityTest,TestProfileSecurityTest test
mvn -o clean verify
```

The focused tests generate temporary keys and cover external/environment loading,
startup failures, generation gating, matching and strength validation, `/token`
behavior, bearer authentication, tampering, wrong-key verification, expiry,
default/test-profile authentication, Basic/JWT authority parity, admin method
authorization, and the real CSRF cookie/header flow for Basic writes.
No test fixture contains a private key.

Historical results after the security-default changes, before database authentication:

- Focused key/security tests: **49 passed** (25 key-loading cases, 14 JWT/Basic
  endpoint cases, and 10 default/test-profile cases).
- Full `clean verify`: **109 tests, 3 failures, 1 error**. The four failures also
  reproduce on an isolated copy of the original revision: the two user-service
  update error-message expectations, `UserServiceTest.updateUserDoesNotExist`
  (unnecessary stubbing), and `UserControllerTest.updateUserBadRequest` (expected
  400, received 204). These unrelated tests and authentication logic were left
  unchanged.
- `mvn -o -DskipTests package`: **passed** after the test runs. Inspection of the
  resulting executable JAR found no PEM/key/keystore files, test security classes,
  old key generator, or Bouncy Castle dependencies. Dependencies were unchanged
  during the security-default refactor.
- Working-tree scan: no private-key PEM material in remaining tracked files;
  key/keystore and `.env` ignore rules verified; `git diff --check` passed.

This environment blocks Mockito's dynamic agent attachment, including on the
original revision. Test runs therefore used the already-installed Byte Buddy
1.14.10 agent at JVM startup; no project configuration was changed for this:

```sh
mvn -o -DargLine="-javaagent:/path/to/byte-buddy-agent-1.14.10.jar" \
  -Dtest=RsaKeyConfigurationTest,JwtSecurityTest,DefaultSecurityTest,TestProfileSecurityTest test
mvn -o -DargLine="-javaagent:/path/to/byte-buddy-agent-1.14.10.jar" clean verify
```
