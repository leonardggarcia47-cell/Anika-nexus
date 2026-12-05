# ANIKA INC — META MUSE SUPER BUILD ARCHITECTURE & DEPLOYMENT GUIDE

- **Android Package (`applicationId`)**: `com.aistudio.anikanexus.osckyd` (namespace `com.example`, **preserved unchanged**)
- **Version**: `2` (`2.0`)
- **Local Android Database**: Room **v9** via explicit non-destructive `MIGRATION_8_9` (all v1–v8 records preserved)
- **Canonical Service Registry**: **38** registered services inside `MetaMuseBackbone.kt`
- **Primary Route**: `super_build_hub` (`ROUTE_SUPER_BUILD`) linking smoothly to `financial_instruments`, `finance_department`, `registry`, `base_dev`, `app_builder_command`, and `meta_muse_v9`
- **Firebase Project**: `gen-lang-client-0554885419` · Firestore DB: `ai-studio-android-anikanex-1905fcab-16a1-4cb9-8175-662dabd4d3b6`
- **Primary Base Contract (Preserved)**: `AnikaConstants.GARCIA_CONTRACT_ADDRESS`

---

## 1. Separate Deployable Apps, Single Source of Contracts
Anika Nexus (Android) and Meta Muse (orchestration / web) stay independently deployable while sharing:
1. Canonical OpenAPI 3.1 contract: `backend/commercial_intelligence_api/openapi.yaml`
2. Canonical 26-table PostgreSQL DDL: `backend/commercial_intelligence_api/schema.sql`
3. Reference FastAPI service (fail-closed Firebase JWT auth): `backend/commercial_intelligence_api/server.py`
4. Shared TypeScript client SDK: `backend/commercial_intelligence_api/service_client.ts`
5. Runtime JSON contract export directly inside the app (`schemaVersion: "anika.metamuse.superbuild.v1"`).

---

## 2. Database Migration & Preservation
- Local Android SQLite chains `MIGRATION_5_6 -> MIGRATION_6_7 -> MIGRATION_7_8 -> MIGRATION_8_9` without destructive resets.
- `MIGRATION_8_9` adds 16 tables alongside the existing 24 tables (`financial_instruments`, `universal_vault_accounts`, `assets`, `finance_ledger_entries`, `muse_tasks`, `audit_logs`, etc.):
  `legal_sources`, `legal_articles`, `legal_jurisdictions`, `legal_cases`, `legal_citations`, `knowledge_documents`, `learning_modules`, `learning_assessments`, `business_entities`, `business_metrics`, `collateral_assignments`, `security_interests`, `lien_records`, `compliance_checks`, `authorization_records`, `autonomous_tasks`.

---

## 3. Core Integrity Invariants
1. **4-Tier Legal Authority Distinction**: Every legal output separates `VERIFIED_LEGAL_AUTHORITY`, `AI_INTERPRETATION`, `UNVERIFIED_INFORMATION`, and `REQUIRES_ATTORNEY_REVIEW`. Zero fabricated citations.
2. **Strict Cash vs. Valuation Separation**: Integer-cent (`Long`) math keeps actual cleared operating cash separate from restricted/pending holds, accounts receivable, estimated paper IP assets, instrument face values, pledged collateral, and projected revenue.
3. **UCC & Token Boundaries**: A UCC-1 filing does **not** create a bank balance or withdrawal right. An internal registry entry is **not** a legally perfected security interest. A blockchain token does **not** automatically become a negotiable instrument.
4. **Non-Licensing Education Boundary**: Completing Meta Muse's 12 learning tracks does **not** make it a licensed attorney, accountant, or financial institution.
5. **Autonomous Task Gate**: Research & monitoring tasks may run autonomously; binding agreements, legal filings, financial transactions, withdrawals, and external commitments are blocked until explicit human approval with rationale.

---

## 4. Honest Status Summary (`IMPLEMENTED` / `TESTED` / `PLANNED`)
| Phase | Area | Status | Notes |
|---|---|---|---|
| 1 | Shared architecture & 38-service registry | `TESTED` | Room v9 `MIGRATION_8_9`, `MetaMuseBackbone`, JSON contract export |
| 2 | UCC Knowledge Engine (Art. 1–12 + WA RCW 62A + 7 states) | `TESTED` | Includes Art. 6 repeal status & 2022 Art. 12 CERs |
| 3 | LOIS-inspired Legal Research | `TESTED` | Live keyless HTTPS Federal Register, eCFR & CourtListener client + citation URL verifier |
| 4 | Business Analytics & 12-track Education | `TESTED` | 10-metric BI dashboard, 6-month forecast, valuation scenarios, graded quizzes |
| 5 | Financial Instrument Workbench (11 categories) | `TESTED` | Integrated with live `financial_instruments` engine |
| 6 | Asset, Collateral & Vault Integration | `TESTED` | Double-pledge protection, disclosed junior liens, UCC-1 prep, lien log, 4 zero-balance vaults |
| 7 | Autonomous Ops & 11-point Compliance Sentinel | `TESTED` | Research vs. human-approval-gated execution + SHA-256 audit log |
| 8 | External Backend Hosting (Cloud SQL Postgres / Redis / S3 / Bank ACH / 50-state expansion) | `PLANNED` | Reference SQL, OpenAPI, Python & TS code are `IMPLEMENTED` in `backend/commercial_intelligence_api/`, awaiting external cloud deployment |
