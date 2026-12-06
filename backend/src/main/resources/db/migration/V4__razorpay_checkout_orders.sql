-- ====================================================================
-- Razorpay Checkout Orders Migration (V4)
-- Switches from Webhook-based confirmation to Checkout + Signature Verification
-- ====================================================================

CREATE TABLE IF NOT EXISTS razorpay_checkout_orders (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    razorpay_order_id VARCHAR(100) UNIQUE NOT NULL,
    receipt VARCHAR(100) NOT NULL,
    amount NUMERIC(12,2) NOT NULL,
    amount_subunits BIGINT NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    status VARCHAR(30) NOT NULL DEFAULT 'CREATED',
    created_by UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rzp_checkout_company_order ON razorpay_checkout_orders(company_id, order_id);
CREATE INDEX IF NOT EXISTS idx_rzp_checkout_status ON razorpay_checkout_orders(status);

DROP TABLE IF EXISTS payment_webhook_events;
