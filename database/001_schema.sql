-- Perfumera / PostgreSQL 18. Apply with apply.sql in an empty, isolated schema.
-- Domains permit NULL. Each column declares whether a value is required.
CREATE DOMAIN entity_id AS uuid
    CHECK (VALUE IS NULL OR uuid_extract_version(VALUE) IS NOT DISTINCT FROM 7);
CREATE DOMAIN nonblank AS text CHECK (VALUE ~ '[^[:space:]]');
CREATE DOMAIN page_slug AS text COLLATE "C"
    CHECK (length(VALUE) <= 120 AND VALUE ~ '[a-z]' AND VALUE !~ '[^a-z_-]');
CREATE DOMAIN locale_code AS text CHECK (VALUE IN ('fr', 'ar', 'en'));
CREATE DOMAIN country_code AS varchar(2) CHECK (VALUE COLLATE "C" ~ '^[A-Z]{2}$');
CREATE DOMAIN currency_code AS varchar(3) CHECK (VALUE COLLATE "C" ~ '^[A-Z]{3}$');
CREATE DOMAIN email_address AS text
    CHECK (length(VALUE) <= 254 AND VALUE ~ '^[^@[:space:]]+@[^@[:space:]]+[.][^@[:space:]]+$');
CREATE DOMAIN amount AS numeric(19,2) CHECK (VALUE >= 0 AND VALUE < 'Infinity'::numeric);
CREATE DOMAIN unit_cost AS numeric(19,6) CHECK (VALUE >= 0 AND VALUE < 'Infinity'::numeric);
CREATE DOMAIN edit_version AS bigint DEFAULT 0 CHECK (VALUE >= 0);
CREATE DOMAIN publication_state AS text CHECK (VALUE IN ('draft', 'published', 'archived'));

-- Markets and delivery
CREATE TABLE markets (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    code nonblank NOT NULL UNIQUE,
    country country_code NOT NULL,
    currency currency_code NOT NULL,
    time_zone nonblank NOT NULL,
    open_weekdays bit(7) NOT NULL DEFAULT B'1111110' CHECK (open_weekdays <> B'0000000'),
    confirmation_days integer NOT NULL DEFAULT 2 CHECK (confirmation_days > 0),
    pickup_days integer NOT NULL DEFAULT 6 CHECK (pickup_days > 0),
    attempt_limit integer NOT NULL DEFAULT 2 CHECK (attempt_limit > 0),
    version edit_version NOT NULL,
    UNIQUE (id, currency)
);

CREATE TABLE market_holidays (
    market_id entity_id REFERENCES markets ON DELETE CASCADE,
    holiday date,
    label nonblank NOT NULL,
    PRIMARY KEY (market_id, holiday)
);

CREATE TABLE delivery_zones (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    market_id entity_id NOT NULL,
    name nonblank NOT NULL,
    currency currency_code NOT NULL,
    fee amount NOT NULL,
    free_threshold amount,
    version edit_version NOT NULL,
    UNIQUE (market_id, name),
    UNIQUE (id, market_id),
    FOREIGN KEY (market_id, currency) REFERENCES markets (id, currency)
);

CREATE TABLE delivery_cities (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    market_id entity_id NOT NULL,
    zone_id entity_id NOT NULL,
    code nonblank NOT NULL,
    name nonblank NOT NULL,
    is_free_delivery boolean NOT NULL DEFAULT false,
    version edit_version NOT NULL,
    UNIQUE (market_id, code),
    UNIQUE (id, market_id),
    FOREIGN KEY (zone_id, market_id) REFERENCES delivery_zones (id, market_id)
);

CREATE TABLE locations (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    market_id entity_id NOT NULL REFERENCES markets,
    code nonblank NOT NULL UNIQUE,
    name nonblank NOT NULL,
    pickup_instructions nonblank,
    UNIQUE (id, market_id)
);

-- Identity, grants and audit
CREATE TABLE users (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    email email_address UNIQUE,
    full_name nonblank,
    phone nonblank,
    password_hash nonblank,
    credential_version bigint NOT NULL DEFAULT 0 CHECK (credential_version >= 0),
    role text NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'STAFF', 'ADMIN')),
    created_at timestamptz NOT NULL DEFAULT now(),
    anonymized_at timestamptz,
    version edit_version NOT NULL,
    UNIQUE (id, role),
    CHECK (CASE WHEN anonymized_at IS NULL
                THEN num_nonnulls(email, full_name, phone, password_hash) = 4
                ELSE num_nonnulls(email, full_name, phone, password_hash) = 0 AND role = 'USER' END)
);

CREATE TABLE addresses (
    user_id entity_id PRIMARY KEY REFERENCES users ON DELETE CASCADE,
    street nonblank NOT NULL,
    city nonblank NOT NULL,
    postal_code nonblank NOT NULL,
    country country_code NOT NULL,
    building_details nonblank,
    version edit_version NOT NULL
);

CREATE TABLE permissions (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    code nonblank NOT NULL UNIQUE
);

CREATE TABLE staff_permissions (
    user_id entity_id,
    permission_id entity_id REFERENCES permissions,
    role text GENERATED ALWAYS AS ('STAFF') STORED NOT NULL,
    PRIMARY KEY (user_id, permission_id),
    FOREIGN KEY (user_id, role) REFERENCES users (id, role) ON DELETE CASCADE
);

CREATE TABLE audit_events (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    actor_id entity_id REFERENCES users,
    system_actor nonblank,
    action nonblank NOT NULL,
    target_kind nonblank NOT NULL,
    target_id entity_id NOT NULL,
    changes jsonb NOT NULL DEFAULT '{}' CHECK (jsonb_typeof(changes) = 'object'),
    reason nonblank,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    CHECK (num_nonnulls(actor_id, system_actor) = 1)
);
CREATE INDEX audit_target ON audit_events (target_kind, target_id, occurred_at DESC, id DESC);

-- Catalog, pages and formulations
CREATE TABLE images (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    object_key nonblank NOT NULL UNIQUE,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE brands (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    name nonblank NOT NULL UNIQUE,
    origin_country country_code,
    logo_id entity_id REFERENCES images,
    archived_at timestamptz
);

CREATE TABLE products (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    brand_id entity_id NOT NULL REFERENCES brands,
    name nonblank NOT NULL,
    collection nonblank,
    status publication_state NOT NULL DEFAULT 'draft',
    version edit_version NOT NULL,
    UNIQUE NULLS NOT DISTINCT (brand_id, name, collection)
);

CREATE TABLE concentrations (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    code nonblank NOT NULL UNIQUE,
    name nonblank NOT NULL
);

CREATE TABLE product_pages (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    product_id entity_id NOT NULL REFERENCES products,
    page_kind text NOT NULL CHECK (page_kind IN ('fragrance', 'gift_set')),
    concentration_id entity_id REFERENCES concentrations,
    slug page_slug NOT NULL UNIQUE,
    UNIQUE NULLS NOT DISTINCT (product_id, page_kind, concentration_id),
    CHECK (page_kind = 'fragrance' OR concentration_id IS NULL)
);

CREATE TABLE fragrances (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    product_id entity_id NOT NULL REFERENCES products,
    concentration_id entity_id REFERENCES concentrations,
    name nonblank NOT NULL,
    release_year integer CHECK (release_year > 0),
    audience nonblank,
    version edit_version NOT NULL,
    UNIQUE (id, product_id)
);
CREATE INDEX formulation_page ON fragrances (product_id, concentration_id);

CREATE TABLE product_variants (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    product_id entity_id NOT NULL REFERENCES products,
    fragrance_id entity_id,
    packaging text NOT NULL CHECK (packaging IN ('bottle', 'refill', 'gift_set')),
    is_bundle boolean GENERATED ALWAYS AS (packaging = 'gift_set') STORED NOT NULL,
    volume_ml numeric(10,3) CHECK (volume_ml > 0 AND volume_ml < 'Infinity'::numeric),
    sku nonblank NOT NULL UNIQUE,
    barcode nonblank UNIQUE,
    status publication_state NOT NULL DEFAULT 'draft',
    is_featured boolean NOT NULL DEFAULT false,
    version edit_version NOT NULL,
    FOREIGN KEY (fragrance_id, product_id) REFERENCES fragrances (id, product_id),
    UNIQUE (id, is_bundle),
    CHECK (CASE WHEN is_bundle THEN fragrance_id IS NULL AND volume_ml IS NULL
                ELSE fragrance_id IS NOT NULL AND volume_ml IS NOT NULL END)
);
CREATE INDEX family_listings ON product_variants (product_id, fragrance_id);

-- Typed foreign keys prevent nested bundles and independent stock for sets.
CREATE TABLE bundle_components (
    bundle_id entity_id,
    component_id entity_id,
    units integer NOT NULL CHECK (units > 0),
    bundle_is_set boolean GENERATED ALWAYS AS (true) STORED NOT NULL,
    component_is_set boolean GENERATED ALWAYS AS (false) STORED NOT NULL,
    PRIMARY KEY (bundle_id, component_id),
    FOREIGN KEY (bundle_id, bundle_is_set) REFERENCES product_variants (id, is_bundle) ON DELETE CASCADE,
    FOREIGN KEY (component_id, component_is_set) REFERENCES product_variants (id, is_bundle),
    CHECK (bundle_id <> component_id)
);
CREATE INDEX sets_by_component ON bundle_components (component_id);

CREATE TABLE product_prices (
    variant_id entity_id REFERENCES product_variants,
    market_id entity_id,
    currency currency_code NOT NULL,
    price amount NOT NULL CHECK (price > 0),
    version edit_version NOT NULL,
    PRIMARY KEY (variant_id, market_id),
    FOREIGN KEY (market_id, currency) REFERENCES markets (id, currency)
);
CREATE INDEX market_prices ON product_prices (market_id, price, variant_id);

CREATE TABLE perfumers (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    name nonblank NOT NULL
);

CREATE TABLE fragrance_perfumers (
    fragrance_id entity_id REFERENCES fragrances ON DELETE CASCADE,
    perfumer_id entity_id REFERENCES perfumers,
    PRIMARY KEY (fragrance_id, perfumer_id)
);

CREATE TABLE fragrance_families (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    code nonblank NOT NULL UNIQUE
);

CREATE TABLE fragrance_family_memberships (
    fragrance_id entity_id REFERENCES fragrances ON DELETE CASCADE,
    family_id entity_id REFERENCES fragrance_families,
    is_primary boolean NOT NULL DEFAULT false,
    PRIMARY KEY (fragrance_id, family_id)
);
CREATE UNIQUE INDEX one_primary_family ON fragrance_family_memberships (fragrance_id) WHERE is_primary;
CREATE INDEX family_filter ON fragrance_family_memberships (family_id, fragrance_id);

CREATE TABLE notes (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    code nonblank NOT NULL UNIQUE
);

CREATE TABLE fragrance_notes (
    fragrance_id entity_id REFERENCES fragrances ON DELETE CASCADE,
    note_id entity_id REFERENCES notes,
    position text CHECK (position IN ('top', 'heart', 'base', 'unspecified')),
    display_order integer NOT NULL CHECK (display_order >= 0),
    PRIMARY KEY (fragrance_id, note_id, position),
    UNIQUE (fragrance_id, position, display_order)
);
CREATE INDEX note_filter ON fragrance_notes (note_id, fragrance_id);

CREATE TABLE fragrance_inspirations (
    fragrance_id entity_id REFERENCES fragrances ON DELETE CASCADE,
    inspiration_id entity_id REFERENCES fragrances,
    PRIMARY KEY (fragrance_id, inspiration_id),
    CHECK (fragrance_id <> inspiration_id)
);

-- Localization and media
CREATE TABLE brand_translations (
    brand_id entity_id REFERENCES brands ON DELETE CASCADE,
    locale locale_code,
    name nonblank,
    description nonblank NOT NULL,
    PRIMARY KEY (brand_id, locale)
);

CREATE TABLE product_translations (
    product_id entity_id REFERENCES products ON DELETE CASCADE,
    locale locale_code,
    name nonblank,
    story nonblank NOT NULL,
    PRIMARY KEY (product_id, locale)
);

CREATE TABLE fragrance_translations (
    fragrance_id entity_id REFERENCES fragrances ON DELETE CASCADE,
    locale locale_code,
    display_name nonblank NOT NULL,
    description nonblank NOT NULL,
    PRIMARY KEY (fragrance_id, locale)
);

CREATE TABLE fragrance_family_translations (
    family_id entity_id REFERENCES fragrance_families ON DELETE CASCADE,
    locale locale_code,
    label nonblank NOT NULL,
    PRIMARY KEY (family_id, locale)
);

CREATE TABLE note_translations (
    note_id entity_id REFERENCES notes ON DELETE CASCADE,
    locale locale_code,
    name nonblank NOT NULL,
    PRIMARY KEY (note_id, locale)
);

CREATE TABLE image_translations (
    image_id entity_id REFERENCES images ON DELETE CASCADE,
    locale locale_code,
    alt_text nonblank NOT NULL,
    PRIMARY KEY (image_id, locale)
);

CREATE TABLE catalog_images (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    image_id entity_id NOT NULL REFERENCES images,
    product_id entity_id REFERENCES products ON DELETE CASCADE,
    fragrance_id entity_id REFERENCES fragrances ON DELETE CASCADE,
    variant_id entity_id REFERENCES product_variants ON DELETE CASCADE,
    display_order integer NOT NULL CHECK (display_order >= 0),
    CHECK (num_nonnulls(product_id, fragrance_id, variant_id) = 1)
);
CREATE UNIQUE INDEX product_gallery ON catalog_images (product_id, display_order) WHERE product_id IS NOT NULL;
CREATE UNIQUE INDEX fragrance_gallery ON catalog_images (fragrance_id, display_order) WHERE fragrance_id IS NOT NULL;
CREATE UNIQUE INDEX variant_gallery ON catalog_images (variant_id, display_order) WHERE variant_id IS NOT NULL;

CREATE TABLE articles (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    author_id entity_id NOT NULL REFERENCES users,
    cover_id entity_id REFERENCES images,
    slug page_slug NOT NULL UNIQUE,
    status publication_state NOT NULL DEFAULT 'draft',
    publish_at timestamptz,
    version edit_version NOT NULL,
    CHECK (status <> 'published' OR publish_at IS NOT NULL)
);
CREATE INDEX scheduled_articles ON articles (publish_at DESC, id DESC) WHERE status = 'published';

CREATE TABLE article_translations (
    article_id entity_id REFERENCES articles ON DELETE CASCADE,
    locale locale_code,
    title nonblank,
    introduction nonblank,
    body nonblank,
    is_ready boolean NOT NULL DEFAULT false,
    PRIMARY KEY (article_id, locale),
    CHECK (NOT is_ready OR num_nonnulls(title, introduction, body) = 3)
);

CREATE TABLE article_products (
    article_id entity_id REFERENCES articles ON DELETE CASCADE,
    product_id entity_id REFERENCES products,
    display_order integer NOT NULL CHECK (display_order >= 0),
    PRIMARY KEY (article_id, product_id),
    UNIQUE (article_id, display_order)
);

-- Personal lists. A merge key is global, including across changes of account.
CREATE TABLE cart_items (
    user_id entity_id REFERENCES users ON DELETE CASCADE,
    variant_id entity_id REFERENCES product_variants,
    quantity integer NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (user_id, variant_id)
);

CREATE TABLE wishlist_items (
    user_id entity_id REFERENCES users ON DELETE CASCADE,
    variant_id entity_id REFERENCES product_variants,
    saved_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, variant_id)
);

CREATE TABLE guest_merges (
    merge_key uuid PRIMARY KEY,
    user_id entity_id NOT NULL REFERENCES users,
    merged_at timestamptz NOT NULL DEFAULT now()
);

-- Inventory and offers
CREATE TABLE inventory (
    location_id entity_id REFERENCES locations,
    variant_id entity_id,
    is_bundle boolean GENERATED ALWAYS AS (false) STORED NOT NULL,
    physical integer NOT NULL DEFAULT 0 CHECK (physical >= 0),
    reserved integer NOT NULL DEFAULT 0 CHECK (reserved >= 0),
    unavailable integer NOT NULL DEFAULT 0 CHECK (unavailable >= 0),
    available integer GENERATED ALWAYS AS (physical - reserved - unavailable) VIRTUAL,
    average_cost unit_cost NOT NULL DEFAULT 0,
    cost_currency currency_code NOT NULL,
    version edit_version NOT NULL,
    PRIMARY KEY (location_id, variant_id),
    UNIQUE (location_id, variant_id, cost_currency),
    FOREIGN KEY (variant_id, is_bundle) REFERENCES product_variants (id, is_bundle),
    CHECK (reserved <= physical - unavailable)
);
CREATE INDEX variant_stock ON inventory (variant_id, location_id);

CREATE DOMAIN offer_kind AS text CHECK (VALUE IN ('product', 'code', 'automatic'));

CREATE TABLE promotions (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    market_id entity_id NOT NULL,
    kind offer_kind NOT NULL,
    label nonblank NOT NULL,
    code nonblank,
    currency currency_code NOT NULL,
    percentage numeric(7,4) CHECK (percentage > 0 AND percentage <= 100),
    fixed_amount amount CHECK (fixed_amount > 0),
    minimum_purchase amount NOT NULL DEFAULT 0,
    starts_at timestamptz NOT NULL,
    ends_at timestamptz,
    redemption_limit integer CHECK (redemption_limit > 0),
    customer_limit integer CHECK (customer_limit > 0),
    version edit_version NOT NULL,
    FOREIGN KEY (market_id, currency) REFERENCES markets (id, currency),
    UNIQUE (market_id, code),
    UNIQUE (id, market_id, kind),
    CHECK ((kind = 'code') = (code IS NOT NULL)),
    CHECK (num_nonnulls(percentage, fixed_amount) = 1),
    CHECK (ends_at > starts_at)
);

CREATE TABLE promotion_products (
    promotion_id entity_id REFERENCES promotions ON DELETE CASCADE,
    product_id entity_id REFERENCES products,
    PRIMARY KEY (promotion_id, product_id)
);
CREATE INDEX product_offers ON promotion_products (product_id, promotion_id);

-- Orders and private contact snapshots
CREATE DOMAIN order_status AS text CHECK (VALUE IN
    ('placed', 'confirmed', 'preparing', 'ready', 'dispatched', 'completed', 'cancelled', 'expired', 'undelivered'));

CREATE TABLE orders (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    reference nonblank NOT NULL UNIQUE,
    slug page_slug NOT NULL UNIQUE,
    checkout_request_id uuid NOT NULL UNIQUE
        CHECK (uuid_extract_version(checkout_request_id) IS NOT DISTINCT FROM 4),
    buyer_kind text NOT NULL CHECK (buyer_kind IN ('account', 'guest')),
    user_id entity_id REFERENCES users,
    guest_proof_digest bytea CHECK (octet_length(guest_proof_digest) > 0),
    market_id entity_id NOT NULL,
    currency currency_code NOT NULL,
    method text NOT NULL CHECK (method IN ('pickup', 'delivery')),
    pickup_location_id entity_id,
    pickup_instructions nonblank,
    subtotal amount NOT NULL CHECK (subtotal > 0),
    discount_amount amount NOT NULL DEFAULT 0 CHECK (discount_amount <= subtotal),
    delivery_fee amount NOT NULL,
    total amount GENERATED ALWAYS AS (subtotal - discount_amount + delivery_fee) STORED NOT NULL,
    placed_at timestamptz NOT NULL DEFAULT now(),
    reservation_deadline timestamptz,
    status order_status NOT NULL DEFAULT 'placed',
    version edit_version NOT NULL,
    FOREIGN KEY (market_id, currency) REFERENCES markets (id, currency),
    FOREIGN KEY (pickup_location_id, market_id) REFERENCES locations (id, market_id),
    UNIQUE (id, buyer_kind),
    UNIQUE (id, market_id, method),
    UNIQUE (id, market_id),
    UNIQUE (id, currency),
    UNIQUE (id, status),
    CHECK ((buyer_kind = 'account') = (user_id IS NOT NULL)),
    CHECK ((buyer_kind = 'guest') = (guest_proof_digest IS NOT NULL)),
    CHECK (CASE WHEN method = 'pickup' THEN pickup_location_id IS NOT NULL
                AND pickup_instructions IS NOT NULL AND delivery_fee = 0
                AND status NOT IN ('dispatched', 'undelivered')
                ELSE pickup_location_id IS NULL AND pickup_instructions IS NULL END),
    CHECK ((status = 'placed' OR (status = 'ready' AND method = 'pickup'))
           = (reservation_deadline IS NOT NULL)),
    CHECK (isfinite(reservation_deadline) AND reservation_deadline > placed_at)
);
CREATE INDEX buyer_history ON orders (user_id, placed_at DESC, id DESC) WHERE user_id IS NOT NULL;
CREATE INDEX staff_queue ON orders (status, placed_at, id);
CREATE INDEX pending_deadlines ON orders (reservation_deadline, id) WHERE reservation_deadline IS NOT NULL;

CREATE TABLE order_contacts (
    order_id entity_id PRIMARY KEY,
    buyer_kind text NOT NULL,
    market_id entity_id NOT NULL,
    method text NOT NULL,
    full_name nonblank NOT NULL,
    phone nonblank NOT NULL,
    email email_address,
    city_id entity_id,
    city_name nonblank,
    street nonblank,
    postal_code nonblank,
    country country_code,
    building_details nonblank,
    FOREIGN KEY (order_id, buyer_kind) REFERENCES orders (id, buyer_kind),
    FOREIGN KEY (order_id, market_id, method) REFERENCES orders (id, market_id, method),
    FOREIGN KEY (city_id, market_id) REFERENCES delivery_cities (id, market_id),
    CHECK (buyer_kind <> 'guest' OR email IS NOT NULL),
    CHECK (CASE WHEN method = 'delivery'
                THEN num_nonnulls(city_id, city_name, street, postal_code, country) = 5
                ELSE num_nonnulls(city_id, city_name, street, postal_code, country, building_details) = 0 END)
);
-- Allow the order to be inserted first, but never commit it without a contact.
ALTER TABLE orders ADD CONSTRAINT orders_require_contact FOREIGN KEY (id)
    REFERENCES order_contacts (order_id) DEFERRABLE INITIALLY DEFERRED;

CREATE TABLE delivery_instructions (
    order_id entity_id PRIMARY KEY,
    market_id entity_id NOT NULL,
    method text GENERATED ALWAYS AS ('delivery') STORED NOT NULL,
    instructions nonblank NOT NULL,
    remove_at timestamptz NOT NULL CHECK (isfinite(remove_at)),
    FOREIGN KEY (order_id, market_id, method) REFERENCES orders (id, market_id, method)
);
CREATE INDEX instruction_expiry ON delivery_instructions (remove_at);

CREATE TABLE guest_order_links (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    order_id entity_id NOT NULL,
    buyer_kind text GENERATED ALWAYS AS ('guest') STORED NOT NULL,
    token_digest bytea NOT NULL UNIQUE CHECK (octet_length(token_digest) > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL CHECK (isfinite(expires_at) AND expires_at > created_at),
    revoked_at timestamptz CHECK (revoked_at >= created_at),
    FOREIGN KEY (order_id, buyer_kind) REFERENCES orders (id, buyer_kind)
);
CREATE INDEX guest_grants ON guest_order_links (order_id);
CREATE INDEX guest_link_expiry ON guest_order_links (expires_at);

CREATE TABLE order_items (
    order_id entity_id REFERENCES orders,
    line_number integer CHECK (line_number > 0),
    variant_id entity_id NOT NULL REFERENCES product_variants,
    sku nonblank NOT NULL,
    display_name nonblank NOT NULL,
    image_key nonblank,
    quantity integer NOT NULL CHECK (quantity > 0),
    unit_price amount NOT NULL CHECK (unit_price > 0),
    net_amount amount NOT NULL CHECK (net_amount <= quantity * unit_price),
    discount_amount amount GENERATED ALWAYS AS (quantity * unit_price - net_amount) STORED NOT NULL,
    PRIMARY KEY (order_id, line_number),
    UNIQUE (order_id, line_number, discount_amount)
);
CREATE INDEX variant_sales ON order_items (variant_id);

CREATE TABLE order_events (
    order_id entity_id REFERENCES orders,
    sequence_number integer CHECK (sequence_number > 0),
    event_type nonblank NOT NULL,
    previous_status order_status,
    status order_status NOT NULL,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    actor_kind text NOT NULL CHECK (actor_kind IN ('user', 'guest', 'system')),
    actor_id entity_id REFERENCES users,
    reason nonblank,
    old_deadline timestamptz,
    new_deadline timestamptz,
    PRIMARY KEY (order_id, sequence_number),
    CHECK ((actor_kind = 'user') = (actor_id IS NOT NULL)),
    CHECK (CASE WHEN event_type = 'extension' THEN actor_id IS NOT NULL AND reason IS NOT NULL
                AND old_deadline IS NOT NULL AND new_deadline IS NOT NULL
                AND isfinite(new_deadline) AND new_deadline > old_deadline
                ELSE old_deadline IS NULL AND new_deadline IS NULL END)
);

CREATE TABLE order_discounts (
    order_id entity_id,
    promotion_id entity_id,
    market_id entity_id NOT NULL,
    kind offer_kind NOT NULL,
    label nonblank NOT NULL,
    code nonblank,
    amount amount NOT NULL CHECK (amount > 0),
    PRIMARY KEY (order_id, promotion_id),
    FOREIGN KEY (order_id, market_id) REFERENCES orders (id, market_id),
    FOREIGN KEY (promotion_id, market_id, kind) REFERENCES promotions (id, market_id, kind),
    CHECK ((kind = 'code') = (code IS NOT NULL))
);
CREATE UNIQUE INDEX one_code_per_order ON order_discounts (order_id) WHERE kind = 'code';
CREATE INDEX promotion_uses ON order_discounts (promotion_id, order_id);

CREATE TABLE order_item_discounts (
    order_id entity_id,
    line_number integer,
    promotion_id entity_id NOT NULL,
    amount amount NOT NULL CHECK (amount > 0),
    PRIMARY KEY (order_id, line_number),
    FOREIGN KEY (order_id, line_number, amount) REFERENCES order_items (order_id, line_number, discount_amount),
    FOREIGN KEY (order_id, promotion_id) REFERENCES order_discounts
);

-- Physical allocations and immutable movement deltas
CREATE TABLE order_item_components (
    order_id entity_id,
    line_number integer,
    location_id entity_id,
    variant_id entity_id,
    market_id entity_id NOT NULL,
    units_per_item integer NOT NULL CHECK (units_per_item > 0),
    quantity integer NOT NULL CHECK (quantity > 0),
    state text NOT NULL CHECK (state IN ('reserved', 'released', 'issued')),
    issued_cost unit_cost,
    cost_currency currency_code,
    PRIMARY KEY (order_id, line_number, location_id, variant_id),
    FOREIGN KEY (order_id, line_number) REFERENCES order_items,
    FOREIGN KEY (order_id, market_id) REFERENCES orders (id, market_id),
    FOREIGN KEY (location_id, market_id) REFERENCES locations (id, market_id),
    FOREIGN KEY (location_id, variant_id) REFERENCES inventory,
    FOREIGN KEY (location_id, variant_id, cost_currency) REFERENCES inventory (location_id, variant_id, cost_currency),
    CHECK ((state = 'issued') = (issued_cost IS NOT NULL)),
    CHECK ((issued_cost IS NULL) = (cost_currency IS NULL))
);
CREATE INDEX active_allocations ON order_item_components (location_id, variant_id, order_id)
    WHERE state = 'reserved';

CREATE TABLE stock_movements (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    operation_key uuid NOT NULL UNIQUE,
    location_id entity_id NOT NULL,
    variant_id entity_id NOT NULL,
    order_id entity_id,
    line_number integer,
    event_type text NOT NULL,
    physical_delta integer NOT NULL DEFAULT 0,
    reserved_delta integer NOT NULL DEFAULT 0,
    unavailable_delta integer NOT NULL DEFAULT 0,
    received_cost unit_cost,
    cost_currency currency_code,
    batch_code nonblank,
    actor_id entity_id REFERENCES users,
    system_actor nonblank,
    reason nonblank NOT NULL,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (location_id, variant_id) REFERENCES inventory,
    FOREIGN KEY (location_id, variant_id, cost_currency) REFERENCES inventory (location_id, variant_id, cost_currency),
    FOREIGN KEY (order_id, line_number, location_id, variant_id) REFERENCES order_item_components,
    CHECK ((order_id IS NULL) = (line_number IS NULL)),
    CHECK (num_nonnulls(actor_id, system_actor) = 1),
    CHECK ((event_type = 'receipt') = (received_cost IS NOT NULL)),
    CHECK ((received_cost IS NULL) = (cost_currency IS NULL)),
    CHECK (batch_code IS NULL OR event_type = 'receipt'),
    CHECK (CASE event_type
        WHEN 'receipt' THEN physical_delta > 0 AND reserved_delta = 0 AND unavailable_delta = 0
        WHEN 'reserve' THEN reserved_delta > 0 AND physical_delta = 0 AND unavailable_delta = 0 AND order_id IS NOT NULL
        WHEN 'release' THEN reserved_delta < 0 AND physical_delta = 0 AND unavailable_delta = 0 AND order_id IS NOT NULL
        WHEN 'issue' THEN physical_delta < 0 AND reserved_delta = physical_delta AND unavailable_delta = 0 AND order_id IS NOT NULL
        WHEN 'return' THEN physical_delta > 0 AND unavailable_delta = physical_delta AND reserved_delta = 0 AND order_id IS NOT NULL
        WHEN 'hold' THEN unavailable_delta > 0 AND physical_delta = 0 AND reserved_delta = 0
        WHEN 'unblock' THEN unavailable_delta < 0 AND physical_delta = 0 AND reserved_delta = 0
        WHEN 'write_off' THEN physical_delta < 0 AND unavailable_delta = physical_delta AND reserved_delta = 0
        WHEN 'adjustment' THEN (physical_delta, reserved_delta, unavailable_delta) <> (0, 0, 0)
        ELSE false END)
);
CREATE INDEX stock_history ON stock_movements (location_id, variant_id, occurred_at DESC, id DESC);
CREATE INDEX movement_order ON stock_movements (order_id, line_number) WHERE order_id IS NOT NULL;

-- Dispatch and custody
CREATE TABLE carriers (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    name nonblank NOT NULL,
    is_active boolean NOT NULL DEFAULT true,
    attempt_limit integer CHECK (attempt_limit > 0)
);

CREATE DOMAIN shipment_status AS text CHECK (VALUE IN
    ('pending', 'in_transit', 'failed_attempt', 'delivered', 'returning', 'returned', 'cancelled'));

CREATE TABLE shipments (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    reference nonblank NOT NULL UNIQUE,
    order_id entity_id NOT NULL,
    method text GENERATED ALWAYS AS ('delivery') STORED NOT NULL,
    market_id entity_id NOT NULL,
    location_id entity_id NOT NULL,
    driver_id entity_id REFERENCES users,
    carrier_id entity_id REFERENCES carriers,
    tracking_reference nonblank,
    status shipment_status NOT NULL DEFAULT 'pending',
    dispatched_at timestamptz,
    delivery_cost amount,
    version edit_version NOT NULL,
    UNIQUE (order_id, id),
    UNIQUE (id, order_id, location_id),
    UNIQUE (id, carrier_id),
    FOREIGN KEY (order_id, market_id, method) REFERENCES orders (id, market_id, method),
    FOREIGN KEY (location_id, market_id) REFERENCES locations (id, market_id),
    CHECK ((status NOT IN ('pending', 'cancelled')) = (dispatched_at IS NOT NULL)),
    CHECK (num_nonnulls(driver_id, carrier_id) <= 1),
    CHECK (dispatched_at IS NULL OR num_nonnulls(driver_id, carrier_id) = 1)
);
CREATE INDEX carrier_dispatches ON shipments (carrier_id, dispatched_at, id) WHERE carrier_id IS NOT NULL;

CREATE TABLE shipment_items (
    shipment_id entity_id,
    order_id entity_id NOT NULL,
    line_number integer,
    location_id entity_id NOT NULL,
    variant_id entity_id,
    quantity integer NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (shipment_id, line_number, variant_id),
    FOREIGN KEY (shipment_id, order_id, location_id) REFERENCES shipments (id, order_id, location_id),
    FOREIGN KEY (order_id, line_number, location_id, variant_id) REFERENCES order_item_components
);
CREATE INDEX shipped_components ON shipment_items (order_id, line_number, location_id, variant_id);

CREATE TABLE shipment_events (
    shipment_id entity_id REFERENCES shipments,
    sequence_number integer CHECK (sequence_number > 0),
    occurred_at timestamptz NOT NULL DEFAULT now(),
    actor_id entity_id NOT NULL REFERENCES users,
    status shipment_status NOT NULL,
    custody text NOT NULL CHECK (custody IN ('shop', 'driver', 'carrier', 'customer')),
    attempt_number integer CHECK (attempt_number > 0),
    failure_reason nonblank,
    override_reason nonblank,
    PRIMARY KEY (shipment_id, sequence_number),
    CHECK (status <> 'failed_attempt' OR (failure_reason IS NOT NULL AND attempt_number IS NOT NULL)),
    CHECK (CASE WHEN status = 'delivered' THEN custody = 'customer'
                WHEN status IN ('pending', 'cancelled', 'returned') THEN custody = 'shop'
                ELSE custody IN ('driver', 'carrier') END)
);

-- Customer collection and carrier remittance are separate facts.
CREATE TABLE payments (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    order_id entity_id NOT NULL,
    shipment_id entity_id,
    operation_key uuid NOT NULL UNIQUE,
    method text NOT NULL CHECK (method = 'cash'),
    amount amount NOT NULL CHECK (amount > 0),
    currency currency_code NOT NULL,
    status text NOT NULL CHECK (status IN ('pending', 'collected', 'void')),
    collected_at timestamptz,
    operator_id entity_id REFERENCES users,
    version edit_version NOT NULL,
    UNIQUE (id, order_id, currency, status),
    UNIQUE (id, shipment_id, currency, status, amount),
    FOREIGN KEY (order_id, currency) REFERENCES orders (id, currency),
    FOREIGN KEY (order_id, shipment_id) REFERENCES shipments (order_id, id),
    CHECK ((status = 'collected') = (collected_at IS NOT NULL)),
    CHECK (status <> 'collected' OR operator_id IS NOT NULL)
);
CREATE INDEX order_payments ON payments (order_id);
CREATE INDEX courier_collections ON payments (shipment_id, collected_at) WHERE status = 'collected' AND shipment_id IS NOT NULL;

CREATE TABLE carrier_settlements (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    carrier_id entity_id NOT NULL REFERENCES carriers,
    reference nonblank NOT NULL UNIQUE,
    currency currency_code NOT NULL,
    period_start date NOT NULL,
    period_end date NOT NULL CHECK (period_end >= period_start),
    funds_received amount NOT NULL DEFAULT 0,
    status text NOT NULL CHECK (status IN ('open', 'partial', 'settled', 'disputed')),
    version edit_version NOT NULL,
    UNIQUE (id, carrier_id, currency)
);
CREATE INDEX carrier_balances ON carrier_settlements (carrier_id, status, period_start, id);

CREATE TABLE settlement_items (
    payment_id entity_id PRIMARY KEY,
    shipment_id entity_id NOT NULL,
    settlement_id entity_id NOT NULL,
    carrier_id entity_id NOT NULL,
    currency currency_code NOT NULL,
    payment_status text GENERATED ALWAYS AS ('collected') STORED NOT NULL,
    gross amount NOT NULL,
    fee amount NOT NULL,
    net numeric(19,2) GENERATED ALWAYS AS (gross - fee) STORED NOT NULL,
    FOREIGN KEY (payment_id, shipment_id, currency, payment_status, gross)
        REFERENCES payments (id, shipment_id, currency, status, amount),
    FOREIGN KEY (shipment_id, carrier_id) REFERENCES shipments (id, carrier_id),
    FOREIGN KEY (settlement_id, carrier_id, currency) REFERENCES carrier_settlements (id, carrier_id, currency)
);
CREATE INDEX settlement_payments ON settlement_items (settlement_id);

-- Post-sale returns always refer to purchased lines, never loose set components.
CREATE TABLE returns (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    reference nonblank NOT NULL UNIQUE,
    order_id entity_id NOT NULL,
    order_status order_status GENERATED ALWAYS AS ('completed') STORED NOT NULL,
    requested_at timestamptz NOT NULL DEFAULT now(),
    reason nonblank NOT NULL,
    status text NOT NULL CHECK (status IN ('requested', 'approved', 'rejected', 'received', 'closed', 'cancelled')),
    decided_by entity_id REFERENCES users,
    decided_at timestamptz,
    decision_reason nonblank,
    version edit_version NOT NULL,
    UNIQUE (order_id, id),
    FOREIGN KEY (order_id, order_status) REFERENCES orders (id, status),
    CHECK ((decided_by IS NULL) = (decided_at IS NULL)),
    CHECK (decided_at >= requested_at),
    CHECK (status IN ('requested', 'cancelled') OR decided_at IS NOT NULL)
);

CREATE TABLE return_items (
    return_id entity_id,
    order_id entity_id NOT NULL,
    line_number integer,
    requested integer NOT NULL CHECK (requested > 0),
    accepted integer CHECK (accepted BETWEEN 0 AND requested),
    received integer NOT NULL DEFAULT 0 CHECK (received BETWEEN 0 AND requested),
    inspection_outcome nonblank,
    merchandise_amount amount,
    PRIMARY KEY (return_id, line_number),
    FOREIGN KEY (order_id, return_id) REFERENCES returns (order_id, id),
    FOREIGN KEY (order_id, line_number) REFERENCES order_items,
    CHECK (inspection_outcome IS NULL OR received > 0),
    CHECK (merchandise_amount IS NULL OR (accepted IS NOT NULL AND (accepted > 0 OR merchandise_amount = 0)))
);
CREATE INDEX returned_lines ON return_items (order_id, line_number);

CREATE TABLE refunds (
    id entity_id PRIMARY KEY DEFAULT uuidv7(),
    reference nonblank NOT NULL UNIQUE,
    operation_key uuid NOT NULL UNIQUE,
    payment_id entity_id NOT NULL,
    payment_status text GENERATED ALWAYS AS ('collected') STORED NOT NULL,
    order_id entity_id NOT NULL,
    return_id entity_id,
    amount amount NOT NULL CHECK (amount > 0),
    currency currency_code NOT NULL,
    method text NOT NULL CHECK (method IN ('cash', 'bank_transfer')),
    reason nonblank NOT NULL,
    operator_id entity_id NOT NULL REFERENCES users,
    status text NOT NULL CHECK (status IN ('pending', 'processed', 'failed', 'cancelled')),
    created_at timestamptz NOT NULL DEFAULT now(),
    processed_at timestamptz CHECK (processed_at >= created_at),
    version edit_version NOT NULL,
    FOREIGN KEY (payment_id, order_id, currency, payment_status) REFERENCES payments (id, order_id, currency, status),
    FOREIGN KEY (order_id, return_id) REFERENCES returns (order_id, id),
    CHECK ((status = 'processed') = (processed_at IS NOT NULL))
);
CREATE INDEX payment_refunds ON refunds (payment_id);
CREATE INDEX return_refunds ON refunds (return_id) WHERE return_id IS NOT NULL;

-- Ordinary writers correct a journal entry by posting a new event.
CREATE FUNCTION reject_history_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION '% is append-only', TG_TABLE_NAME USING ERRCODE = '23514';
END $$;

CREATE TRIGGER append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON audit_events
    FOR EACH STATEMENT EXECUTE FUNCTION reject_history_change();
CREATE TRIGGER append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON order_events
    FOR EACH STATEMENT EXECUTE FUNCTION reject_history_change();
CREATE TRIGGER append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON shipment_events
    FOR EACH STATEMENT EXECUTE FUNCTION reject_history_change();
CREATE TRIGGER append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON stock_movements
    FOR EACH STATEMENT EXECUTE FUNCTION reject_history_change();
CREATE TRIGGER append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON order_items
    FOR EACH STATEMENT EXECUTE FUNCTION reject_history_change();
CREATE TRIGGER append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON order_discounts
    FOR EACH STATEMENT EXECUTE FUNCTION reject_history_change();
CREATE TRIGGER append_only BEFORE UPDATE OR DELETE OR TRUNCATE ON order_item_discounts
    FOR EACH STATEMENT EXECUTE FUNCTION reject_history_change();

-- Only lifecycle fields on an order and its allocations may change after checkout.
CREATE TRIGGER preserve_receipt BEFORE UPDATE OF
    id, reference, slug, checkout_request_id, buyer_kind, user_id, guest_proof_digest, market_id, currency, method,
    pickup_location_id, pickup_instructions, subtotal, discount_amount, delivery_fee, placed_at
    ON orders FOR EACH ROW EXECUTE FUNCTION reject_history_change();
CREATE TRIGGER preserve_contact BEFORE UPDATE ON order_contacts
    FOR EACH ROW EXECUTE FUNCTION reject_history_change();
CREATE TRIGGER preserve_allocation BEFORE UPDATE OF
    order_id, line_number, location_id, variant_id, market_id, units_per_item, quantity
    OR DELETE ON order_item_components FOR EACH ROW EXECUTE FUNCTION reject_history_change();
