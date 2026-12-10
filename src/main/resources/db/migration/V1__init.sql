-- Consolidated schema of the former main, order, media and blog services.

CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- media ---------------------------------------------------------------------
CREATE TABLE media_images
(
    id           bigserial PRIMARY KEY,
    file_name    text        NOT NULL,
    content_type text        NOT NULL,
    size_bytes   bigint      NOT NULL,
    data         bytea       NOT NULL,
    created_at   timestamp   NOT NULL DEFAULT now()
);

-- accounts ------------------------------------------------------------------
CREATE TABLE address_deliveries
(
    id                bigserial PRIMARY KEY,
    country           text NOT NULL,
    region            text,
    city              text NOT NULL,
    operator_name     text NOT NULL,
    number_department integer,
    zip_code          integer,
    delivery_details  text
);

CREATE TABLE users
(
    id                       bigserial PRIMARY KEY,
    user_name                text      NOT NULL UNIQUE,
    password                 text      NOT NULL,
    email                    text      NOT NULL UNIQUE,
    phone                    text UNIQUE,
    first_name               text,
    last_name                text,
    birthday                 date,
    role                     text      NOT NULL CHECK (role IN ('USER', 'ADMIN')),
    account_status           text      NOT NULL CHECK (account_status IN ('INACTIVE', 'ACTIVE', 'BANNED')),
    address_id               bigint REFERENCES address_deliveries (id),
    verification_token       text UNIQUE,
    verification_token_time  timestamp,
    password_reset_token     text UNIQUE,
    password_reset_expires   timestamp,
    created_at               timestamp,
    updated_at               timestamp
);

-- catalog -------------------------------------------------------------------
CREATE TABLE products
(
    id          bigserial PRIMARY KEY,
    name        text           NOT NULL UNIQUE,
    description text           NOT NULL,
    price_ua    numeric(10, 2) NOT NULL CHECK (price_ua > 0),
    price_eu    numeric(10, 2) NOT NULL CHECK (price_eu > 0),
    status      text           NOT NULL DEFAULT 'PRESENT' CHECK (status IN ('PRESENT', 'DELETED')),
    type        text           NOT NULL DEFAULT 'TEA' CHECK (type IN ('TEA', 'MUSHROOMS', 'JAMS', 'HERBS', 'OTHERS'))
);

CREATE INDEX products_search_idx ON products USING gin (name gin_trgm_ops, description gin_trgm_ops);

CREATE TABLE product_images
(
    image_id   bigint PRIMARY KEY REFERENCES media_images (id),
    product_id bigint NOT NULL REFERENCES products (id) ON DELETE CASCADE
);

CREATE INDEX product_images_product_idx ON product_images (product_id);

-- ordering ------------------------------------------------------------------
CREATE TABLE orders
(
    id         bigserial PRIMARY KEY,
    user_id    bigint    NOT NULL REFERENCES users (id),
    status     text      NOT NULL CHECK (status IN ('IN_PROGRESS', 'FULFILLED', 'DECLINED')),
    created_at timestamp NOT NULL DEFAULT now()
);

CREATE INDEX orders_user_idx ON orders (user_id);
CREATE INDEX orders_status_idx ON orders (status);

-- Prices are copied at checkout so that later price changes don't rewrite history.
CREATE TABLE order_items
(
    id         bigserial PRIMARY KEY,
    order_id   bigint         NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    product_id bigint         NOT NULL REFERENCES products (id),
    quantity   integer        NOT NULL CHECK (quantity > 0),
    price_ua   numeric(10, 2) NOT NULL,
    price_eu   numeric(10, 2) NOT NULL,
    UNIQUE (order_id, product_id)
);

-- content -------------------------------------------------------------------
CREATE TABLE info
(
    id         bigserial PRIMARY KEY,
    content_ua text NOT NULL,
    content_eu text NOT NULL
);

-- blog ----------------------------------------------------------------------
CREATE TABLE posts
(
    id         bigserial PRIMARY KEY,
    title      text      NOT NULL,
    subtitle   text,
    content    text      NOT NULL,
    author     text      NOT NULL,
    created_at timestamp NOT NULL
);

CREATE TABLE post_images
(
    image_id bigint PRIMARY KEY REFERENCES media_images (id),
    name     text   NOT NULL,
    post_id  bigint NOT NULL REFERENCES posts (id) ON DELETE CASCADE,
    UNIQUE (post_id, name)
);
