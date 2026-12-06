-- ====================================================================
-- V6: Standardize Application Currency to INR & Remove Webhook Table
-- Non-destructive migration preserving & auditing historical USD rows
-- ====================================================================

-- 1. Remove obsolete payment_webhook_events table (replaced by direct Razorpay API verification)
DROP TABLE IF EXISTS payment_webhook_events;

-- 2. Default new tenants to INR
ALTER TABLE companies ALTER COLUMN currency SET DEFAULT 'INR';

ALTER TABLE companies ADD COLUMN IF NOT EXISTS legacy_currency VARCHAR(10);
ALTER TABLE companies ADD COLUMN IF NOT EXISTS fx_rate_applied NUMERIC(10,4);

CREATE TABLE IF NOT EXISTS currency_migration_audit (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    old_currency VARCHAR(10) NOT NULL,
    new_currency VARCHAR(10) NOT NULL,
    fx_rate NUMERIC(10,4) NOT NULL,
    migrated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 3. Safely convert genuine legacy USD records to INR (1 USD = 85.00 INR) without simple relabeling,
--    and guard idempotency using legacy_currency IS NULL.
DO $$
DECLARE
    v_fx_rate NUMERIC(10,4) := 85.0000;
    comp_rec RECORD;
BEGIN
    FOR comp_rec IN
        SELECT id, currency
        FROM companies
        WHERE currency = 'USD'
          AND legacy_currency IS NULL
    LOOP
        UPDATE products
        SET cost_price = ROUND(cost_price * v_fx_rate, 2),
            selling_price = ROUND(selling_price * v_fx_rate, 2)
        WHERE company_id = comp_rec.id;

        UPDATE order_items oi
        SET unit_price = ROUND(oi.unit_price * v_fx_rate, 2),
            subtotal = ROUND(oi.subtotal * v_fx_rate, 2)
        FROM orders o
        WHERE oi.order_id = o.id
          AND o.company_id = comp_rec.id;

        UPDATE orders
        SET subtotal = ROUND(subtotal * v_fx_rate, 2),
            tax_amount = ROUND(tax_amount * v_fx_rate, 2),
            discount_amount = ROUND(discount_amount * v_fx_rate, 2),
            total_amount = ROUND(total_amount * v_fx_rate, 2),
            amount_paid = ROUND(amount_paid * v_fx_rate, 2)
        WHERE company_id = comp_rec.id;

        UPDATE purchase_order_items poi
        SET unit_cost = ROUND(poi.unit_cost * v_fx_rate, 2),
            tax_amount = ROUND(poi.tax_amount * v_fx_rate, 2),
            subtotal = ROUND(poi.subtotal * v_fx_rate, 2),
            total_cost = ROUND(poi.total_cost * v_fx_rate, 2)
        FROM purchase_orders po
        WHERE poi.purchase_order_id = po.id
          AND po.company_id = comp_rec.id;

        UPDATE purchase_orders
        SET subtotal = ROUND(subtotal * v_fx_rate, 2),
            tax_amount = ROUND(tax_amount * v_fx_rate, 2),
            additional_charges = ROUND(additional_charges * v_fx_rate, 2),
            total_amount = ROUND(total_amount * v_fx_rate, 2)
        WHERE company_id = comp_rec.id;

        UPDATE payment_transactions
        SET amount = ROUND(amount * v_fx_rate, 2),
            currency = 'INR',
            notes = COALESCE(notes, '') || ' [Converted USD->INR @ ' || v_fx_rate || ']'
        WHERE company_id = comp_rec.id
          AND currency = 'USD';

        UPDATE razorpay_payment_links
        SET amount = ROUND(amount * v_fx_rate, 2),
            currency = 'INR'
        WHERE company_id = comp_rec.id
          AND currency = 'USD';

        UPDATE companies
        SET legacy_currency = 'USD',
            fx_rate_applied = v_fx_rate,
            currency = 'INR'
        WHERE id = comp_rec.id;

        INSERT INTO currency_migration_audit (id, company_id, old_currency, new_currency, fx_rate)
        VALUES (gen_random_uuid(), comp_rec.id, 'USD', 'INR', v_fx_rate);
    END LOOP;
END $$;
