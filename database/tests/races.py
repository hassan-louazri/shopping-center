"""Two real sessions. Commit only uniquely named fixtures and remove them on exit."""
from contextlib import contextmanager
from subprocess import PIPE, Popen, run
from time import monotonic
from uuid import uuid4

PSQL = ['psql', '-XwqAt', '-v', 'ON_ERROR_STOP=1', '-v', 'target=test', '-U', 'perfumera_test']
GUARD = r"""BEGIN;
\i database/target.sql
SET statement_timeout = '10s';
SET idle_in_transaction_session_timeout = '15s';
"""


@contextmanager
def session():
    with Popen(PSQL, stdin=PIPE, stdout=PIPE, text=True) as process:
        try:
            send(process, GUARD + 'COMMIT;')
            read(process)
            yield process
        finally:
            process.stdin.close()


def send(process, sql):
    process.stdin.write(sql + '\n\\echo done\n')
    process.stdin.flush()


def read(process):
    rows = []
    for row in process.stdout:
        if row == 'done\n':
            return rows
        rows.append(row.strip())
    raise RuntimeError('Test session stopped unexpectedly')


def query(process, sql):
    send(process, sql)
    return read(process)


def race(first, second, winner, loser, label):
    """Wait for a real lock conflict, then check the losing statement re-evaluates."""
    pid, = query(second, 'SELECT pg_backend_pid();')
    if query(first, 'BEGIN; ' + winner) != ['1']:
        raise AssertionError(f'{label}: first writer did not change one row')
    send(second, loser)
    deadline = monotonic() + 3
    while query(first, f'SELECT pg_backend_pid() = ANY(pg_blocking_pids({pid}));') != ['t']:
        if monotonic() > deadline:
            raise AssertionError(f'{label}: second writer never blocked on first')
    query(first, 'COMMIT;')
    if read(second) != ['0']:
        raise AssertionError(f'{label}: competing writer succeeded')
    print(f'{label}: one winner')


def main():
    tag = 'race-' + uuid4().hex.translate(str.maketrans('0123456789', 'abcdefghij'))
    checkout = uuid4()
    with session() as a, session() as b:
        keys, = query(a, rf"""
BEGIN;
INSERT INTO markets (code,country,currency,time_zone) VALUES ('{tag}','MA','MAD','Africa/Casablanca') RETURNING id AS market \gset
INSERT INTO locations (market_id,code,name) VALUES (:'market','{tag}','Fixture') RETURNING id AS loc \gset
INSERT INTO brands (name) VALUES ('{tag}') RETURNING id AS brand \gset
INSERT INTO products (name,brand_id) VALUES ('Fixture',:'brand') RETURNING id AS product \gset
INSERT INTO fragrances (name,product_id) VALUES ('Fixture',:'product') RETURNING id AS formula \gset
INSERT INTO product_variants (sku,product_id,fragrance_id,packaging,volume_ml)
VALUES ('{tag}',:'product',:'formula','bottle',50) RETURNING id AS variant \gset
INSERT INTO inventory (location_id,variant_id,physical,cost_currency) VALUES (:'loc',:'variant',1,'MAD');
SELECT :'market', :'loc', :'brand', :'product', :'formula', :'variant';
COMMIT;""")
        market, loc, brand, product, formula, variant = keys.split('|')
        try:
            reserve = f"""WITH changed AS (UPDATE inventory SET reserved=reserved+1,version=version+1
                WHERE location_id='{loc}' AND variant_id='{variant}' AND available>=1 RETURNING 1)
                SELECT count(*) FROM changed;"""
            race(a, b, reserve, reserve, 'Last unit')

            def order(suffix):
                return f"""INSERT INTO orders (reference,slug,checkout_request_id,buyer_kind,guest_proof_digest,
                    market_id,currency,method,pickup_location_id,pickup_instructions,subtotal,delivery_fee,reservation_deadline)
                    VALUES ('{tag}{suffix}','{tag}{suffix}','{checkout}','guest',sha256('fixture'::bytea),
                    '{market}','MAD','pickup','{loc}','Counter',10,0,now()+interval '1 day')
                    ON CONFLICT (checkout_request_id) DO NOTHING RETURNING id"""

            create = f"""WITH sale AS ({order('a')})
                INSERT INTO order_contacts (order_id,buyer_kind,market_id,method,full_name,phone,email)
                SELECT id,'guest','{market}','pickup','Fixture','0000000000','race@fixture.invalid' FROM sale RETURNING 1;"""
            retry = f"WITH sale AS ({order('b')}) SELECT count(*) FROM sale;"
            race(a, b, create, retry, 'Duplicate checkout')

            def transition(status):
                return f"""WITH changed AS (UPDATE orders SET version=version+1,status='{status}',reservation_deadline=NULL
                    WHERE checkout_request_id='{checkout}' AND status='placed' AND version=0 RETURNING 1)
                    SELECT count(*) FROM changed;"""

            race(a, b, transition('confirmed'), transition('expired'), 'Confirmation versus expiry')
        finally:
            # Disconnect both writers before cleanup, even when a check fails.
            for writer in (a, b):
                writer.stdin.close()
                writer.wait(timeout=15)
            run(PSQL, input=GUARD + f"""
DELETE FROM order_contacts WHERE order_id IN (SELECT id FROM orders WHERE market_id='{market}' AND checkout_request_id='{checkout}');
DELETE FROM orders WHERE market_id='{market}' AND checkout_request_id='{checkout}';
DELETE FROM inventory WHERE location_id='{loc}' AND variant_id='{variant}';
DELETE FROM product_variants WHERE id='{variant}';
DELETE FROM fragrances WHERE id='{formula}';
DELETE FROM products WHERE id='{product}';
DELETE FROM brands WHERE id='{brand}';
DELETE FROM locations WHERE id='{loc}';
DELETE FROM markets WHERE id='{market}';
COMMIT;
""", text=True, check=True)


if __name__ == '__main__':
    main()
