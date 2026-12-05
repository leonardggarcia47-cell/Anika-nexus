# META MUSE v9.1 ADDENDUM — EXTERNAL AI APP BUILDER CONNECTIVITY
**ANIKA INCORPORATED · ANIKA APP BUILDER CONNECTIVITY ENGINE**
*Updated: 2026-12-05 | Package: `com.aistudio.anikanexus.osckyd` (namespace `com.example`) | Room v7 (`MIGRATION_6_7`)*

---

## 1. Mission & Subsystem Overview

Meta Muse v9.1 integrates **Lovable** and **Replit** as first-class external application development platforms alongside **GitHub** (primary source synchronization) and **GitLab** (alternative repository synchronization). The subsystem lets Meta Muse discover, authenticate with, inspect, analyze, branch, and govern existing applications without rebuilding them or overwriting the original source of truth.

### Registered v9.1 Services

| Service ID | Role | Implementation |
|---|---|---|
| `lovable.platform.adapter` | Official Lovable HTTPS API / MCP JSON-RPC 2.0 + GitHub sync discovery | `AppBuilderPlatformAdapters.kt` |
| `replit.platform.adapter` | Honest Replit repo workflow (`.replit`, `replit.nix`, `*.replit.app`) + optional official MCP | `AppBuilderPlatformAdapters.kt` |
| `anika.external.app.registry` | Unified 19-field external application inventory persisted in Room v7 | `Entities.kt`, `Daos.kt`, `AppBuilderRepository.kt` |
| `anika.app.builder.bridge` | 12-step authorized cross-platform workflow & isolated `muse/v91-*` branching | `AppIntelligenceEngine.kt`, `AppBuilderViewModel.kt` |
| `anika.application.intelligence` | Static stack detection, DB/API extraction, security audit, duplicate detection, health score | `AppIntelligenceEngine.kt` |

---

## 2. Important Implementation Distinction (Lovable vs. Replit)

- **Lovable (`lovable.platform.adapter`)**: Supports direct user-authorized HTTPS MCP JSON-RPC 2.0 (`initialize`, `tools/list`) plus automatic detection of Lovable repositories synced through GitHub (`.lovable/`, `lovable-tagger`, `*.lovable.app`, Vite+React+shadcn+Supabase stack signature).
- **Replit (`replit.platform.adapter`)**: Does **not** call undocumented Replit endpoints and is **never** falsely marked as directly connected (`REPO_WORKFLOW_ONLY` by default). Discovers and inspects Replit applications through official authenticated GitHub/GitLab repository workflows (`.replit`, `replit.nix`, `@replit/*` SDKs, `[deployment]` config, live `*.replit.app` HTTPS probing) plus an optional official user-provided MCP endpoint when authorized.
- **Zero Mock Projects**: The Unified App Registry starts empty until you connect a real provider, discover repositories, inspect a public GitHub repo, or manually register an application.

---

## 3. Unified External App Registry Schema (Room v7 — `MIGRATION_6_7`)

Explicit non-destructive migration `MIGRATION_6_7` preserves all 15 existing v6 tables and adds:
1. **`external_app_registry`**: Stores all 19 required fields (`applicationId`, `applicationName`, `platformOrigin`, `workspaceId`, `projectId`, `repositoryUrl`, `primaryLanguage`, `frontendFramework`, `backendFramework`, `databaseTechnology`, `authProvider`, `deploymentProvider`, `applicationUrl`, `lastSyncedCommit`, `lastInspectionDateMs`, `buildStatus`, `testStatus`, `securityStatus`, `ownershipPermissions`) plus health score, backend completeness score, default branch, detection signals, and source-of-truth preservation flag.
2. **`external_app_sync_logs`**: SHA-256 hash-chained tamper-evident synchronization and inspection history.
3. **`external_app_approvals`**: Human approval queue for production deployments, destructive changes, credential changes, financial operations, protected branch merges, and cross-platform migrations.

---

## 4. Security Architecture (Section G)

- **Encrypted Credential Vault (`AppBuilderCredentialVault`)**: Tokens are encrypted at rest with **Android Keystore `AES/GCM/NoPadding` (256-bit, randomized IV)**. No plaintext secrets are ever written to SharedPreferences or Room.
- **Strict HTTPS & Host Validation**: Outbound connector, repo, and deployment URLs require `https://`, reject embedded URL credentials, and block loopback, private, and link-local metadata hosts.
- **Secret Isolation & Redaction**: GitHub (`ghp_`, `github_pat_`), GitLab (`glpat-`), Google (`AIza`), generic API keys (`sk-`), Lovable/Replit tokens, JWTs, Bearer headers, and PEM private keys are stripped before logging, file preview display, export reports, or optional Gemini upgrade plans.
- **Branch Protection**: Direct automated writes to `main`, `master`, `production`, `prod`, `live`, `stable`, `trunk`, and `release/*` are blocked. Changes branch to `muse/v91-<slug>-<timestamp>`.
- **Human Approval Gates**: Production deployments, destructive changes, credential changes, and financial actions require explicit human approver identity (≥3 chars) and rationale (≥10 chars) recorded with a chained SHA-256 audit digest.

---

## 5. Cross-Platform Development Bridge Workflows (Section D)

Supported verified paths:
- `Lovable → GitHub → Meta Muse → Replit`
- `Replit → GitHub → Meta Muse → Lovable`
- `GitHub → Meta Muse → Lovable`
- `GitHub → Meta Muse → Replit`
- `Origin → Meta Muse → Isolated Branch (Audit Only)`

All 12 workflow steps are tracked live in the **ANIKA APP BUILDER COMMAND CENTER** (`ROUTE_APP_BUILDER = "app_builder_command"`).

---

## 6. Independent Acceptance Verification Matrix (Section I)

Evaluated honestly from live evidence (never pre-marked verified without real proof):
- **Lovable (`LV-1`..`LV-5`)**: Auth via MCP/API, workspace discovery, project discovery, details & source inspection, deployment probe.
- **Replit (`RP-1`..`RP-5`)**: Supported repo workflow or official MCP auth, Replit repo discovery, repo access verification, imported source inspection, `*.replit.app` deployment visibility.
- **Shared (`SH-1`..`SH-4`)**: Unified registry registration, duplicate detection, commit comparison & conflict detection, original project preservation.
