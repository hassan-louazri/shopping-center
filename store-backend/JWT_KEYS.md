# JWT signing keys

**Treat the original signing key in Git history as compromised.** Never deploy it. If it was used anywhere, replace it with a fresh pair on every instance before accepting traffic. The historical objects are untouched. A key rotation invalidates previously issued tokens.

## Production

Mount matching PEM files from your secret manager outside the checkout. The private key is unencrypted PKCS#8 (`BEGIN PRIVATE KEY`), readable only by the API account. The public key is X.509 SubjectPublicKeyInfo (`BEGIN PUBLIC KEY`). Use at least 2048-bit RSA and dedicate the pair to this service and environment. Example file locations follow.

```bash
export RSA_PRIVATE_KEY=file:/run/secrets/store-jwt-private.pem
export RSA_PUBLIC_KEY=file:/run/secrets/store-jwt-public.pem
export RSA_GENERATE_EPHEMERAL_KEY=false
```

These variables contain file URIs only. Do not put key material into environment variables, properties, images, logs or Git. The [loader](src/main/java/com/storebackend/config/RsaKeyConfiguration.java) checks file locations, key length and a sign-and-verify round trip at startup. Missing, incomplete, weak or mismatched pairs stop startup. Network and classpath key sources are rejected. See [production settings](../docs/OPERATIONS.md#production-configuration) for the rest of the deployment contract.

To rotate keys, drain requests, mount the new pair consistently across all API instances, restart and verify readiness. Sign in again. Confirm new sessions work and previous ones are rejected before resuming traffic. Restrict access to retired material under the shop’s secret-management policy.

## Development and tests

`./scripts/dev` enables in-memory key generation with `SPRING_PROFILES_ACTIVE=dev` and `RSA_GENERATE_EPHEMERAL_KEY=true`. Generation works only with dev as the sole profile and no file locations configured. Restarting the API invalidates development tokens. Default and test profiles enforce real security. Only specific MVC test slices explicitly import a permissive test configuration.

`./scripts/check` packages the production application, rejects key files and test security in the jar, and runs the production profile with freshly generated temporary PEM files. The launcher cleans those files on normal exit or handled termination. It never uses deployment keys. The focused `RsaKeyConfigurationTest` verifies failure cases independently of the browser suite.
