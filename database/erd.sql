-- One consistent, read-only snapshot. Keep composite key columns in constraint order.
\set ON_ERROR_STOP on
\set target dev
BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY;
\ir target.sql
WITH fields AS (
    SELECT attrelid, attnum, attname AS name, format_type(atttypid, atttypmod) AS type,
           NOT attnotnull AS nullable, attgenerated <> '' AS generated
    FROM pg_attribute WHERE attnum > 0 AND NOT attisdropped
), keys AS (
    SELECT conrelid, conname AS name, contype AS kind,
           ARRAY(SELECT f.name FROM unnest(conkey) WITH ORDINALITY k(num, pos)
                 JOIN fields f ON f.attrelid = conrelid AND f.attnum = k.num ORDER BY pos) AS cols,
           CASE WHEN contype = 'f' THEN confrelid::regclass::text END AS parent,
           ARRAY(SELECT f.name FROM unnest(confkey) WITH ORDINALITY k(num, pos)
                 JOIN fields f ON f.attrelid = confrelid AND f.attnum = k.num ORDER BY pos) AS refs,
           confdeltype AS removal, condeferred AS deferred
    FROM pg_constraint
    WHERE connamespace = current_schema()::regnamespace AND contype IN ('p','u','f')
)
SELECT json_object_agg(relname, json_build_object(
    'fields', (SELECT json_agg(to_jsonb(f) - 'attrelid' ORDER BY attnum) FROM fields f WHERE attrelid = t.oid),
    'keys', (SELECT json_agg(to_jsonb(k) - 'conrelid' ORDER BY name COLLATE "C") FROM keys k WHERE conrelid = t.oid)
)) FROM pg_class t WHERE relnamespace = current_schema()::regnamespace AND relkind IN ('r','p');
ROLLBACK;
