\set ON_ERROR_STOP on
BEGIN;
\ir target.sql
SELECT pg_advisory_xact_lock('pg_namespace'::regclass::integer, current_schema()::regnamespace::integer);
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_depend WHERE refclassid = 'pg_namespace'::regclass
               AND refobjid = current_schema()::regnamespace) THEN
        RAISE EXCEPTION 'Baseline requires an empty schema, found objects in %', current_schema();
    END IF;
END $$;
\ir 001_schema.sql
COMMIT;
