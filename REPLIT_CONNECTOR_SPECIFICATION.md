# ANIKA INC — Replit Connector Specification (`replit.platform.adapter`)

- **Platform:** Meta Muse v9.1 (ANIKA App Builder Connectivity Engine)
- **Android Application ID:** `com.aistudio.anikanexus.osckyd` (`namespace = "com.example"`)
- **Service ID:** `replit.platform.adapter`
- **Default Auth State:** `REPO_WORKFLOW_ONLY` (never falsely marked directly connected)
- **Registry Backing Store:** Room v7 `external_app_registry` (`MIGRATION_6_7`, non-destructive)

## 1. Canonical 5-Layer ANIKA INC Integration Architecture

| Layer | Role | Canonical Service ID |
|---|---|---|
| **1. Lovable** | Existing project discovery and management | `lovable.platform.adapter` |
| **2. Replit** | Application development and deployment connector | `replit.platform.adapter` |
| **3. GitHub** | Shared source-code synchronization (GitLab supported as alternative) | `github.sync.adapter` |
| **4. Meta Muse** | Central development intelligence and orchestration | `anika.application.intelligence` / `anika.app.builder.bridge` |
| **5. ANIKA NEXUS** | Unified 19-field application registry | `anika.external.app.registry` |

> **Vendor Boundary:** External third-party advertisements, sponsored search listings, and outside consulting agencies are strictly excluded from this architecture and hold zero connections, tokens, or callbacks inside ANIKA NEXUS.

## 2. Supported Integration Channels (Zero Undocumented Endpoints)

### A. Primary Channel — GitHub / GitLab Repository Workflow
- Authenticates via least-privilege GitHub fine-grained PAT or OAuth token (or GitLab `PRIVATE-TOKEN`), encrypted at rest with Android Keystore (`AES/GCM/NoPadding`, 256-bit key).
- Discovers Replit-origin and hybrid repositories through verified markers:
  - `.replit` configuration file
  - `replit.nix` Nix environment manifest
  - `@replit/*` package dependencies
  - `*.replit.app` live deployment URLs
- Parses `.replit` metadata into structured fields: `run`, `entrypoint`, `modules`, `[deployment]` (`deploymentTarget`, `build`, `publicDir`), and `[[ports]]`.

### B. Deployment Visibility — Live HTTPS Probe
- Executes HTTPS-only `HEAD` / fallback `GET` requests against public `*.replit.app` or custom production domains to verify HTTP reachability and round-trip latency.
- Enforces outbound URL validation blocking plain HTTP, loopback, RFC-1918 private networks, link-local / cloud metadata addresses, and URLs containing embedded user credentials.

### C. Optional Channel — Official User-Supplied MCP Endpoint (JSON-RPC 2.0)
- Only activates when the operator explicitly supplies a verified HTTPS MCP endpoint URL and Bearer token.
- Protocol flow:
  1. `initialize` (`protocolVersion: "2024-11-05"`)
  2. `tools/list` (populates interactive tool chips in the Replit connector card)
  3. `tools/call` (operator-triggered, output automatically secret-redacted and length-capped)
- Failure falls back gracefully to `REPO_WORKFLOW_ONLY` without blocking Git-based workflows.

## 3. Cross-Platform Workflow & Governance Controls

1. **Source-of-Truth Preservation:** Direct writes to `main`, `master`, `production`, `prod`, and `release` are blocked by `AppBuilderSecurityGuard`.
2. **Isolated Branching:** Automated bridge changes create isolated `muse/v91-<slug>-<date>` branches for pull-request review.
3. **Human Approval Queue (`external_app_approvals`):** Mandatory operator sign-off before production deployment, destructive file/repo operations, credential updates, or financial changes.
4. **Secret Redaction:** API tokens, PATs, private keys, and authorization headers are scrubbed prior to Room audit logging, file previews, Markdown exports, and optional Gemini upgrade plan prompts.
5. **Hash-Chained Audit Trail (`external_app_sync_logs`):** Every scan, probe, MCP call, branch creation, and approval appends a SHA-256 hash-chained record mirrored to app-private audit storage.

## 4. Independent Acceptance Matrix (`RP-1` .. `RP-5`)

| Check | Requirement | Honest Verification Rule |
|---|---|---|
| `RP-1` | Authenticate via supported connection | `VERIFIED` if official MCP handshake succeeds; `OPERATIONAL` if GitHub sync is authenticated; `PLANNED` otherwise. |
| `RP-2` | Discover accessible Replit projects | `VERIFIED` once at least one Replit/hybrid repo is detected and registered. |
| `RP-3` | Verify repository access | `OPERATIONAL` when GitHub/GitLab API access is active or a valid repo URL is registered. |
| `RP-4` | Inspect imported project source | `VERIFIED` after parsing `.replit` / `replit.nix` and inspecting a redacted source file. |
| `RP-5` | Verify deployment visibility | `VERIFIED` after probing a live HTTPS `*.replit.app` or custom deployment URL. |
