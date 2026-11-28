ALTER TABLE products ADD COLUMN sku VARCHAR(50);

UPDATE products SET sku = 'PRD-' || id::text;

ALTER TABLE products
    ALTER COLUMN sku SET NOT NULL,
    ADD CONSTRAINT uk_products_sku UNIQUE (sku),
    ADD CONSTRAINT ck_products_sku_format CHECK (sku ~ '^[A-Z0-9][A-Z0-9_-]{0,49}$');
