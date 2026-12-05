-- ANIKA INC — META MUSE SUPER BUILD
-- Reference PostgreSQL Schema (Section 13: all 26 shared database entities)
-- Status: IMPLEMENTED (reference DDL — deploy separately to Cloud SQL / PostgreSQL)
-- Monetary columns use BIGINT integer cents to prevent floating-point drift.

CREATE TABLE IF NOT EXISTS legal_sources (
    source_id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    jurisdiction TEXT NOT NULL,
    source_type TEXT NOT NULL,
    base_url TEXT NOT NULL,
    api_supported BOOLEAN NOT NULL DEFAULT FALSE,
    reliability_note TEXT NOT NULL,
    version_tag TEXT NOT NULL DEFAULT 'v1.0',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS legal_articles (
    article_code TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    wa_rcw_chapter TEXT NOT NULL,
    official_status TEXT NOT NULL,
    effective_date_note TEXT NOT NULL,
    scope_summary TEXT NOT NULL,
    official_comment_highlights TEXT NOT NULL,
    wa_specific_differences TEXT NOT NULL,
    official_source_url TEXT NOT NULL,
    wa_source_url TEXT NOT NULL,
    version_number INTEGER NOT NULL DEFAULT 1,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS legal_jurisdictions (
    state_code CHAR(2) PRIMARY KEY,
    state_name TEXT NOT NULL,
    statutory_codification TEXT NOT NULL,
    ucc1_filing_office TEXT NOT NULL,
    article6_status TEXT NOT NULL,
    article12_status TEXT NOT NULL,
    article12_effective_date TEXT NOT NULL,
    ueta_adopted BOOLEAN NOT NULL DEFAULT TRUE,
    key_variations TEXT NOT NULL,
    primary_legislature_url TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS legal_cases (
    case_id TEXT PRIMARY KEY,
    source_name TEXT NOT NULL,
    title TEXT NOT NULL,
    citation TEXT NOT NULL,
    jurisdiction TEXT NOT NULL,
    date_published TEXT NOT NULL,
    excerpt TEXT NOT NULL,
    canonical_url TEXT NOT NULL UNIQUE,
    authority_tier TEXT NOT NULL CHECK (authority_tier IN ('VERIFIED_LEGAL_AUTHORITY','AI_INTERPRETATION','UNVERIFIED_INFORMATION','REQUIRES_ATTORNEY_REVIEW')),
    treatment_status TEXT NOT NULL DEFAULT 'UNVERIFIED_SUBSEQUENT_HISTORY',
    attorney_review_note TEXT NOT NULL DEFAULT '',
    saved_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS legal_citations (
    id BIGSERIAL PRIMARY KEY,
    citation_text TEXT NOT NULL,
    source_url TEXT NOT NULL,
    authority_tier TEXT NOT NULL,
    is_https BOOLEAN NOT NULL,
    is_authoritative_host BOOLEAN NOT NULL,
    linked_case_or_article_id TEXT NOT NULL DEFAULT '',
    verification_note TEXT NOT NULL,
    verified_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS knowledge_documents (
    doc_id TEXT PRIMARY KEY,
    subject TEXT NOT NULL,
    jurisdiction TEXT NOT NULL,
    title TEXT NOT NULL,
    content_summary TEXT NOT NULL,
    source_url TEXT NOT NULL DEFAULT '',
    s3_object_key TEXT,
    authority_tier TEXT NOT NULL,
    sha256_hash CHAR(64) NOT NULL,
    version_number INTEGER NOT NULL DEFAULT 1,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS learning_modules (
    module_id TEXT PRIMARY KEY,
    subject TEXT NOT NULL,
    title TEXT NOT NULL,
    jurisdiction TEXT NOT NULL,
    case_study_summary TEXT NOT NULL,
    practical_exercise TEXT NOT NULL,
    source_citation TEXT NOT NULL,
    source_url TEXT NOT NULL,
    version_number INTEGER NOT NULL DEFAULT 1,
    best_score_percent INTEGER NOT NULL DEFAULT 0,
    attempts_count INTEGER NOT NULL DEFAULT 0,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    last_attempt_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS learning_assessments (
    id BIGSERIAL PRIMARY KEY,
    module_id TEXT NOT NULL REFERENCES learning_modules(module_id),
    score_percent INTEGER NOT NULL CHECK (score_percent BETWEEN 0 AND 100),
    correct_count INTEGER NOT NULL,
    total_count INTEGER NOT NULL,
    passed BOOLEAN NOT NULL,
    disclaimer_acknowledged BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS business_entities (
    entity_id TEXT PRIMARY KEY,
    legal_name TEXT NOT NULL,
    entity_type TEXT NOT NULL,
    jurisdiction_state CHAR(2) NOT NULL,
    registration_ref TEXT NOT NULL DEFAULT '',
    status TEXT NOT NULL DEFAULT 'ACTIVE',
    notes TEXT NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS business_metrics (
    id BIGSERIAL PRIMARY KEY,
    entity_id TEXT NOT NULL REFERENCES business_entities(entity_id),
    metric_category TEXT NOT NULL,
    metric_label TEXT NOT NULL,
    value_cents BIGINT NOT NULL,
    is_projected BOOLEAN NOT NULL DEFAULT FALSE,
    period_label TEXT NOT NULL,
    evidence_note TEXT NOT NULL DEFAULT '',
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS financial_instruments (
    instrument_id TEXT PRIMARY KEY,
    content_fingerprint CHAR(64) NOT NULL UNIQUE,
    market_division TEXT NOT NULL CHECK (market_division IN ('ANIKA_PROPRIETARY','THIRD_PARTY_EXTERNAL')),
    instrument_family TEXT NOT NULL,
    title TEXT NOT NULL,
    lifecycle_state TEXT NOT NULL,
    legal_classification TEXT NOT NULL,
    principal_cents BIGINT NOT NULL CHECK (principal_cents > 0),
    paid_principal_cents BIGINT NOT NULL DEFAULT 0 CHECK (paid_principal_cents >= 0),
    accrued_interest_cents BIGINT NOT NULL DEFAULT 0 CHECK (accrued_interest_cents >= 0),
    interest_rate_bps INTEGER NOT NULL DEFAULT 0 CHECK (interest_rate_bps BETWEEN 0 AND 50000),
    currency VARCHAR(12) NOT NULL DEFAULT 'USD',
    governing_jurisdiction CHAR(2) NOT NULL DEFAULT 'WA',
    underlying_transaction TEXT NOT NULL DEFAULT '',
    document_hash CHAR(64) NOT NULL,
    base_chain_id BIGINT NOT NULL DEFAULT 0,
    base_contract_address TEXT NOT NULL DEFAULT '',
    base_tx_hash TEXT NOT NULL DEFAULT '',
    issue_date TIMESTAMPTZ NOT NULL,
    maturity_date TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS instrument_parties (
    id BIGSERIAL PRIMARY KEY,
    instrument_id TEXT NOT NULL REFERENCES financial_instruments(instrument_id),
    party_role TEXT NOT NULL CHECK (party_role IN ('ISSUER','MAKER','PAYEE','DRAWEE','HOLDER','ENDORSER','GUARANTOR','ASSIGNEE')),
    legal_name TEXT NOT NULL,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS instrument_payments (
    id BIGSERIAL PRIMARY KEY,
    instrument_id TEXT NOT NULL REFERENCES financial_instruments(instrument_id),
    amount_cents BIGINT NOT NULL CHECK (amount_cents > 0),
    principal_applied_cents BIGINT NOT NULL DEFAULT 0,
    interest_applied_cents BIGINT NOT NULL DEFAULT 0,
    receipt_reference TEXT NOT NULL,
    credited_vault_type TEXT,
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS assets (
    asset_id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    category TEXT NOT NULL,
    owner_name TEXT NOT NULL,
    ownership_evidence_ref TEXT NOT NULL,
    estimated_valuation_cents BIGINT NOT NULL DEFAULT 0 CHECK (estimated_valuation_cents >= 0),
    sha256_digest CHAR(64) NOT NULL,
    base_anchor_tx_hash TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS collateral_assignments (
    assignment_id TEXT PRIMARY KEY,
    asset_ref_id TEXT NOT NULL,
    asset_description TEXT NOT NULL,
    owner_name TEXT NOT NULL,
    ownership_evidence_ref TEXT NOT NULL,
    secured_party_name TEXT NOT NULL,
    linked_instrument_id TEXT,
    encumbered_value_cents BIGINT NOT NULL CHECK (encumbered_value_cents > 0),
    priority_rank INTEGER NOT NULL DEFAULT 1,
    junior_lien_disclosed BOOLEAN NOT NULL DEFAULT FALSE,
    jurisdiction_state CHAR(2) NOT NULL DEFAULT 'WA',
    status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','RELEASED','SATISFIED')),
    audit_digest CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
-- Prevent duplicate senior undisclosed active pledge on the same asset
CREATE UNIQUE INDEX IF NOT EXISTS uq_active_senior_collateral
    ON collateral_assignments(asset_ref_id)
    WHERE status = 'ACTIVE' AND priority_rank = 1;

CREATE TABLE IF NOT EXISTS security_interests (
    interest_id TEXT PRIMARY KEY,
    assignment_id TEXT NOT NULL REFERENCES collateral_assignments(assignment_id),
    debtor_legal_name TEXT NOT NULL,
    secured_party_name TEXT NOT NULL,
    debtor_location_state CHAR(2) NOT NULL,
    collateral_description TEXT NOT NULL,
    debtor_authorization_ref TEXT NOT NULL,
    security_agreement_signed BOOLEAN NOT NULL DEFAULT FALSE,
    perfection_method TEXT NOT NULL,
    external_filing_number TEXT NOT NULL DEFAULT '',
    is_legally_perfected_external BOOLEAN NOT NULL DEFAULT FALSE,
    filed_at TIMESTAMPTZ,
    lapse_date TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS lien_records (
    lien_id TEXT PRIMARY KEY,
    asset_ref_id TEXT NOT NULL,
    jurisdiction_state CHAR(2) NOT NULL,
    search_office TEXT NOT NULL,
    filing_number TEXT NOT NULL DEFAULT '',
    claimant_name TEXT NOT NULL,
    claim_amount_cents BIGINT NOT NULL DEFAULT 0 CHECK (claim_amount_cents >= 0),
    priority_note TEXT NOT NULL DEFAULT '',
    status TEXT NOT NULL CHECK (status IN ('ACTIVE','TERMINATED','DISPUTED','CLEAR_SEARCH')),
    verified_by TEXT NOT NULL,
    searched_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS vault_accounts (
    vault_type TEXT PRIMARY KEY CHECK (vault_type IN ('INSTRUMENT_VAULT','COLLATERAL_VAULT','SETTLEMENT_VAULT','DIGITAL_ASSET_VAULT')),
    display_name TEXT NOT NULL,
    currency VARCHAR(12) NOT NULL DEFAULT 'USD',
    holds_liquid_funds BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS cash_balances (
    vault_type TEXT PRIMARY KEY REFERENCES vault_accounts(vault_type),
    available_cents BIGINT NOT NULL DEFAULT 0 CHECK (available_cents >= 0),
    pending_cents BIGINT NOT NULL DEFAULT 0 CHECK (pending_cents >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS restricted_balances (
    vault_type TEXT PRIMARY KEY REFERENCES vault_accounts(vault_type),
    restricted_cents BIGINT NOT NULL DEFAULT 0 CHECK (restricted_cents >= 0),
    locked_collateral_cents BIGINT NOT NULL DEFAULT 0 CHECK (locked_collateral_cents >= 0),
    hold_reason TEXT NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS vault_transactions (
    tx_id TEXT PRIMARY KEY,
    idempotency_key TEXT NOT NULL UNIQUE,
    vault_type TEXT NOT NULL REFERENCES vault_accounts(vault_type),
    posting_type TEXT NOT NULL,
    balance_bucket TEXT NOT NULL CHECK (balance_bucket IN ('AVAILABLE','PENDING','RESTRICTED','LOCKED_COLLATERAL')),
    delta_cents BIGINT NOT NULL,
    resulting_balance_cents BIGINT NOT NULL CHECK (resulting_balance_cents >= 0),
    receipt_reference TEXT NOT NULL DEFAULT '',
    memo TEXT NOT NULL,
    audit_digest CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS compliance_checks (
    check_id TEXT PRIMARY KEY,
    target_label TEXT NOT NULL,
    jurisdiction_state CHAR(2) NOT NULL,
    overall_decision TEXT NOT NULL CHECK (overall_decision IN ('APPROVED_FOR_REVIEW','ATTENTION_REQUIRED','BLOCKED')),
    pass_count INTEGER NOT NULL,
    warn_count INTEGER NOT NULL,
    block_count INTEGER NOT NULL,
    summary_detail TEXT NOT NULL,
    audit_digest CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS authorization_records (
    auth_id TEXT PRIMARY KEY,
    target_type TEXT NOT NULL,
    target_id TEXT NOT NULL,
    decision TEXT NOT NULL CHECK (decision IN ('APPROVED','REJECTED')),
    approver_name TEXT NOT NULL,
    rationale TEXT NOT NULL,
    audit_digest CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS audit_events (
    id BIGSERIAL PRIMARY KEY,
    entity_id TEXT NOT NULL,
    service_id TEXT NOT NULL,
    action TEXT NOT NULL,
    severity TEXT NOT NULL DEFAULT 'INFO',
    detail TEXT NOT NULL,
    previous_digest CHAR(64) NOT NULL,
    audit_digest CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS autonomous_tasks (
    task_id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    action_class TEXT NOT NULL,
    target_system TEXT NOT NULL,
    summary TEXT NOT NULL,
    requires_human_approval BOOLEAN NOT NULL DEFAULT TRUE,
    approval_status TEXT NOT NULL,
    execution_status TEXT NOT NULL,
    approver_name TEXT,
    approval_rationale TEXT,
    output_evidence TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS service_registry (
    service_id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    category TEXT NOT NULL,
    owner_module TEXT NOT NULL,
    route_or_url TEXT,
    status TEXT NOT NULL CHECK (status IN ('IMPLEMENTED','TESTED','PLANNED')),
    evidence_note TEXT NOT NULL,
    version TEXT NOT NULL DEFAULT '1.0.0',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
