-- Run only as perfumera_test. rehearsing=true also checks the fresh migration.
\set ON_ERROR_STOP on
\set target test
BEGIN;
\ir ../target.sql
\if :rehearsing
    \ir ../001_schema.sql
\endif
SET LOCAL statement_timeout = '20s';

CREATE PROCEDURE pg_temp.rejects(expected text, statement text) LANGUAGE plpgsql AS $$
BEGIN
    BEGIN
        EXECUTE statement;
        SET CONSTRAINTS ALL IMMEDIATE;
    EXCEPTION WHEN OTHERS THEN
        IF SQLSTATE = expected THEN RETURN; END IF;
        RAISE;
    END;
    RAISE EXCEPTION 'Expected SQLSTATE % for %', expected, statement;
END $$;

CREATE PROCEDURE pg_temp.verify(ok boolean, scenario text) LANGUAGE plpgsql AS $$
BEGIN
    IF ok IS NOT TRUE THEN RAISE EXCEPTION 'Failed check: %', scenario; END IF;
END $$;

\echo Identity, market and authorization
INSERT INTO markets (code, country, currency, time_zone)
    VALUES ('fixture-ma', 'MA', 'MAD', 'Africa/Casablanca') RETURNING id AS ma \gset
INSERT INTO markets (code, country, currency, time_zone)
    VALUES ('fixture-fr', 'FR', 'EUR', 'Europe/Paris') RETURNING id AS fr \gset
INSERT INTO market_holidays VALUES (:'ma', DATE '2027-01-04', 'Closed');
INSERT INTO locations (market_id, code, name, pickup_instructions)
    VALUES (:'ma', 'fixture-main', 'Main', 'Counter') RETURNING id AS loc \gset
INSERT INTO locations (market_id, code, name)
    VALUES (:'ma', 'fixture-other', 'Second') RETURNING id AS other_loc \gset
INSERT INTO delivery_zones (market_id, name, currency, fee, free_threshold)
    VALUES (:'ma', 'Fixture', 'MAD', 30, 900) RETURNING id AS zone \gset
INSERT INTO delivery_cities (market_id, zone_id, code, name, is_free_delivery)
    VALUES (:'ma', :'zone', 'CAS', 'Casablanca', true) RETURNING id AS city \gset
CALL pg_temp.rejects('23503', format($$INSERT INTO delivery_cities (market_id, zone_id, code, name)
    VALUES (%L, %L, 'X', 'Mismatch')$$, :'fr', :'zone'));
CALL pg_temp.rejects('23514', $$SELECT 'NaN'::amount$$);
CALL pg_temp.rejects('23514', $$SELECT 'NaN'::unit_cost$$);
CALL pg_temp.rejects('23514', $$SELECT (-0.01)::amount$$);
CALL pg_temp.rejects('23514', $$INSERT INTO users (id) VALUES (uuidv4())$$);

INSERT INTO users (email, full_name, phone, password_hash, role)
    VALUES ('staff@fixture.invalid','Fixture staff','0000000000','fixture','STAFF') RETURNING id AS staff \gset
INSERT INTO users (email, full_name, phone, password_hash)
    VALUES ('buyer@fixture.invalid','Fixture buyer','0000000000','fixture') RETURNING id AS buyer \gset
CALL pg_temp.rejects('23505', $$INSERT INTO users (email, full_name, phone, password_hash)
    VALUES ('buyer@fixture.invalid','Duplicate','0000000000','fixture')$$);
INSERT INTO addresses (user_id, street, city, postal_code, country)
    VALUES (:'buyer','Example','Casablanca','00100','MA');
CALL pg_temp.rejects('23505', format('INSERT INTO addresses SELECT * FROM addresses WHERE user_id=%L', :'buyer'));
INSERT INTO permissions (code) VALUES ('fixture.stock') RETURNING id AS perm \gset
INSERT INTO staff_permissions (user_id, permission_id) VALUES (:'staff', :'perm');
CALL pg_temp.rejects('23503', format('INSERT INTO staff_permissions (user_id, permission_id) VALUES (%L, %L)', :'buyer', :'perm'));
CALL pg_temp.rejects('23503', format($$UPDATE users SET role='USER' WHERE id=%L$$, :'staff'));
INSERT INTO audit_events (actor_id, action, target_kind, target_id, changes)
    VALUES (:'staff','grant','user',:'staff','{"permission":"fixture.stock"}') RETURNING id AS audit \gset
CALL pg_temp.rejects('23514', format('DELETE FROM audit_events WHERE id=%L', :'audit'));

\echo Product identity, localized text, media and publication
DO $$
DECLARE bad text;
BEGIN
    PERFORM repeat('a', 120)::page_slug, '_a-'::page_slug;
    FOREACH bad IN ARRAY ARRAY['', '_-', 'Ward', 'éclat', 'ورد', 'ward-2', 'ward%32', 'a/b',
                              'a ', E'a\n', repeat('a', 121)]
    LOOP
        CALL pg_temp.rejects('23514', format('SELECT %L::page_slug', bad));
    END LOOP;
END $$;
INSERT INTO images (object_key) VALUES ('fixtures/bottle.svg') RETURNING id AS img \gset
INSERT INTO image_translations VALUES (:'img', 'fr', 'Flacon');
INSERT INTO brands (name, origin_country, logo_id)
    VALUES ('Fixture atelier','MA',:'img') RETURNING id AS brand \gset
INSERT INTO brand_translations VALUES (:'brand','fr',NULL,'Atelier');
INSERT INTO products (brand_id, name, status)
    VALUES (:'brand','Rose d’été 50','published') RETURNING id AS product \gset
INSERT INTO products (brand_id, name) VALUES (:'brand','Other') RETURNING id AS other_product \gset
INSERT INTO product_translations VALUES (:'product','ar','وردة الصيف','عطر الورد');
CALL pg_temp.rejects('23514', format($$INSERT INTO product_translations VALUES (%L,'de',NULL,'Test')$$, :'product'));
INSERT INTO concentrations (code, name) VALUES ('fixture-edp','Eau de parfum') RETURNING id AS edp \gset
INSERT INTO product_pages (product_id, page_kind, concentration_id, slug) VALUES
    (:'product','fragrance',:'edp','fixture-ward-atlas'),
    (:'product','fragrance',NULL,'fixture_ward_atlas'),
    (:'product','gift_set',NULL,'fixture-set');
CALL pg_temp.rejects('23505', format($$INSERT INTO product_pages (product_id, page_kind, slug)
    VALUES (%L, 'fragrance', 'fixture-other')$$, :'product'));
CALL pg_temp.rejects('23505', format($$INSERT INTO product_pages (product_id, page_kind, slug)
    VALUES (%L, 'fragrance', 'fixture-ward-atlas')$$, :'other_product'));
CALL pg_temp.rejects('23514', format($$INSERT INTO product_pages (product_id, page_kind, concentration_id, slug)
    VALUES (%L, 'gift_set', %L, 'fixture-invalid')$$, :'other_product', :'edp'));
INSERT INTO fragrances (product_id, concentration_id, name)
    VALUES (:'product',:'edp','First') RETURNING id AS formula \gset
INSERT INTO fragrances (product_id, concentration_id, name)
    VALUES (:'product',:'edp','Second') RETURNING id AS replacement \gset
INSERT INTO fragrance_translations VALUES (:'formula','en','Rose','Summer');
INSERT INTO fragrance_inspirations VALUES (:'formula',:'replacement');
CALL pg_temp.rejects('23514', format('INSERT INTO fragrance_inspirations VALUES (%L, %L)', :'formula', :'formula'));
INSERT INTO perfumers (name) VALUES ('Fixture') RETURNING id AS perfumer \gset
INSERT INTO fragrance_perfumers VALUES (:'formula',:'perfumer');
INSERT INTO fragrance_families (code) VALUES ('fixture-floral') RETURNING id AS family \gset
INSERT INTO fragrance_families (code) VALUES ('fixture-wood') RETURNING id AS secondary \gset
INSERT INTO fragrance_family_translations VALUES (:'family','fr','Floral');
INSERT INTO fragrance_family_memberships VALUES (:'formula',:'family',true), (:'replacement',:'family',true);
CALL pg_temp.rejects('23505', format('INSERT INTO fragrance_family_memberships VALUES (%L, %L, true)', :'formula', :'secondary'));
INSERT INTO notes (code) VALUES ('fixture-rose') RETURNING id AS note \gset
INSERT INTO note_translations VALUES (:'note','fr','Rose');
INSERT INTO fragrance_notes VALUES (:'formula',:'note','unspecified',1);
INSERT INTO product_variants (product_id, fragrance_id, packaging, volume_ml, sku, status)
    VALUES (:'product',:'formula','bottle',50,'fixture-A','published') RETURNING id AS bottle \gset
INSERT INTO product_variants (product_id, fragrance_id, packaging, volume_ml, sku, status)
    VALUES (:'product',:'replacement','refill',100,'fixture-B','published') RETURNING id AS refill \gset
INSERT INTO product_variants (product_id, packaging, sku)
    VALUES (:'product','gift_set','fixture-S') RETURNING id AS bundle \gset
CALL pg_temp.rejects('23503', format('UPDATE product_variants SET product_id=%L WHERE id=%L', :'other_product', :'bottle'));
CALL pg_temp.rejects('23514', format('UPDATE product_variants SET volume_ml=NULL WHERE id=%L', :'bottle'));
CALL pg_temp.rejects('23514', format('UPDATE product_variants SET volume_ml=50 WHERE id=%L', :'bundle'));
INSERT INTO catalog_images (image_id, product_id, display_order) VALUES (:'img', :'product', 1);
CALL pg_temp.rejects('23514', format('INSERT INTO catalog_images (image_id, product_id, variant_id, display_order)
    VALUES (%L,%L,%L,2)', :'img', :'product', :'bottle'));
CALL pg_temp.rejects('23505', format('INSERT INTO catalog_images (image_id, product_id, display_order)
    VALUES (%L,%L,1)', :'img', :'product'));
INSERT INTO articles (author_id, cover_id, slug, publish_at) VALUES (:'staff', :'img', 'fixture-story', now() + interval '1 day')
    RETURNING id AS story \gset
INSERT INTO article_translations VALUES (:'story','fr','Rose','Introduction','Corps',true), (:'story','en','Rose',NULL,NULL,false);
INSERT INTO article_products VALUES (:'story',:'product',1);
UPDATE articles SET status='published' WHERE id=:'story';
CALL pg_temp.rejects('23514', format($$UPDATE article_translations SET is_ready=true WHERE article_id=%L AND locale='en'$$, :'story'));
SELECT count(*) = 1 AS released FROM articles a JOIN article_translations t ON t.article_id=a.id
    WHERE a.id=:'story' AND a.status='published' AND t.is_ready AND a.publish_at <= now() + interval '2 days' \gset
CALL pg_temp.verify(:'released','Only ready article translations are visible after release');

\echo Bundles, market pricing, lists and inventory
INSERT INTO bundle_components (bundle_id, component_id, units) VALUES (:'bundle',:'bottle',1), (:'bundle',:'refill',2);
CALL pg_temp.rejects('23503', format('INSERT INTO bundle_components (bundle_id,component_id,units)
    VALUES (%L,%L,1)', :'bottle', :'bundle'));
CALL pg_temp.rejects('23514', format('INSERT INTO bundle_components (bundle_id,component_id,units)
    VALUES (%L,%L,1)', :'bundle', :'bundle'));
UPDATE product_variants SET status='published' WHERE id=:'bundle';
INSERT INTO product_prices (variant_id, market_id, currency, price) VALUES
    (:'bottle',:'ma','MAD',300), (:'refill',:'ma','MAD',400), (:'bundle',:'ma','MAD',600), (:'bottle',:'fr','EUR',39.99);
CALL pg_temp.rejects('23503', format($$INSERT INTO product_prices (variant_id, market_id, currency, price)
    VALUES (%L,%L,'MAD',42)$$, :'refill', :'fr'));
SELECT count(*) = 2 AS shared_page FROM product_pages p JOIN fragrances f ON f.product_id=p.product_id
    AND p.concentration_id IS NOT DISTINCT FROM f.concentration_id
    JOIN product_variants v ON v.fragrance_id=f.id JOIN product_prices pp ON pp.variant_id=v.id
    WHERE p.slug='fixture-ward-atlas' AND p.page_kind='fragrance' AND v.status='published' AND pp.market_id=:'ma' \gset
CALL pg_temp.verify(:'shared_page','One page, two formulations and two sizes');
INSERT INTO cart_items VALUES (:'buyer',:'bottle',1);
INSERT INTO wishlist_items (user_id, variant_id) VALUES (:'buyer',:'refill');
SELECT uuidv4() AS merge_key \gset
WITH claimed AS (INSERT INTO guest_merges (merge_key,user_id) VALUES (:'merge_key',:'buyer')
    ON CONFLICT DO NOTHING RETURNING user_id)
INSERT INTO cart_items SELECT user_id, :'bottle', 2 FROM claimed
    ON CONFLICT (user_id,variant_id) DO UPDATE SET quantity=cart_items.quantity+excluded.quantity;
CALL pg_temp.rejects('23505', format('INSERT INTO guest_merges (merge_key,user_id) VALUES (%L,%L)', :'merge_key', :'staff'));
SELECT quantity=3 AS merged FROM cart_items WHERE user_id=:'buyer' AND variant_id=:'bottle' \gset
CALL pg_temp.verify(:'merged','One guest merge');
INSERT INTO inventory (location_id, variant_id, physical, average_cost, cost_currency) VALUES
    (:'loc',:'bottle',4,100.123456,'MAD'), (:'loc',:'refill',3,75,'MAD');
CALL pg_temp.rejects('23503', format($$INSERT INTO inventory (location_id,variant_id,cost_currency)
    VALUES (%L,%L,'MAD')$$, :'loc', :'bundle'));
CALL pg_temp.rejects('23514', format('UPDATE inventory SET reserved=2,unavailable=2
    WHERE location_id=%L AND variant_id=%L', :'loc', :'refill'));
CALL pg_temp.rejects('23514', format('UPDATE inventory SET reserved=-1 WHERE location_id=%L', :'loc'));
INSERT INTO stock_movements (operation_key,location_id,variant_id,event_type,physical_delta,received_cost,cost_currency,actor_id,reason)
    SELECT uuidv4(), location_id,variant_id,'receipt',physical,average_cost,cost_currency,:'staff','Opening'
    FROM inventory WHERE location_id=:'loc';
CALL pg_temp.rejects('23503', format($$INSERT INTO stock_movements
    (operation_key,location_id,variant_id,event_type,physical_delta,received_cost,cost_currency,actor_id,reason)
    VALUES (uuidv4(),%L,%L,'receipt',1,10,'EUR',%L,'Wrong currency')$$, :'loc', :'bottle', :'staff'));
CALL pg_temp.rejects('23514', format('DELETE FROM stock_movements WHERE location_id=%L', :'loc'));

\echo Checkout identity, delivery, guest pickup and discounts
INSERT INTO orders (reference,slug,checkout_request_id,buyer_kind,user_id,market_id,currency,method,
                    subtotal,discount_amount,delivery_fee,reservation_deadline)
    VALUES ('FIXTURE-1','fixture-sale',uuidv4(),'account',:'buyer',:'ma','MAD','delivery',
            1000,100,0,now()+interval '2 days') RETURNING id AS sale, checkout_request_id AS retry, total AS price \gset
CALL pg_temp.verify(:'price'::numeric=900,'Discounted order total');
INSERT INTO order_contacts (order_id,buyer_kind,market_id,method,full_name,phone,city_id,city_name,street,postal_code,country)
    VALUES (:'sale','account',:'ma','delivery','Original','0000000000',:'city','Casablanca','Example','00100','MA');
INSERT INTO delivery_instructions (order_id,market_id,instructions,remove_at)
    VALUES (:'sale',:'ma','Synthetic note',now()+interval '1 day');
INSERT INTO orders (reference,slug,checkout_request_id,buyer_kind,guest_proof_digest,market_id,currency,
                    method,pickup_location_id,pickup_instructions,subtotal,delivery_fee,reservation_deadline)
    VALUES ('FIXTURE-2','fixture-pickup',uuidv4(),'guest',sha256('synthetic'::bytea),:'ma','MAD',
            'pickup',:'loc','Counter',300,0,now()+interval '2 days') RETURNING id AS pickup \gset
CALL pg_temp.rejects('23514', format($$INSERT INTO order_contacts
    (order_id,buyer_kind,market_id,method,full_name,phone) VALUES (%L,'guest',%L,'pickup','Guest','0000000000')$$, :'pickup', :'ma'));
CALL pg_temp.rejects('23503', format($$INSERT INTO order_contacts
    (order_id,buyer_kind,market_id,method,full_name,phone) VALUES (%L,'account',%L,'pickup','Guest','0000000000')$$, :'pickup', :'ma'));
CALL pg_temp.rejects('23514', format($$INSERT INTO order_contacts
    (order_id,buyer_kind,market_id,method,full_name,phone,email,street)
    VALUES (%L,'guest',%L,'pickup','Guest','0000000000','guest@fixture.invalid','Unexpected')$$, :'pickup', :'ma'));
INSERT INTO order_contacts (order_id,buyer_kind,market_id,method,full_name,phone,email)
    VALUES (:'pickup','guest',:'ma','pickup','Guest','0000000000','guest@fixture.invalid');
SET CONSTRAINTS ALL IMMEDIATE;
CALL pg_temp.rejects('23503', format('DELETE FROM order_contacts WHERE order_id=%L', :'pickup'));
CALL pg_temp.rejects('23514', format($$UPDATE order_contacts SET email='other@fixture.invalid' WHERE order_id=%L$$, :'pickup'));
CALL pg_temp.rejects('23503', format($$INSERT INTO delivery_instructions (order_id,market_id,instructions,remove_at)
    VALUES (%L,%L,'Unexpected',now())$$, :'pickup', :'ma'));
INSERT INTO guest_order_links (order_id,token_digest,expires_at)
    VALUES (:'pickup',sha256('fixture-link'::bytea),now()+interval '1 day');
CALL pg_temp.rejects('23503', format($$INSERT INTO guest_order_links (order_id,token_digest,expires_at)
    VALUES (%L,sha256('account'::bytea),now()+interval '1 day')$$, :'sale'));
CALL pg_temp.rejects('23514', format($$INSERT INTO guest_order_links (order_id,token_digest,expires_at)
    VALUES (%L,sha256('expired'::bytea),now())$$, :'pickup'));
CALL pg_temp.rejects('23503', format('DELETE FROM users WHERE id=%L', :'buyer'));
CALL pg_temp.rejects('23514', format('UPDATE orders SET subtotal=1 WHERE id=%L', :'sale'));
CALL pg_temp.rejects('23505', format($$INSERT INTO orders
    (reference,slug,checkout_request_id,buyer_kind,user_id,market_id,currency,method,subtotal,delivery_fee,reservation_deadline)
    VALUES ('FIXTURE-DUP','fixture-dup',%L,'account',%L,%L,'MAD','delivery',10,0,now()+interval '1 day')$$, :'retry', :'buyer', :'ma'));
CALL pg_temp.rejects('23514', format($$INSERT INTO orders
    (reference,slug,checkout_request_id,buyer_kind,user_id,market_id,currency,method,subtotal,delivery_fee,reservation_deadline)
    VALUES ('FIXTURE-BAD','fixture-bad',uuidv7(),'account',%L,%L,'MAD','delivery',10,0,now()+interval '1 day')$$, :'buyer', :'ma'));
CALL pg_temp.rejects('23514', format($$INSERT INTO orders
    (reference,slug,checkout_request_id,buyer_kind,user_id,market_id,currency,method,subtotal,delivery_fee,reservation_deadline)
    VALUES ('FIXTURE-BAD','fixture-bad','00000000-0000-0000-0000-000000000000','account',%L,%L,
            'MAD','delivery',10,0,now()+interval '1 day')$$, :'buyer', :'ma'));

INSERT INTO order_items (order_id,line_number,variant_id,sku,display_name,quantity,unit_price,net_amount) VALUES
    (:'sale',1,:'bundle','fixture-S','Set',1,600,540), (:'sale',2,:'refill','fixture-B','Loose',1,400,360),
    (:'pickup',1,:'bottle','fixture-A','Bottle',1,300,300);
INSERT INTO order_events (order_id,sequence_number,event_type,status,actor_kind,actor_id)
    VALUES (:'sale',1,'placed','placed','user',:'buyer'), (:'pickup',1,'placed','placed','guest',NULL);
INSERT INTO order_events (order_id,sequence_number,event_type,status,actor_kind,actor_id,reason,old_deadline,new_deadline)
    VALUES (:'sale',2,'extension','placed','user',:'staff','Agreed',now()+interval '2 days',now()+interval '3 days');
CALL pg_temp.rejects('23514', format('DELETE FROM order_events WHERE order_id=%L', :'sale'));
INSERT INTO promotions (market_id,kind,label,code,currency,percentage,starts_at)
    VALUES (:'ma','code','Ten','FIXTURE10','MAD',10,now()) RETURNING id AS promo \gset
INSERT INTO promotions (market_id,kind,label,code,currency,fixed_amount,starts_at)
    VALUES (:'ma','code','Five','FIXTURE5','MAD',5,now()) RETURNING id AS second_promo \gset
INSERT INTO promotion_products VALUES (:'promo',:'product');
CALL pg_temp.rejects('23514', format('UPDATE promotions SET fixed_amount=2 WHERE id=%L', :'promo'));
INSERT INTO order_discounts VALUES (:'sale',:'promo',:'ma','code','Ten','FIXTURE10',100);
CALL pg_temp.rejects('23505', format($$INSERT INTO order_discounts VALUES (%L,%L,%L,'code','Five','FIXTURE5',5)$$,
    :'sale', :'second_promo', :'ma'));
CALL pg_temp.rejects('23503', format('INSERT INTO order_item_discounts VALUES (%L,1,%L,61)', :'sale', :'promo'));
CALL pg_temp.rejects('23503', format('INSERT INTO order_item_discounts VALUES (%L,1,%L,60)', :'sale', :'second_promo'));
INSERT INTO order_item_discounts VALUES (:'sale',1,:'promo',60), (:'sale',2,:'promo',40);
CALL pg_temp.rejects('23505', format('INSERT INTO order_item_discounts VALUES (%L,1,%L,60)', :'sale', :'promo'));
SELECT sum(i.amount)=d.amount AS allocated FROM order_item_discounts i JOIN order_discounts d USING (order_id,promotion_id)
    WHERE i.order_id=:'sale' GROUP BY d.amount \gset
CALL pg_temp.verify(:'allocated','Shared discount matches the receipt');
SELECT (o.subtotal-o.discount_amount >= z.free_threshold AND o.delivery_fee=0) AS free_at_threshold
    FROM orders o JOIN delivery_zones z ON z.market_id=o.market_id WHERE o.id=:'sale' AND z.id=:'zone' \gset
CALL pg_temp.verify(:'free_at_threshold','Inclusive free-delivery threshold');
SELECT bool_and(expected = CASE WHEN free_city OR subtotal >= free_threshold THEN 0 ELSE fee END) AS fees
    FROM delivery_zones CROSS JOIN (VALUES (899.99,false,30), (900,false,0), (901,false,0), (500,true,0))
    AS scenarios(subtotal,free_city,expected) WHERE id=:'zone' \gset
CALL pg_temp.verify(:'fees','Below, exactly at and above the threshold, plus the free-city override');

\echo Aggregate allocation, atomic rejection, version conflicts and frozen receipts
INSERT INTO order_item_components (order_id,line_number,location_id,variant_id,market_id,units_per_item,quantity,state)
    VALUES (:'sale',1,:'loc',:'bottle',:'ma',1,1,'reserved'), (:'sale',1,:'loc',:'refill',:'ma',2,2,'reserved'),
           (:'sale',2,:'loc',:'refill',:'ma',1,1,'reserved'), (:'pickup',1,:'loc',:'bottle',:'ma',1,1,'reserved');
CALL pg_temp.rejects('23514', format('UPDATE order_item_components SET quantity=3 WHERE order_id=%L', :'sale'));
UPDATE bundle_components SET units=1 WHERE bundle_id=:'bundle' AND component_id=:'refill';
UPDATE product_prices SET price=50, version=version+1 WHERE variant_id=:'refill' AND market_id=:'ma';
UPDATE users SET full_name='Edited' WHERE id=:'buyer';
SELECT i.unit_price=400 AND c.full_name='Original' AS frozen FROM order_items i JOIN order_contacts c USING (order_id)
    WHERE i.order_id=:'sale' AND i.line_number=2 \gset
CALL pg_temp.verify(:'frozen','Profile and price changes leave original snapshots intact');
CALL pg_temp.rejects('23514', format('UPDATE order_items SET unit_price=1 WHERE order_id=%L', :'sale'));

-- A single failed statement undoes its successful rows as well.
CALL pg_temp.rejects('23514', format('UPDATE inventory SET reserved=CASE WHEN variant_id=%L THEN 1 ELSE 4 END
    WHERE location_id=%L', :'bottle', :'loc'));
SELECT bool_and(reserved=0) AS untouched FROM inventory WHERE location_id=:'loc' \gset
CALL pg_temp.verify(:'untouched','No partial hold');
WITH demand AS (
    SELECT location_id,variant_id,sum(quantity) AS units FROM order_item_components
    WHERE order_id IN (:'sale',:'pickup') GROUP BY location_id,variant_id
)
UPDATE inventory i SET reserved=reserved+d.units, version=version+1 FROM demand d
    WHERE (i.location_id,i.variant_id)=(d.location_id,d.variant_id) AND available>=d.units;
INSERT INTO stock_movements (operation_key,location_id,variant_id,order_id,line_number,event_type,reserved_delta,system_actor,reason)
    SELECT uuidv4(),location_id,variant_id,order_id,line_number,'reserve',quantity,'checkout','Placed'
    FROM order_item_components WHERE order_id IN (:'sale',:'pickup');
SELECT available=0 AS sold_out FROM inventory WHERE location_id=:'loc' AND variant_id=:'refill' \gset
CALL pg_temp.verify(:'sold_out','Frozen set plus loose bottle use all three units');
UPDATE inventory SET physical=20, version=version+1 WHERE location_id=:'loc' AND variant_id=:'refill' AND version=0;
CALL pg_temp.verify(:ROW_COUNT=0,'Stale edit');
CALL pg_temp.rejects('23503', format($$INSERT INTO returns (reference,order_id,reason,status)
    VALUES ('FIXTURE-EARLY',%L,'Early','requested')$$, :'sale'));

\echo Shipment ownership, custody, collection and remittance
INSERT INTO carriers (name) VALUES ('Fixture courier') RETURNING id AS courier \gset
INSERT INTO carriers (name) VALUES ('Other courier') RETURNING id AS other_courier \gset
CALL pg_temp.rejects('23503', format($$INSERT INTO shipments (reference,order_id,market_id,location_id)
    VALUES ('FIXTURE-BAD',%L,%L,%L)$$, :'pickup', :'ma', :'loc'));
CALL pg_temp.rejects('23514', format($$INSERT INTO shipments
    (reference,order_id,market_id,location_id,driver_id,carrier_id,status,dispatched_at)
    VALUES ('FIXTURE-BAD',%L,%L,%L,%L,%L,'in_transit',now())$$, :'sale', :'ma', :'loc', :'staff', :'courier'));
INSERT INTO shipments (reference,order_id,market_id,location_id,carrier_id,status,dispatched_at,delivery_cost)
    VALUES ('FIXTURE-SHIP',:'sale',:'ma',:'loc',:'courier','in_transit',now(),30) RETURNING id AS shipment \gset
CALL pg_temp.rejects('23503', format('INSERT INTO shipment_items VALUES (%L,%L,1,%L,%L,1)', :'shipment', :'pickup', :'loc', :'bottle'));
CALL pg_temp.rejects('23503', format('INSERT INTO shipment_items VALUES (%L,%L,1,%L,%L,1)', :'shipment', :'sale', :'other_loc', :'bottle'));
INSERT INTO shipment_items SELECT :'shipment',order_id,line_number,location_id,variant_id,quantity
    FROM order_item_components WHERE order_id=:'sale';
INSERT INTO shipment_events (shipment_id,sequence_number,actor_id,status,custody,attempt_number,failure_reason)
    VALUES (:'shipment',1,:'staff','in_transit','carrier',NULL,NULL),
           (:'shipment',2,:'staff','failed_attempt','carrier',1,'Unreachable');
CALL pg_temp.rejects('23514', format($$INSERT INTO shipment_events
    (shipment_id,sequence_number,actor_id,status,custody) VALUES (%L,3,%L,'failed_attempt','shop')$$, :'shipment', :'staff'));
UPDATE order_item_components c SET state='issued',issued_cost=i.average_cost,cost_currency=i.cost_currency
    FROM inventory i WHERE c.order_id IN (:'sale',:'pickup') AND (c.location_id,c.variant_id)=(i.location_id,i.variant_id);
INSERT INTO stock_movements (operation_key,location_id,variant_id,order_id,line_number,event_type,physical_delta,reserved_delta,actor_id,reason)
    SELECT uuidv4(),location_id,variant_id,order_id,line_number,'issue',-quantity,-quantity,:'staff',
           CASE WHEN order_id=:'sale' THEN 'Dispatch' ELSE 'Pickup' END
    FROM order_item_components WHERE order_id IN (:'sale',:'pickup');
UPDATE inventory SET physical=physical-reserved,reserved=0,version=version+1 WHERE location_id=:'loc';
SELECT bool_and(i.physical=m.p AND i.reserved=m.r AND i.unavailable=m.u) AS balanced
    FROM inventory i JOIN (SELECT location_id,variant_id,sum(physical_delta) p,sum(reserved_delta) r,sum(unavailable_delta) u
    FROM stock_movements WHERE location_id=:'loc' GROUP BY location_id,variant_id) m USING (location_id,variant_id) \gset
CALL pg_temp.verify(:'balanced','Ledger agrees with balances after dispatch and pickup');
INSERT INTO payments (order_id,operation_key,method,amount,currency,status,collected_at,operator_id)
    VALUES (:'pickup',uuidv4(),'cash',300,'MAD','collected',now(),:'staff');
UPDATE shipments SET status='delivered',version=version+1 WHERE id=:'shipment';
INSERT INTO shipment_events (shipment_id,sequence_number,actor_id,status,custody,attempt_number)
    VALUES (:'shipment',3,:'staff','delivered','customer',2);
INSERT INTO payments (order_id,shipment_id,operation_key,method,amount,currency,status,collected_at,operator_id)
    VALUES (:'sale',:'shipment',uuidv4(),'cash',900,'MAD','collected',now(),:'staff')
    RETURNING id AS payment, operation_key AS payment_key \gset
CALL pg_temp.rejects('23505', format($$INSERT INTO payments (order_id,operation_key,method,amount,currency,status)
    VALUES (%L,%L,'cash',900,'MAD','pending')$$, :'sale', :'payment_key'));
CALL pg_temp.rejects('23503', format($$INSERT INTO payments (order_id,shipment_id,operation_key,method,amount,currency,status)
    VALUES (%L,%L,uuidv4(),'cash',300,'MAD','pending')$$, :'pickup', :'shipment'));
INSERT INTO carrier_settlements (carrier_id,reference,currency,period_start,period_end,status)
    VALUES (:'courier','FIXTURE-SETTLE','MAD',current_date,current_date,'open') RETURNING id AS settlement \gset
CALL pg_temp.rejects('23503', format($$INSERT INTO settlement_items
    (payment_id,shipment_id,settlement_id,carrier_id,currency,gross,fee) VALUES (%L,%L,%L,%L,'MAD',900,30)$$,
    :'payment', :'shipment', :'settlement', :'other_courier'));
CALL pg_temp.rejects('23503', format($$INSERT INTO settlement_items
    (payment_id,shipment_id,settlement_id,carrier_id,currency,gross,fee) VALUES (%L,%L,%L,%L,'MAD',901,30)$$,
    :'payment', :'shipment', :'settlement', :'courier'));
INSERT INTO settlement_items (payment_id,shipment_id,settlement_id,carrier_id,currency,gross,fee)
    VALUES (:'payment',:'shipment',:'settlement',:'courier','MAD',900,30) RETURNING net AS due \gset
CALL pg_temp.verify(:'due'::numeric=870,'Unremitted balance is independent of customer delivery fee');

\echo Returns and refunds
UPDATE orders SET status='completed',reservation_deadline=NULL,version=version+1 WHERE id IN (:'sale',:'pickup');
INSERT INTO returns (reference,order_id,reason,status,decided_by,decided_at)
    VALUES ('FIXTURE-RET',:'sale','Loose bottle','received',:'staff',now()) RETURNING id AS return_id \gset
INSERT INTO returns (reference,order_id,reason,status)
    VALUES ('FIXTURE-OTHER',:'pickup','Pickup','requested') RETURNING id AS other_return \gset
CALL pg_temp.rejects('23503', format('INSERT INTO return_items (return_id,order_id,line_number,requested)
    VALUES (%L,%L,1,1)', :'return_id', :'pickup'));
CALL pg_temp.rejects('23514', format('INSERT INTO return_items (return_id,order_id,line_number,requested,accepted)
    VALUES (%L,%L,1,1,2)', :'return_id', :'sale'));
INSERT INTO return_items VALUES (:'return_id',:'sale',2,1,1,1,'Resellable',360);
INSERT INTO stock_movements (operation_key,location_id,variant_id,order_id,line_number,event_type,physical_delta,unavailable_delta,actor_id,reason)
    VALUES (uuidv4(),:'loc',:'refill',:'sale',2,'return',1,1,:'staff','Await inspection')
    RETURNING operation_key AS received_key \gset
CALL pg_temp.rejects('23505', format($$INSERT INTO stock_movements
    (operation_key,location_id,variant_id,order_id,line_number,event_type,physical_delta,unavailable_delta,actor_id,reason)
    VALUES (%L,%L,%L,%L,2,'return',1,1,%L,'Duplicate')$$, :'received_key', :'loc', :'refill', :'sale', :'staff'));
UPDATE inventory SET physical=physical+1,unavailable=unavailable+1,version=version+1
    WHERE location_id=:'loc' AND variant_id=:'refill' RETURNING available AS held \gset
CALL pg_temp.verify(:held=0,'Receiving a returned item does not make it sellable');
INSERT INTO stock_movements (operation_key,location_id,variant_id,order_id,line_number,event_type,unavailable_delta,actor_id,reason)
    VALUES (uuidv4(),:'loc',:'refill',:'sale',2,'unblock',-1,:'staff','Inspection passed');
UPDATE inventory SET unavailable=unavailable-1,version=version+1
    WHERE location_id=:'loc' AND variant_id=:'refill' RETURNING available AS released \gset
CALL pg_temp.verify(:released=1,'Only inspected stock becomes sellable');
CALL pg_temp.rejects('23503', format($$INSERT INTO refunds
    (reference,operation_key,payment_id,order_id,return_id,amount,currency,method,reason,operator_id,status)
    VALUES ('FIXTURE-BAD',uuidv4(),%L,%L,%L,360,'MAD','cash','Wrong order',%L,'pending')$$,
    :'payment', :'sale', :'other_return', :'staff'));
CALL pg_temp.rejects('23503', format($$INSERT INTO refunds
    (reference,operation_key,payment_id,order_id,return_id,amount,currency,method,reason,operator_id,status)
    VALUES ('FIXTURE-BAD',uuidv4(),%L,%L,%L,360,'EUR','cash','Wrong currency',%L,'pending')$$,
    :'payment', :'sale', :'return_id', :'staff'));
INSERT INTO refunds (reference,operation_key,payment_id,order_id,return_id,amount,currency,method,reason,operator_id,status,processed_at)
    VALUES ('FIXTURE-REF',uuidv4(),:'payment',:'sale',:'return_id',360,'MAD','cash','Returned',:'staff','processed',now());
SET CONSTRAINTS ALL IMMEDIATE;
\if :rehearsing
    \ir plans.sql
\endif
ROLLBACK;
\echo Integrity checks passed, fixtures rolled back
