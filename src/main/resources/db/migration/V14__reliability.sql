ALTER TABLE products ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE sales_orders ADD COLUMN request_actor_id BIGINT REFERENCES user_accounts(id);
ALTER TABLE sales_orders ADD COLUMN request_key VARCHAR(36);
ALTER TABLE sales_orders ADD CONSTRAINT ck_sales_request_pair CHECK ((request_actor_id IS NULL) = (request_key IS NULL));
CREATE UNIQUE INDEX uk_sales_request ON sales_orders(customer_id, request_actor_id, request_key) WHERE request_key IS NOT NULL;
