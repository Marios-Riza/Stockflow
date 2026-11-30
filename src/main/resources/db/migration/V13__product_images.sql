ALTER TABLE products ADD COLUMN has_image BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE product_images (
    product_id BIGINT PRIMARY KEY REFERENCES products(id) ON DELETE CASCADE,
    content_type VARCHAR(30) NOT NULL CHECK (content_type IN ('image/jpeg', 'image/png')),
    image_data BYTEA NOT NULL CHECK (octet_length(image_data) BETWEEN 1 AND 5242880)
);
