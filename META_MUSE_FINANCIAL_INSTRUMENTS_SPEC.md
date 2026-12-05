# ANIKA NEXUS — Universal Financial Instruments & Vault Engine Specification

- **Package (`applicationId`)**: `com.aistudio.anikanexus.osckyd` (namespace `com.example`)
- **Version**: `2` (`2.0`)
- **Database**: Room **v8** via non-destructive `MIGRATION_7_8` (all v1–v7 tables preserved)
- **Navigation Route**: `financial_instruments` (`ROUTE_FINANCIAL_INSTRUMENTS`)
- **Firebase Project**: `gen-lang-client-0554885419`
- **Firestore Named Database**: `ai-studio-android-anikanex-1905fcab-16a1-4cb9-8175-662dabd4d3b6`
- **Primary Base Contract (Preserved)**: `AnikaConstants.GARCIA_CONTRACT_ADDRESS`
- **Base Mainnet USDC (`8453`)**: `0x833589fCD6eDb6E08f4c7C32D4f71b54bdA02913`
- **Base Sepolia USDC (`84532`)**: `0x036CbD53842c5426634e7929541eC2318f3dCF7e`

---

## 1. Instrument Families (10 Total · Dual Market Division)

Supports both **ANIKA INC Proprietary** (`ANIKA_PROPRIETARY`) and **Third-Party External** (`THIRD_PARTY_EXTERNAL`) instruments:

### Traditional Negotiable Instrument Families (4)
1. `PROMISSORY_NOTE` — Digital Promissory Note
2. `BILL_OF_EXCHANGE` — Bill of Exchange (drawee required)
3. `CERTIFICATE_OF_DEPOSIT` — Certificate of Deposit (UCC § 3-104(j) bank acknowledgment notice enforced)
4. `COMMERCIAL_DRAFT` — Commercial Draft (drawee required)

### ANIKA INC Proprietary Proposed Designs (6 — require counsel classification prior to issuance)
5. `ANIKA_ASSET_BACKED_NOTE`
6. `ANIKA_ROYALTY_CERTIFICATE` (classified `SECURITY_COUNSEL_REVIEW_REQUIRED`)
7. `ANIKA_REVENUE_PARTICIPATION_CERT` (classified `SECURITY_COUNSEL_REVIEW_REQUIRED`)
8. `ANIKA_DIGITAL_SETTLEMENT_CERT`
9. `ANIKA_COLLATERAL_PARTICIPATION_RECORD` (classified `UCC_ART9_SECURED_CLAIM`)
10. `ANIKA_TREASURY_NOTE`

> **Legal Separation Rule:** A blockchain token representing a financial claim does **not** automatically become a legally negotiable instrument or confer holder-in-due-course status.

---

## 2. 7-Stage Lifecycle & Exception Handling
`DRAFT` → `VALIDATED` → `REGISTERED` → `ISSUED` → `IN_VAULT` / `TRANSFERRED` → `SERVICING` / `MATURED` → `SETTLED` / `DISCHARGED` / `CANCELLED`

- `DISPUTED` and `DEFAULTED` transitions require a documented reason and automatically insert a `CRITICAL` / `BLOCKED` entry into `muse_tasks` requiring Sentinel approval.
- Duplicate issuance is blocked via a `UNIQUE` SQLite index on SHA-256 `contentFingerprint`.
- Double-pledging of collateral is blocked transactionally on `collateralRefId` until explicit authorized collateral release or instrument discharge/cancellation.

---

## 3. Universal Vault Network & 9-Bucket Accounting

All 4 vaults initialize to **$0.00** (zero fabricated or preloaded balances):
- `INSTRUMENT_VAULT` — Non-cash custody for notes, bills, drafts & certificates
- `COLLATERAL_VAULT` — Non-cash locked UCC Art. 9 collateral
- `SETTLEMENT_VAULT` — Liquid cleared USD payment & redemption proceeds
- `DIGITAL_ASSET_VAULT` — Liquid authorized Base USDC / ETH balances

**9 Segregated Integer-Cent (`Long`) Buckets:**
1. Actual Liquid Funds (`available + pending + restricted`)
2. **Available Balance (`withdrawableBalanceCents`)** — only bucket eligible for withdrawal
3. Pending Balance (Reserved during active withdrawals)
4. Restricted Balance (Held)
5. Pledged Collateral (Non-Cash)
6. Instrument Face Value (Non-Cash)
7. Outstanding Obligations (`remainingPrincipal + accruedInterest`)
8. Realized Operating Cash (pulled live from `finance_ledger_entries`)
9. Paper IP Asset Valuations (pulled live from `assets`)

---

## 4. 8-Gate Withdrawal Authorization & Simulation
1. Ownership & Account Authorization (operator identity)
2. Available Liquid Balance (non-cash vaults rejected)
3. Liquidity & Collateral Reserve protection
4. Instrument Encumbrance, Lien, Dispute & Default check
5. Destination Verification (`0x` 40-hex EVM address for Base payouts or distinct liquid vault)
6. Transaction Limit & Policy (`$250,000.00` single-tx default cap)
7. Unique Replay & Idempotency Nonce (`UNIQUE` SQLite index on `withdrawal_requests.idempotencyKey`)
8. Deterministic Pre/Post Simulation + ERC-20 `transfer(address,uint256)` (`0xa9059cbb`) 6-decimal USDC calldata

- Submitting a request atomically reserves `available -> pending` inside a Room transaction.
- Rejection atomically rolls back `pending -> available`.
- Approved internal vault transfers confirm atomically.
- Approved external payouts remain `AWAITING_ONCHAIN_CONFIRMATION` until a verified `0x` 64-hex Base tx hash (or verified settlement receipt reference) is recorded.

---

## 5. Room v8 Migration (`MIGRATION_7_8`) & Firestore Schema
- Tables created: `financial_instruments`, `instrument_transfers`, `universal_vault_accounts`, `vault_ledger_postings`, `withdrawal_requests`, `instrument_audit_logs`.
- Audit trail: SHA-256 hash-chained (`GENESIS_ANIKA_FIN_V1`), mirrored into global `audit_logs` and app-private `AppPrivateAuditFileLogger`.
- Firestore paths (per-user Google Sign-In UID only; anonymous auth prohibited):
  - `/users/{userId}/financial_instruments/{instrumentId}` (retire-only, `delete: false`)
  - `/users/{userId}/vault_ledger_entries/{entryId}` (immutable, `update/delete: false`)

---

## 6. Cross-App Google AI Studio Bridge
Existing `CrossProjectBridgeEngine` is preserved intact. `FinancialInstrumentEngine.buildCrossAppBridgeJson(...)` exports `schemaVersion: "anika.financial.instruments.v1"` connecting:
- **App 1 Role**: Instrument design & creation
- **App 2 Role**: Validation, analytics & servicing

---

## 7. Honest Status Matrix
- **Implemented & Tested Locally**: 10 instrument families, UCC Art. 3/9 classifier, duplicate & double-pledge prevention, Room v8 `MIGRATION_7_8`, endorsement/transfer chain, 4 zero-balance Universal Vaults, 9-bucket accounting isolation, 8-gate withdrawal reservation & rollback, SHA-256 hash-chained audit verification, Meta Muse 31-service registry.
- **Implemented (Requires Live Auth/Network)**: Google Sign-In Firestore sync under `/users/{uid}/financial_instruments`, Gemini operational compliance checklist via Firebase AI Logic.
- **Simulated**: Base L2 ERC-20 USDC `0xa9059cbb` transfer calldata generation (requires external wallet broadcast & verified tx hash receipt).
- **Planned**: Direct live bank ACH/wire settlement rails, automated third-party KYC/AML API, dynamic Firebase Remote Config policy caps.
