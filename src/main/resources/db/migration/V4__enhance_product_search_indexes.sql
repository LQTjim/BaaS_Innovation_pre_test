CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_products_active_name_trgm
ON products USING GIN (LOWER(name) gin_trgm_ops)
WHERE deleted = FALSE;

CREATE INDEX idx_products_active_created_id
ON products (created_at DESC, id DESC)
WHERE deleted = FALSE;

CREATE INDEX idx_products_active_price_id
ON products (price ASC, id ASC)
WHERE deleted = FALSE;
