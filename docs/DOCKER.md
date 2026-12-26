# Local PostgreSQL operations

Run commands in Bash at the repository root. [Compose](../compose.yaml) serves PostgreSQL 18.7 on `127.0.0.1:5432`. Database `perfumera` contains isolated `dev` and `test` schemas. Use synthetic data only. The [running preview](../README.md#start-locally) still uses MongoDB.

## Service controls

| Task | Command |
| --- | --- |
| Validate without expanding secrets | `docker compose config --quiet` |
| Start and wait for health | `sudo docker compose up -d --wait postgres` |
| Check status and port binding | `sudo docker compose ps postgres` |
| Read recent diagnostics locally | `sudo docker compose logs --tail=60 postgres` |
| Stop and preserve the volume | `sudo docker compose stop postgres` |

For connection refusal, check `sudo systemctl is-active docker`, `ss -H -ltn 'sport = :5432'` and the service status. The readiness probe only checks whether the server accepts connections. Use the authenticated checks below for role and schema access. Redact logs before sharing.

## Connect from the host

Use the PostgreSQL 18 client and the two existing entries in [the password file](https://www.postgresql.org/docs/18/libpq-pgpass.html). Keep `.shop/.pgpass` private, owned by your user, mode `600`. Each entry uses the exact host, port, database, login and password. The administrator password stays in `.env.postgres`. Both paths are Git-ignored and must stay out of build contexts, archives and logs. Avoid expanded Compose output and container environment dumps.

```bash
unset PGPASSWORD PGSERVICE PGHOSTADDR PGOPTIONS
export PGPASSFILE="$PWD/.shop/.pgpass" PGCONNECT_TIMEOUT=5
export PGHOST=127.0.0.1 PGPORT=5432 PGDATABASE=perfumera PGTZ=UTC
psql -Xw -U perfumera_dev
```

Use `\q` to exit and `psql -Xw -U perfumera_test` for tests. For an authentication failure, check `stat -c '%a %U %n' .shop/.pgpass` and confirm the login matches the file. Never print the password file.

```sql
SELECT current_database(), current_user, current_schema(), current_setting('server_version'),
       has_schema_privilege('dev','CREATE'), has_schema_privilege('test','CREATE');
SHOW search_path;
\dt
\d+ orders
\di
```

Expect `perfumera_dev` → `dev` → `t,f` and `perfumera_test` → `test` → `f,t`. Use `./scripts/check-postgres` from Bash for the [complete database checks](TESTING.md#postgresql-schema). They write synthetic rows only in `test`.

## Fresh installation only

The current schemas already contain [baseline 001](database/SCHEMA.md#apply-and-verify). For a fresh instance, provision the same [role-specific search paths](https://www.postgresql.org/docs/18/sql-alterrole.html) before applying it.

<details>
<summary>One-time provisioning on a new, empty volume</summary>

Supply a new, strong `POSTGRES_PASSWORD` in the private `.env.postgres` before starting Compose. The image reads it only on initialization. An authorized administrator runs the following once against the fresh `perfumera` database. Keep administrator access separate from the application and test logins.

```sql
BEGIN;
CREATE ROLE perfumera_dev LOGIN;
CREATE ROLE perfumera_test LOGIN;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
CREATE SCHEMA dev AUTHORIZATION perfumera_dev;
CREATE SCHEMA test AUTHORIZATION perfumera_test;
ALTER ROLE perfumera_dev IN DATABASE perfumera SET search_path = dev;
ALTER ROLE perfumera_test IN DATABASE perfumera SET search_path = test;
COMMIT;
```

Set distinct passwords with the interactive psql commands `\password perfumera_dev` and `\password perfumera_test`. Save just these two logins in the local password file. Verify both sessions before applying the baseline.

</details>

## Persistence and recovery

The volume `perfumera_pgdata` mounts at `/var/lib/postgresql`. Inspect its name with `sudo docker volume inspect perfumera_pgdata --format '{{.Name}}'`. **Never use `down -v`, remove the volume or prune volumes to fix a startup failure.** Both schemas share that storage and server lifecycle. Credential file edits cannot reset existing database passwords.

With the host connection variables above, make a new private development archive and inspect its contents locally.

```bash
(
  set -e
  umask 077
  backup=$(mktemp -d .shop/pg-backup.XXXXXXXX)
  pg_dump -w -U perfumera_dev -Fc -n dev --strict-names -f "$backup/dev.dump"
  pg_restore --list "$backup/dev.dump" | sed -n '1,25p'
  printf 'Archive saved in %s\n' "$backup"
)
```

A [schema-scoped archive](https://www.postgresql.org/docs/18/app-pgdump.html) includes its data and DDL. Store a protected copy outside the workstation. Preserve roles and configuration separately. Listing an archive does not prove recovery.

Restore only on an independent, empty instance with the matching role and permission to create its schema. Verify the destination explicitly before using [`pg_restore --single-transaction --exit-on-error`](https://www.postgresql.org/docs/18/app-pgrestore.html). Compare constraints, indexes, totals, reservations and receipts before switching. Keep the original instance intact for rollback. Rehearse a populated restore and cutover before relying on PostgreSQL for live orders.
