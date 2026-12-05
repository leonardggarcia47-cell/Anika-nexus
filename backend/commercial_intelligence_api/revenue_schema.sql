-- ANIKA INC — Revenue Generation Engine v1.0 PostgreSQL DDL
-- First Commercial Business: ANIKA AI BUSINESS AUTOMATION
-- Strict BIGINT integer-cent accounting; TEST_MODE default isolated from LIVE_VERIFIED cash.

CREATE TABLE IF NOT EXISTS rev_products (
    product_id        TEXT PRIMARY KEY,
    sku               TEXT NOT NULL UNIQUE,
    business_unit     TEXT NOT NULL DEFAULT 'ANIKA AI BUSINESS AUTOMATION',
    name              TEXT NOT NULL,
    tier_label        TEXT NOT NULL,
    vertical_focus    TEXT NOT NULL,
    billing_interval  TEXT NOT NULL CHECK (billing_interval IN ('ONE_TIME', 'MONTHLY', 'ANNUAL')),
    price_cents       BIGINT NOT NULL CHECK (price_cents > 0),
    setup_fee_cents   BIGINT NOT NULL DEFAULT 0 CHECK (setup_fee_cents >= 0),
    summary           TEXT NOT NULL,
    deliverables_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    is_active         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS rev_customers (
    customer_id       TEXT PRIMARY KEY,
    business_name     TEXT NOT NULL,
    contact_name      TEXT NOT NULL,
    email             TEXT NOT NULL UNIQUE,
    phone             TEXT NOT NULL DEFAULT '',
    vertical          TEXT NOT NULL,
    city_state        TEXT NOT NULL DEFAULT 'WA',
    status            TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'PAUSED', 'CHURNED')),
    notes             TEXT NOT NULL DEFAULT '',
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS rev_leads (
    lead_id               TEXT PRIMARY KEY,
    business_name         TEXT NOT NULL,
    contact_name          TEXT NOT NULL,
    email                 TEXT NOT NULL DEFAULT '',
    phone                 TEXT NOT NULL DEFAULT '',
    vertical              TEXT NOT NULL,
    source_channel        TEXT NOT NULL DEFAULT 'WEBSITE',
    interested_sku        TEXT NOT NULL DEFAULT '',
    estimated_value_cents BIGINT NOT NULL DEFAULT 0 CHECK (estimated_value_cents >= 0),
    stage                 TEXT NOT NULL DEFAULT 'NEW' CHECK (stage IN ('NEW','CONTACTED','QUALIFIED','PROPOSAL_SENT','BOOKED','CONVERTED','LOST')),
    last_ai_response      TEXT NOT NULL DEFAULT '',
    follow_up_count       INT NOT NULL DEFAULT 0,
    converted_customer_id TEXT REFERENCES rev_customers(customer_id),
    notes                 TEXT NOT NULL DEFAULT '',
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS rev_appointments (
    appointment_id      TEXT PRIMARY KEY,
    lead_or_customer_id TEXT NOT NULL,
    business_name       TEXT NOT NULL,
    contact_name        TEXT NOT NULL,
    topic               TEXT NOT NULL,
    scheduled_label     TEXT NOT NULL,
    scheduled_at        TIMESTAMPTZ NOT NULL,
    status              TEXT NOT NULL DEFAULT 'SCHEDULED' CHECK (status IN ('SCHEDULED','CONFIRMED','COMPLETED','CANCELLED')),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS rev_orders (
    order_id           TEXT PRIMARY KEY,
    idempotency_key    TEXT NOT NULL UNIQUE,
    invoice_number     TEXT NOT NULL UNIQUE,
    customer_id        TEXT NOT NULL REFERENCES rev_customers(customer_id),
    product_id         TEXT NOT NULL REFERENCES rev_products(product_id),
    quantity           INT NOT NULL DEFAULT 1 CHECK (quantity > 0),
    subtotal_cents     BIGINT NOT NULL CHECK (subtotal_cents >= 0),
    setup_fee_cents    BIGINT NOT NULL DEFAULT 0 CHECK (setup_fee_cents >= 0),
    total_cents        BIGINT NOT NULL CHECK (total_cents > 0),
    currency           TEXT NOT NULL DEFAULT 'USD',
    payment_mode       TEXT NOT NULL DEFAULT 'TEST_MODE' CHECK (payment_mode IN ('TEST_MODE','LIVE_VERIFIED')),
    status             TEXT NOT NULL DEFAULT 'PENDING_PAYMENT' CHECK (status IN ('PENDING_PAYMENT','PAID','REFUNDED','CANCELLED')),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    paid_at            TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS rev_subscriptions (
    subscription_id    TEXT PRIMARY KEY,
    customer_id        TEXT NOT NULL REFERENCES rev_customers(customer_id),
    product_id         TEXT NOT NULL REFERENCES rev_products(product_id),
    billing_interval   TEXT NOT NULL CHECK (billing_interval IN ('MONTHLY','ANNUAL')),
    price_cents        BIGINT NOT NULL CHECK (price_cents > 0),
    payment_mode       TEXT NOT NULL DEFAULT 'TEST_MODE' CHECK (payment_mode IN ('TEST_MODE','LIVE_VERIFIED')),
    status             TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','PAUSED','PAST_DUE','CANCELLED')),
    external_sub_ref   TEXT NOT NULL DEFAULT '',
    next_billing_at    TIMESTAMPTZ NOT NULL,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS rev_payments (
    payment_id           TEXT PRIMARY KEY,
    receipt_number       TEXT NOT NULL UNIQUE,
    order_id             TEXT NOT NULL REFERENCES rev_orders(order_id),
    customer_id          TEXT NOT NULL REFERENCES rev_customers(customer_id),
    provider_type        TEXT NOT NULL,
    provider_tx_ref      TEXT NOT NULL,
    webhook_event_id     TEXT NOT NULL UNIQUE,
    payment_mode         TEXT NOT NULL CHECK (payment_mode IN ('TEST_MODE','LIVE_VERIFIED')),
    gross_amount_cents   BIGINT NOT NULL CHECK (gross_amount_cents > 0),
    processing_fee_cents BIGINT NOT NULL CHECK (processing_fee_cents >= 0),
    net_amount_cents     BIGINT NOT NULL CHECK (net_amount_cents >= 0),
    currency             TEXT NOT NULL DEFAULT 'USD',
    status               TEXT NOT NULL CHECK (status IN ('CAPTURED_TEST','CAPTURED_LIVE','PARTIALLY_REFUNDED','REFUNDED','FAILED')),
    posted_to_vault      BOOLEAN NOT NULL DEFAULT FALSE,
    approver_name        TEXT NOT NULL DEFAULT '',
    receipt_digest_sha256 CHAR(64) NOT NULL,
    captured_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_test_never_posts_live_vault CHECK (payment_mode = 'LIVE_VERIFIED' OR posted_to_vault = FALSE)
);

CREATE TABLE IF NOT EXISTS rev_refunds (
    refund_id          TEXT PRIMARY KEY,
    payment_id         TEXT NOT NULL REFERENCES rev_payments(payment_id),
    order_id           TEXT NOT NULL REFERENCES rev_orders(order_id),
    amount_cents       BIGINT NOT NULL CHECK (amount_cents > 0),
    payment_mode       TEXT NOT NULL CHECK (payment_mode IN ('TEST_MODE','LIVE_VERIFIED')),
    reason             TEXT NOT NULL,
    status             TEXT NOT NULL DEFAULT 'PENDING_APPROVAL' CHECK (status IN ('PENDING_APPROVAL','EXECUTED','REJECTED')),
    approver_name      TEXT,
    approval_rationale TEXT,
    audit_digest       CHAR(64) NOT NULL,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    decided_at         TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS rev_support_tickets (
    ticket_id       TEXT PRIMARY KEY,
    customer_id     TEXT NOT NULL REFERENCES rev_customers(customer_id),
    subject         TEXT NOT NULL,
    description     TEXT NOT NULL,
    priority        TEXT NOT NULL DEFAULT 'NORMAL',
    status          TEXT NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','IN_PROGRESS','RESOLVED')),
    resolution_note TEXT NOT NULL DEFAULT '',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS rev_webhook_events (
    event_id           TEXT PRIMARY KEY,
    provider           TEXT NOT NULL,
    event_type         TEXT NOT NULL,
    signature_verified BOOLEAN NOT NULL,
    payload_sha256     CHAR(64) NOT NULL,
    processing_result  TEXT NOT NULL,
    received_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
