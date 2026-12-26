\set ON_ERROR_STOP on
BEGIN READ ONLY;
\ir ../target.sql
DO $$
DECLARE
    ns oid := current_schema()::regnamespace;
    other text := CASE current_schema() WHEN 'dev' THEN 'test' ELSE 'dev' END;
BEGIN
    BEGIN
        EXECUTE format('SELECT 1 FROM %I.users LIMIT 0', other);
        RAISE EXCEPTION 'Unexpected cross-schema access';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    IF EXISTS (SELECT FROM pg_class t WHERE t.relnamespace = ns AND t.relkind = 'r'
               AND (t.relowner <> current_user::regrole OR NOT EXISTS
                   (SELECT FROM pg_constraint WHERE conrelid = t.oid AND contype = 'p')))
       OR EXISTS (SELECT FROM pg_constraint WHERE connamespace = ns AND (NOT convalidated OR NOT conenforced))
       OR EXISTS (SELECT FROM pg_index i JOIN pg_class t ON t.oid = i.indrelid
                  WHERE t.relnamespace = ns AND NOT (i.indisvalid AND i.indisready))
       OR EXISTS (SELECT FROM pg_trigger g JOIN pg_class t ON t.oid = g.tgrelid
                  WHERE t.relnamespace = ns AND g.tgenabled NOT IN ('O', 'A'))
    THEN RAISE EXCEPTION 'Unexpected table ownership, missing key or inactive database constraint/index/trigger';
    END IF;
END $$;
SELECT current_schema() AS schema,
    count(*) FILTER (WHERE contype='p') AS primary_keys,
    count(*) FILTER (WHERE contype='f') AS foreign_keys,
    count(*) FILTER (WHERE contype='c') AS checks,
    (SELECT count(*) FROM pg_indexes WHERE schemaname=current_schema()) AS indexes
FROM pg_constraint WHERE connamespace=current_schema()::regnamespace;
ROLLBACK;
