-- ====================================================================
-- Enterprise Enhancements Schema Migration (V3)
-- Non-destructive additive migration preserving all existing tenant data
-- ====================================================================

-- 1. USERS: Add default role & token_version for session/role invalidation
ALTER TABLE users ADD COLUMN IF NOT EXISTS role VARCHAR(30) NOT NULL DEFAULT 'EMPLOYEE';
ALTER TABLE users ADD COLUMN IF NOT EXISTS token_version INT NOT NULL DEFAULT 1;

-- Backfill user.role from existing primary company_memberships safely
UPDATE users u
SET role = COALESCE(
    (SELECT cm.role FROM company_memberships cm WHERE cm.user_id = u.id ORDER BY cm.created_at ASC LIMIT 1),
    'EMPLOYEE'
)
WHERE u.role = 'EMPLOYEE'
  AND EXISTS (SELECT 1 FROM company_memberships cm WHERE cm.user_id = u.id);

-- 2. PRODUCTS: Ensure tax_percent is non-null, default 0.00, bounded 0-100
UPDATE products SET tax_percent = 0.00 WHERE tax_percent IS NULL;
ALTER TABLE products ALTER COLUMN tax_percent SET DEFAULT 0.00;
ALTER TABLE products ALTER COLUMN tax_percent SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'products'::regclass AND conname = 'chk_products_tax_percent_range'
    ) THEN
        ALTER TABLE products ADD CONSTRAINT chk_products_tax_percent_range CHECK (tax_percent >= 0 AND tax_percent <= 100);
    END IF;
END $$;

-- 3. PURCHASE ORDERS & ITEMS: Approval metadata, dates, terms, tax breakdown
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS order_date TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS payment_terms VARCHAR(100);
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS subtotal NUMERIC(12,2) NOT NULL DEFAULT 0.00;
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS tax_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00;
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS additional_charges NUMERIC(12,2) NOT NULL DEFAULT 0.00;
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS submitted_by UUID REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS approved_by UUID REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS rejected_by UUID REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS rejected_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS rejection_reason TEXT;

-- Backfill subtotal on existing purchase_orders
UPDATE purchase_orders SET subtotal = total_amount WHERE subtotal = 0.00 AND total_amount > 0;
UPDATE purchase_orders SET order_date = created_at WHERE order_date IS NULL;

-- Update purchase_orders status constraint to include REJECTED
DO $$
DECLARE
    constraint_name TEXT;
BEGIN
    SELECT conname INTO constraint_name
    FROM pg_constraint
    WHERE conrelid = 'purchase_orders'::regclass
      AND contype = 'c'
      AND pg_get_constraintdef(oid) LIKE '%status%';

    IF constraint_name IS NOT NULL THEN
        EXECUTE format('ALTER TABLE purchase_orders DROP CONSTRAINT %I', constraint_name);
    END IF;
END $$;

ALTER TABLE purchase_orders
    ADD CONSTRAINT chk_purchase_orders_status
    CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'REJECTED', 'PARTIALLY_RECEIVED', 'RECEIVED', 'CANCELLED'));

ALTER TABLE purchase_order_items ADD COLUMN IF NOT EXISTS tax_percent NUMERIC(5,2) NOT NULL DEFAULT 0.00;
ALTER TABLE purchase_order_items ADD COLUMN IF NOT EXISTS tax_amount NUMERIC(12,2) NOT NULL DEFAULT 0.00;
ALTER TABLE purchase_order_items ADD COLUMN IF NOT EXISTS subtotal NUMERIC(12,2) NOT NULL DEFAULT 0.00;

UPDATE purchase_order_items SET subtotal = total_cost WHERE subtotal = 0.00 AND total_cost > 0;

-- 4. PURCHASE ORDER RECEIPTS (Atomic receiving audit records)
CREATE TABLE IF NOT EXISTS purchase_order_receipts (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    purchase_order_id UUID NOT NULL REFERENCES purchase_orders(id) ON DELETE CASCADE,
    warehouse_id UUID NOT NULL REFERENCES warehouses(id) ON DELETE RESTRICT,
    received_by UUID REFERENCES users(id) ON DELETE SET NULL,
    total_units_received INT NOT NULL,
    notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_po_receipts_company_po ON purchase_order_receipts(company_id, purchase_order_id);

-- 5. ORDERS: Payment tracking fields
ALTER TABLE orders ADD COLUMN IF NOT EXISTS amount_paid NUMERIC(12,2) NOT NULL DEFAULT 0.00;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS last_payment_at TIMESTAMP WITH TIME ZONE;

UPDATE orders
SET amount_paid = total_amount,
    last_payment_at = COALESCE(updated_at, created_at)
WHERE payment_status = 'PAID' AND amount_paid = 0.00 AND total_amount > 0;

-- 6. RAZORPAY PAYMENT LINKS
CREATE TABLE IF NOT EXISTS razorpay_payment_links (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    razorpay_link_id VARCHAR(100) UNIQUE NOT NULL,
    short_url TEXT NOT NULL,
    amount NUMERIC(12,2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    status VARCHAR(30) NOT NULL DEFAULT 'CREATED',
    customer_name VARCHAR(150),
    customer_email VARCHAR(150),
    customer_phone VARCHAR(50),
    expires_at TIMESTAMP WITH TIME ZONE,
    created_by UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rzp_links_company_order ON razorpay_payment_links(company_id, order_id);
CREATE INDEX IF NOT EXISTS idx_rzp_links_status ON razorpay_payment_links(status);

-- 7. PAYMENT TRANSACTIONS
CREATE TABLE IF NOT EXISTS payment_transactions (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    payment_link_id UUID REFERENCES razorpay_payment_links(id) ON DELETE SET NULL,
    razorpay_payment_id VARCHAR(100) UNIQUE,
    razorpay_order_id VARCHAR(100),
    provider VARCHAR(30) NOT NULL DEFAULT 'RAZORPAY',
    method VARCHAR(50),
    amount NUMERIC(12,2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    status VARCHAR(30) NOT NULL,
    notes TEXT,
    recorded_by UUID REFERENCES users(id) ON DELETE SET NULL,
    paid_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_payment_tx_company_order ON payment_transactions(company_id, order_id);

-- 8. PAYMENT WEBHOOK EVENTS (Idempotent event log)
CREATE TABLE IF NOT EXISTS payment_webhook_events (
    id UUID PRIMARY KEY,
    event_id VARCHAR(150) UNIQUE NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    razorpay_link_id VARCHAR(100),
    razorpay_payment_id VARCHAR(100),
    payload TEXT NOT NULL,
    signature VARCHAR(255),
    processed BOOLEAN NOT NULL DEFAULT FALSE,
    processing_status VARCHAR(30) NOT NULL DEFAULT 'RECEIVED',
    error_message TEXT,
    received_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_webhook_events_link_id ON payment_webhook_events(razorpay_link_id);

-- 9. EMAIL DELIVERY LOGS
CREATE TABLE IF NOT EXISTS email_delivery_logs (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    order_id UUID REFERENCES orders(id) ON DELETE SET NULL,
    recipient_email VARCHAR(150) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    email_type VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL,
    error_details TEXT,
    sent_by UUID REFERENCES users(id) ON DELETE SET NULL,
    attempted_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_email_logs_company_order ON email_delivery_logs(company_id, order_id);

-- 10. ROLE ASSIGNMENT HISTORY
CREATE TABLE IF NOT EXISTS role_assignment_history (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    target_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    changed_by_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    previous_role VARCHAR(30),
    new_role VARCHAR(30) NOT NULL,
    reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_role_history_company_user ON role_assignment_history(company_id, target_user_id);

-- 11. NOTIFICATIONS: Allow payment notification types
DO $$
DECLARE
    constraint_name TEXT;
BEGIN
    SELECT conname INTO constraint_name
    FROM pg_constraint
    WHERE conrelid = 'notifications'::regclass
      AND contype = 'c'
      AND pg_get_constraintdef(oid) LIKE '%type%';

    IF constraint_name IS NOT NULL THEN
        EXECUTE format('ALTER TABLE notifications DROP CONSTRAINT %I', constraint_name);
    END IF;
END $$;

ALTER TABLE notifications
    ADD CONSTRAINT chk_notifications_type
    CHECK (type IN ('LOW_STOCK', 'ORDER_CREATED', 'ORDER_STATUS', 'PURCHASE_ORDER', 'PAYMENT_LINK', 'PAYMENT_RECEIVED', 'SYSTEM'));
