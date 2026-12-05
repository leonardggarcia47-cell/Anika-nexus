# ANIKA INC — Revenue Generation Engine v1.0 & Super Build Deployment Deliverable

**Date:** 2026-12-05
**Application Package:** `com.aistudio.anikanexus.osckyd` (`namespace = com.example`, `versionCode = 2`, `versionName = "2.0"`)
**Separate Deployments Preserved:** Yes — Anika Nexus and Meta Muse communicate via shared authenticated API & schema contracts (`anika.metamuse.superbuild.v1` and `anika.revenue.engine.v1`).
**First Commercial Business:** **ANIKA AI BUSINESS AUTOMATION** (HVAC, Plumbing, Contractors, Local Service Companies, Small Businesses)
**Default Payment Mode:** `TEST_MODE` (strictly isolated from live `SETTLEMENT_VAULT` cash until human-authorized live verification).

## 1. Environment & Preview URLs
- **Development App Preview URL:** `https://ais-dev-kwn4aakvckrqhva6zolwnc-386523534461.us-east1.run.app`
- **Shared App Preview URL:** `https://ais-pre-kwn4aakvckrqhva6zolwnc-386523534461.us-east1.run.app`
- **Firebase Project ID:** `gen-lang-client-0554885419`
- **Firestore Named Database:** `ai-studio-android-anikanex-1905fcab-16a1-4cb9-8175-662dabd4d3b6`
- **Customer-Facing Website Bundle:** `/public/anika-ai-automation/index.html` *(ready to host on Firebase Hosting / Cloud Run)*

## 2. Database Migrations (Non-Destructive)
- `MIGRATION_5_6`: Meta Muse v9 task queue, memory fabric, ad governance gates (`3` tables).
- `MIGRATION_6_7`: External App Builder registry, sync logs, approvals (`3` tables).
- `MIGRATION_7_8`: Financial Instruments & 4 zero-balance Universal Vaults (`6` tables).
- `MIGRATION_8_9`: Super Build UCC Art. 1–12, LOIS legal research, BI, collateral/liens, education, Compliance Sentinel, autonomous ops (`16` tables).
- `MIGRATION_9_10`: Revenue Generation Engine v1.0 (`10` tables: `rev_products`, `rev_customers`, `rev_leads`, `rev_appointments`, `rev_orders`, `rev_subscriptions`, `rev_payments`, `rev_refunds`, `rev_support_tickets`, `rev_webhook_events`).

## 3. Shared Authenticated Services Integrated (45 Total)
- **31** prior core, App Builder, and Financial Instruments/Vault services.
- **+7** Super Build services (`anika.superbuild.orchestrator`, `anika.ucc.knowledge.engine`, `anika.lois.legal.research`, `anika.business.analytics`, `anika.collateral.management`, `anika.autonomous.education`, `anika.compliance.sentinel`).
- **+7** Revenue Engine v1.0 services (`anika.revenue.engine`, `anika.product.factory`, `anika.customer.acquisition`, `anika.sales.commerce`, `anika.payment.webhooks`, `anika.revenue.ledger`, `anika.ai.business.automation`).

## 4. API Endpoints (`backend/commercial_intelligence_api/server.py`)
- `GET /api/v1/health` — Public liveness check.
- `GET /api/v1/services` — Bearer Firebase ID Token (`45` canonical services).
- `POST /api/v1/legal/citations/verify` — Bearer Firebase ID Token.
- `POST /api/v1/vaults/withdrawals/preflight` — Bearer Firebase ID Token.
- `GET /api/v1/revenue/catalog` — Active `ANIKA AI BUSINESS AUTOMATION` catalog & pricing.
- `POST /api/v1/revenue/public/leads` — Customer-facing website lead & booking intake.
- `GET /api/v1/revenue/dashboard` — Bearer Firebase ID Token (11 segregated metrics).
- `POST /api/v1/revenue/checkout` — Bearer Firebase ID Token (idempotent checkout & invoice total).
- `POST /api/v1/revenue/webhooks/payment` — Constant-time HMAC-SHA256 `Stripe-Signature` verifier with 300s replay guard & event-ID dedupe.
- `POST /api/v1/revenue/refunds` — Bearer Firebase ID Token + explicit human approver identity & rationale.

## 5. Honest Operational vs. Planned Boundary
- **TESTED / OPERATIONAL (in Android app & local JVM tests):**
  - 45-service canonical registry (`MetaMuseBackbone`), Room non-destructive migrations v5 → v10.
  - Complete UCC Art. 1–12 catalog (14 articles, WA `RCW Title 62A`, 7 US states), live keyless HTTPS legal research (Federal Register, eCFR, CourtListener), 4-tier authority labels, citation verifier, 12-track graded education engine, double-pledge collateral guard, 11-point Compliance Sentinel.
  - Full `ANIKA AI BUSINESS AUTOMATION` product catalog (`$297/mo`, `$597/mo`, `$1,197/mo`, `$1,499` one-time), lead pipeline, AI customer response drafting (Gemini via Firebase AI Logic), appointment booking, follow-up tracking, CRM conversion, checkout order + linked `finance_invoices` creation, subscription management, constant-time HMAC-SHA256 webhook verification & replay protection, SHA-256 digital receipts, customer service tickets, human-approved refunds, and the 11-metric revenue dashboard.
  - Strict accounting isolation: `TEST_MODE` receipts NEVER credit `SETTLEMENT_VAULT` or post fake cash; only `LIVE_VERIFIED` human-authorized receipts post gross revenue + processing fee to `finance_ledger_entries` and credit net cleared proceeds to `SETTLEMENT_VAULT`.
  - Owner-only Firestore security rules deployed to `gen-lang-client-0554885419` (Google Sign-In required; zero anonymous auth).
- **IMPLEMENTED (awaiting external hosting / live credentials):**
  - Standalone FastAPI gateway (`server.py`) & PostgreSQL DDLs (`schema.sql`, `revenue_schema.sql`).
  - Customer-facing HTML website (`/public/anika-ai-automation/index.html`) — built and exportable from the app; host on Firebase Hosting or Cloud Run to assign a public custom domain.
- **PLANNED (not yet externally provisioned):**
  - Live Stripe merchant API secret keys & live webhook endpoint registration (enter keys via AI Studio Secrets panel when ready to leave `TEST_MODE`).
  - Managed Cloud SQL PostgreSQL instance deployment & external SMS/email carrier API dispatch (Twilio/SendGrid).
  - Automated Google Play Console production publishing (requires manual release submission in Play Console).
