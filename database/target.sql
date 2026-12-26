-- Include inside a transaction, before resolving any application objects.
SET LOCAL TIME ZONE 'UTC';
SET LOCAL lock_timeout = '5s';
SELECT set_config('perfumera.target', :'target', true) AS expected_schema \gset
DO $$
DECLARE
    target text := current_setting('perfumera.target');
    other text := CASE target WHEN 'dev' THEN 'test' ELSE 'dev' END;
BEGIN
    IF target NOT IN ('dev', 'test') OR current_database() <> 'perfumera'
        OR current_setting('server_version_num')::integer / 10000 <> 18
        OR session_user <> 'perfumera_' || target OR current_user <> session_user
        OR current_schemas(true) <> ARRAY['pg_catalog', target]::name[]
        OR NOT EXISTS (SELECT FROM pg_namespace
                       WHERE nspname = target AND nspowner = current_user::regrole)
        OR NOT has_schema_privilege(target, 'CREATE')
        OR has_schema_privilege(other, 'USAGE, CREATE')
        OR has_schema_privilege('public', 'CREATE')
        OR has_database_privilege(current_database(), 'CREATE')
        OR pg_has_role('perfumera_' || other, 'MEMBER')
        OR EXISTS (SELECT FROM pg_roles WHERE rolname = current_user
                   AND (rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls))
    THEN
        RAISE EXCEPTION 'Unexpected PostgreSQL version, database, login, path or permissions for %', target;
    END IF;
END $$;
