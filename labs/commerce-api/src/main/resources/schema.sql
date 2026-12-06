CREATE TABLE IF NOT EXISTS lab_members(
 id BIGINT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(40) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL, display_name VARCHAR(80) NOT NULL, role VARCHAR(10) NOT NULL CHECK(role IN ('USER','ADMIN'))
);
CREATE TABLE IF NOT EXISTS lab_products(
 id BIGINT AUTO_INCREMENT PRIMARY KEY, sku VARCHAR(40) NOT NULL UNIQUE, name VARCHAR(120) NOT NULL,
 price BIGINT NOT NULL CHECK(price>0), stock INT NOT NULL CHECK(stock>=0), active BOOLEAN NOT NULL
);
CREATE TABLE IF NOT EXISTS lab_orders(
 id BIGINT AUTO_INCREMENT PRIMARY KEY, member_id BIGINT NOT NULL,
 product_id BIGINT NOT NULL, request_key VARCHAR(80) NOT NULL,
 quantity INT NOT NULL CHECK(quantity>0), unit_price BIGINT NOT NULL CHECK(unit_price>0),
 status VARCHAR(10) NOT NULL CHECK(status IN ('PENDING','PAID')), UNIQUE(member_id,request_key), FOREIGN KEY(member_id) REFERENCES lab_members(id), FOREIGN KEY(product_id) REFERENCES lab_products(id)
);
CREATE TABLE IF NOT EXISTS lab_payments(
 id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL UNIQUE,
 member_id BIGINT NOT NULL, request_key VARCHAR(80) NOT NULL,
 amount BIGINT NOT NULL CHECK(amount>0), UNIQUE(member_id,request_key), FOREIGN KEY(member_id) REFERENCES lab_members(id), FOREIGN KEY(order_id) REFERENCES lab_orders(id)
);

CREATE TABLE IF NOT EXISTS lab_auth_sessions (
 sid VARCHAR(36) PRIMARY KEY, member_id BIGINT NOT NULL, refresh_hash VARCHAR(64) NOT NULL UNIQUE,
 generation INT NOT NULL, expires_at BIGINT NOT NULL, revoked BOOLEAN NOT NULL,
 FOREIGN KEY(member_id) REFERENCES lab_members(id)
);
CREATE TABLE IF NOT EXISTS lab_consumed_refresh (
 refresh_hash VARCHAR(64) PRIMARY KEY, sid VARCHAR(36) NOT NULL,
 FOREIGN KEY(sid) REFERENCES lab_auth_sessions(sid)
);

CREATE TABLE IF NOT EXISTS lab_pg_intents (
 order_id BIGINT PRIMARY KEY, provider_order_id VARCHAR(64) NOT NULL UNIQUE, payment_key VARCHAR(200) UNIQUE,
 amount BIGINT NOT NULL CHECK(amount>0), state VARCHAR(20) NOT NULL CHECK(state IN ('PREPARED','PENDING','DONE')),
 FOREIGN KEY(order_id) REFERENCES lab_orders(id)
);

CREATE TABLE IF NOT EXISTS lab_pg_refunds (
 order_id BIGINT PRIMARY KEY, state VARCHAR(20) NOT NULL CHECK(state IN ('PENDING','DONE')),
 reason VARCHAR(120) NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
 FOREIGN KEY(order_id) REFERENCES lab_pg_intents(order_id)
);
