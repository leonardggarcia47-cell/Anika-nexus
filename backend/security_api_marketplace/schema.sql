-- ANIKA Nexus Security API Marketplace — SQLite Schema
-- Strict tenant isolation via tenant_id foreign keys and indexed lookups.
-- API keys are NEVER stored in plaintext (only prefix + random salt + scrypt digest).

PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;

CREATE TABLE IF NOT EXISTS tenants (
    tenant_id TEXT PRIMARY KEY,
    organization_name TEXT NOT NULL,
    contact_email TEXT NOT NULL,
    plan_tier TEXT NOT NULL CHECK (plan_tier IN ('starter', 'growth', 'enterprise')),
    rate_limit_per_minute INTEGER NOT NULL CHECK (rate_limit_per_minute BETWEEN 1 AND 10000),
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS api_keys (
    key_id TEXT PRIMARY KEY,
    tenant_id TEXT NOT NULL REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    key_label TEXT NOT NULL,
    key_prefix TEXT NOT NULL,
    salt_hex TEXT NOT NULL,
    scrypt_hash_hex TEXT NOT NULL,
    scopes TEXT NOT NULL DEFAULT 'assessments:write,assessments:read,monitors:write,monitors:read,usage:read,billing:read',
    revoked INTEGER NOT NULL DEFAULT 0 CHECK (revoked IN (0, 1)),
    created_at TEXT NOT NULL,
    revoked_at TEXT
);

CREATE INDEX IF NOT EXISTS idx_api_keys_prefix ON api_keys(key_prefix, revoked);
CREATE INDEX IF NOT EXISTS idx_api_keys_tenant ON api_keys(tenant_id);

CREATE TABLE IF NOT EXISTS assessment_jobs (
    job_id TEXT PRIMARY KEY,
    tenant_id TEXT NOT NULL REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    assessment_type TEXT NOT NULL CHECK (
        assessment_type IN ('smart_contract', 'nft_contract', 'dependencies', 'api_security')
    ),
    target_name TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('completed', 'failed')),
    critical_count INTEGER NOT NULL DEFAULT 0,
    high_count INTEGER NOT NULL DEFAULT 0,
    medium_count INTEGER NOT NULL DEFAULT 0,
    findings_json TEXT NOT NULL,
    summary TEXT NOT NULL,
    source_sha256 TEXT NOT NULL,
    unit_cost_cents INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_assessment_jobs_tenant_created
    ON assessment_jobs(tenant_id, created_at DESC);

CREATE TABLE IF NOT EXISTS monitored_targets (
    monitor_id TEXT PRIMARY KEY,
    tenant_id TEXT NOT NULL REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    target_type TEXT NOT NULL CHECK (
        target_type IN ('base_contract', 'nft_collection', 'https_api', 'dependency_manifest')
    ),
    target_name TEXT NOT NULL,
    identifier TEXT NOT NULL,
    interval_minutes INTEGER NOT NULL CHECK (interval_minutes BETWEEN 5 AND 10080),
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
    created_at TEXT NOT NULL,
    last_checked_at TEXT
);

CREATE INDEX IF NOT EXISTS idx_monitored_targets_tenant
    ON monitored_targets(tenant_id, active);

CREATE TABLE IF NOT EXISTS usage_events (
    event_id TEXT PRIMARY KEY,
    tenant_id TEXT NOT NULL REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    key_id TEXT NOT NULL REFERENCES api_keys(key_id),
    endpoint TEXT NOT NULL,
    http_status INTEGER NOT NULL,
    unit_cost_cents INTEGER NOT NULL DEFAULT 0,
    period_ym TEXT NOT NULL,
    created_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_usage_events_tenant_period
    ON usage_events(tenant_id, period_ym);

CREATE TABLE IF NOT EXISTS billing_invoices (
    invoice_id TEXT PRIMARY KEY,
    tenant_id TEXT NOT NULL REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    period_ym TEXT NOT NULL,
    request_count INTEGER NOT NULL DEFAULT 0,
    total_cents INTEGER NOT NULL DEFAULT 0,
    currency TEXT NOT NULL DEFAULT 'USD',
    status TEXT NOT NULL DEFAULT 'UNPAID_STATEMENT' CHECK (
        status IN ('UNPAID_STATEMENT', 'VOID')
    ),
    payment_note TEXT NOT NULL DEFAULT 'Statement only — external payment gateway not integrated.',
    updated_at TEXT NOT NULL,
    UNIQUE(tenant_id, period_ym)
);
