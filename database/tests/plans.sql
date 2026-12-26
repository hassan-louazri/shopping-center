-- Called only in the disposable baseline transaction. No persistent planner statistics.
\echo 10,000 synthetic orders and dashboard query plans
SET CONSTRAINTS orders_require_contact DEFERRED;
INSERT INTO orders (reference,slug,checkout_request_id,buyer_kind,user_id,market_id,currency,method,
                    subtotal,delivery_fee,placed_at,reservation_deadline,status)
    SELECT 'PLAN-'||i, 'plan-'||translate(i::text, '0123456789','abcdefghij'), uuidv4(),
           'account', CASE WHEN i%50=0 THEN :'buyer' ELSE :'staff' END::uuid,
           :'ma','MAD','delivery',100,30,now()-i*interval '1 minute',
           CASE WHEN i%101=0 THEN now()+interval '1 day' END,
           CASE WHEN i%101=0 THEN 'placed' ELSE 'completed' END FROM generate_series(1,10000) i;
INSERT INTO order_contacts (order_id,buyer_kind,market_id,method,full_name,phone,city_id,city_name,street,postal_code,country)
    SELECT id,buyer_kind,market_id,method,'Fixture','0000000000',:'city','Casablanca','Sample','00100','MA'
    FROM orders WHERE reference LIKE 'PLAN-%';
SET CONSTRAINTS ALL IMMEDIATE;
INSERT INTO order_items (order_id,line_number,variant_id,sku,display_name,quantity,unit_price,net_amount)
    SELECT id,1,:'bottle','fixture-A','Bottle',1,100,100 FROM orders WHERE reference LIKE 'PLAN-%';
INSERT INTO order_item_components (order_id,line_number,location_id,variant_id,market_id,units_per_item,quantity,state,issued_cost,cost_currency)
    SELECT id,1,:'loc',:'bottle',market_id,1,1,
           CASE WHEN status='placed' THEN 'reserved' ELSE 'issued' END,
           CASE WHEN status='completed' THEN 60 END, CASE WHEN status='completed' THEN 'MAD' END
    FROM orders WHERE reference LIKE 'PLAN-%';
INSERT INTO carrier_settlements (carrier_id,reference,currency,period_start,period_end,status)
    SELECT :'courier','P-'||i,'MAD',current_date-i,current_date-i,
           CASE WHEN i%101=0 THEN 'open' ELSE 'settled' END FROM generate_series(1,5000) i;
INSERT INTO articles (author_id,slug,status,publish_at)
    SELECT :'staff','plan-'||translate(i::text,'0123456789','abcdefghij'),
           CASE WHEN i%3=0 THEN 'draft' ELSE 'published' END, now()-i*interval '1 hour' FROM generate_series(1,5000) i;
ANALYZE orders;
ANALYZE order_item_components;
ANALYZE articles;
ANALYZE carrier_settlements;

EXPLAIN (COSTS OFF) SELECT * FROM orders WHERE user_id=:'buyer' ORDER BY placed_at DESC,id DESC LIMIT 20;
EXPLAIN (COSTS OFF) SELECT * FROM orders WHERE status='placed' ORDER BY placed_at,id LIMIT 20;
EXPLAIN (COSTS OFF) SELECT id FROM orders WHERE reservation_deadline<=now() ORDER BY reservation_deadline,id LIMIT 20;
EXPLAIN (COSTS OFF) SELECT * FROM orders WHERE slug='fixture-sale';
EXPLAIN (COSTS OFF) SELECT * FROM orders WHERE checkout_request_id=:'retry';
EXPLAIN (COSTS OFF) SELECT order_id FROM order_item_components
    WHERE location_id=:'loc' AND variant_id=:'bottle' AND state='reserved';
EXPLAIN (COSTS OFF) SELECT * FROM carrier_settlements
    WHERE carrier_id=:'courier' AND status='open' ORDER BY period_start,id LIMIT 20;
EXPLAIN (COSTS OFF) SELECT * FROM articles WHERE slug='fixture-story';
EXPLAIN (COSTS OFF) SELECT * FROM articles WHERE status='published' AND publish_at<=now()
    ORDER BY publish_at DESC,id DESC LIMIT 20;
