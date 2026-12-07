-- ANIKA Nexus AI Application Toolkit & Universal Build Coordinator (v3.0.0)
-- SQLite schema with strict tenant isolation and salted scrypt API keys.

PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;

CREATE TABLE IF NOT EXISTS tenants (
    tenant_id TEXT PRIMARY KEY,
    organization_name TEXT NOT NULL,
    plan_tier TEXT NOT NULL CHECK (plan_tier IN ('internal', 'builder', 'enterprise')),
    rate_limit_per_minute INTEGER NOT NULL CHECK (rate_limit_per_minute BETWEEN 1 AND 10000),
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS api_keys (
    key_id TEXT PRIMARY KEY,
    tenant_id TEXT NOT NULL REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    builder_identity TEXT NOT NULL CHECK (
        builder_identity IN ('GEMINI_AI_STUDIO', 'META_MUSE', 'FOUNDER_HUMAN', 'SERVICE_CLIENT')
    ),
    role TEXT NOT NULL CHECK (role IN ('PUBLIC', 'BUILDER', 'FOUNDER_ADMIN')),
    key_prefix TEXT NOT NULL,
    salt_hex TEXT NOT NULL,
    scrypt_hash_hex TEXT NOT NULL,
    revoked INTEGER NOT NULL DEFAULT 0 CHECK (revoked IN (0, 1)),
    created_at TEXT NOT NULL,
    revoked_at TEXT
);

CREATE INDEX IF NOT EXISTS idx_tk_keys_prefix ON api_keys(key_prefix, revoked);

CREATE TABLE IF NOT EXISTS tool_execution_logs (
    log_id TEXT PRIMARY KEY,
    tenant_id TEXT NOT NULL REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    tool_name TEXT NOT NULL,
    caller_builder TEXT NOT NULL,
    caller_role TEXT NOT NULL,
    args_json TEXT NOT NULL,
    status TEXT NOT NULL CHECK (
        status IN ('EXECUTED', 'DENIED_PERMISSION', 'PENDING_FOUNDER_APPROVAL', 'APPROVED_EXECUTED', 'REJECTED', 'FAILED')
    ),
    result_json TEXT NOT NULL,
    approved_by TEXT,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_tk_tool_logs_tenant ON tool_execution_logs(tenant_id, created_at DESC);

CREATE TABLE IF NOT EXISTS rag_documents (
    doc_id TEXT PRIMARY KEY,
    tenant_id TEXT NOT NULL REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    source_uri TEXT NOT NULL,
    access_scope TEXT NOT NULL CHECK (access_scope IN ('PUBLIC', 'BUILDER', 'FOUNDER_ONLY')),
    tags_json TEXT NOT NULL,
    content_sha256 TEXT NOT NULL,
    chunk_count INTEGER NOT NULL DEFAULT 0,
    created_by TEXT NOT NULL,
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS rag_chunks (
    chunk_id TEXT PRIMARY KEY,
    doc_id TEXT NOT NULL REFERENCES rag_documents(doc_id) ON DELETE CASCADE,
    tenant_id TEXT NOT NULL REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    chunk_index INTEGER NOT NULL,
    chunk_text TEXT NOT NULL,
    term_freq_json TEXT NOT NULL,
    token_count INTEGER NOT NULL,
    access_scope TEXT NOT NULL CHECK (access_scope IN ('PUBLIC', 'BUILDER', 'FOUNDER_ONLY'))
);

CREATE INDEX IF NOT EXISTS idx_tk_rag_chunks_tenant_scope ON rag_chunks(tenant_id, access_scope);

CREATE TABLE IF NOT EXISTS coordinator_tasks (
    task_id TEXT PRIMARY KEY,
    tenant_id TEXT NOT NULL REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    module_name TEXT NOT NULL,
    assigned_builder TEXT NOT NULL CHECK (
        assigned_builder IN ('GEMINI_AI_STUDIO', 'META_MUSE', 'FOUNDER_HUMAN')
    ),
    version_tag TEXT NOT NULL,
    status TEXT NOT NULL CHECK (
        status IN ('SPEC_DRAFT', 'IN_PROGRESS', 'IN_REVIEW', 'VERIFIED', 'BLOCKED_CONFLICT', 'DEPLOYED')
    ),
    touched_files_json TEXT NOT NULL,
    spec_summary TEXT NOT NULL,
    contract_version TEXT NOT NULL DEFAULT '3.0.0',
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_tk_tasks_tenant ON coordinator_tasks(tenant_id, status);

CREATE TABLE IF NOT EXISTS build_history (
    entry_id TEXT PRIMARY KEY,
    tenant_id TEXT NOT NULL REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    task_id TEXT REFERENCES coordinator_tasks(task_id) ON DELETE SET NULL,
    builder TEXT NOT NULL,
    version_tag TEXT NOT NULL,
    change_summary TEXT NOT NULL,
    content_sha256 TEXT NOT NULL,
    created_at TEXT NOT NULL
);
