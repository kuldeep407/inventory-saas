-- ====================================================================
-- V7: Add available_stock column to products & backfill from inventories
-- Non-destructive migration preserving all existing product & stock data
-- ====================================================================

ALTER TABLE products ADD COLUMN IF NOT EXISTS available_stock INT NOT NULL DEFAULT 0;

UPDATE products p
SET available_stock = COALESCE(
    (SELECT SUM(GREATEST(0, i.quantity - i.reserved_quantity))
     FROM inventories i
     WHERE i.product_id = p.id),
    0
);
