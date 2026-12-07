# ANIKA Nexus — AI Application Toolkit & Universal Developer Tool Center (v3.0.0)

Shared integration specification governing both **Google AI Studio Gemini** and **Meta Muse** inside the existing ANIKA Nexus architecture.

- **Contract Version:** `3.0.0`
- **Locked Android Package:** `com.aistudio.anikanexus.osckyd` (namespace `com.example`, version `2` / `2.0`, Room DB `10`)
- **Locked Network & Policy:** Base Mainnet (Chain ID `8453`), `0.05 ETH` per transaction, `0.10 ETH` rolling 24-hour daily cap
- **Garcia IP Catalog Contract:** `0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF`

---

## 1. Provider Verification Findings (`trygravity.ai` vs Official Vercel AI SDK)

Before integrating any SDK from the sponsored developer card, both the destination host and the official Vercel SDK were verified:

| Label | Observed Host | Actual Provider | Vercel-Owned SDK? | Decision |
| :--- | :--- | :--- | :--- | :--- |
| Sponsored Card ("Vercel") | `trygravity.ai` | **Gravity** — AI-native advertising & monetization network connecting AI answers with brand advertisers (Vercel is an advertiser). | **No** | **REJECTED** — Do not install SDKs, scripts, or tracking pixels from `trygravity.ai`. Blocked in both Android and backend URL validators. |
| Official Vercel AI SDK | `ai-sdk.dev` | **Vercel Inc.** (`npm` package `ai@^7.0.0`, repo `https://github.com/vercel/ai`). | **Yes** | **APPROVED** — Wrapped behind the provider-independent `AnikaAiProviderAdapter` TypeScript interface. |

### Verified Official Vercel AI SDK v7+ API Surface
- **Streaming:** `streamText({ model, prompt })` (`result.textStream`)
- **Structured Outputs:** `generateText` / `streamText` with `output: Output.object({ schema: z.object(...) })` (replaces deprecated `generateObject`)
- **Tool Calling:** `tool({ description, inputSchema: z.object(...), execute })` with `stopWhen: isStepCount(n)` (replaces deprecated `maxSteps`)
- **Modular Providers:** `@ai-sdk/google`, `@ai-sdk/openai` (credentials read strictly from server environment variables; never baked into APKs)
- **Android Native Runtime:** Uses pre-provisioned **Firebase AI Logic (`Firebase.ai`)** with App Check attestation and automatic split-timeout failover (`gemini-4-hydrogen` / `ThinkingLevel.LOW` -> `gemini-3.5-flash-lite` / `ThinkingLevel.MINIMAL`).

---

## 2. Six Toolkit Modules + Three Universal Tool Expansion 3.0 Modules

1. **AI Streaming Engine**
   - Android: Real-time `generateContentStream()` via `GeminiFailoverHelper`, optional RAG context grounding with citations, cancelable job, explicit error propagation.
   - Backend (`POST /v1/ai/stream`): Server-Sent Events (`text/event-stream`) emitting `status`, `citation`, `delta`, and `done` frames. Clearly flags when no upstream external LLM key is configured instead of fabricating synthetic model replies.
2. **Universal Tool Calling**
   - Shared versioned tool registry (`GET /v1/tools`, `POST /v1/tools/execute`, `GET /v1/tools/logs`).
   - Enforces role permissions (`PUBLIC < BUILDER < FOUNDER_ADMIN`) and input JSON schema validation.
   - Privileged actions (`stage_contract_manifest`, `approve_muse_remediation`, `repo_apply_patch`) queue pending explicit **Founder Admin + MFA** human approval (`POST /v1/tools/approvals/{log_id}`). Autonomous AI identities (`GEMINI_AI_STUDIO`, `META_MUSE`) are strictly blocked from self-approving.
3. **Structured Output Engine**
   - Android: Live Gemini `Schema.obj(...)` streaming JSON generation plus deterministic local JSON schema validation.
   - Backend (`GET /v1/schemas`, `POST /v1/structured/validate`): Built-in schemas (`ip_asset_summary`, `security_audit_brief`, `smart_contract_plan`) plus custom schema validation with field-level diagnostics.
4. **Knowledge & RAG Engine**
   - Chunking + SHA-256 content hashes + normalized TF-IDF cosine similarity retrieval + source citations (`docId`, `title`, `chunkIndex`, `score`, `contentSha256`).
   - Strict access scopes: `PUBLIC`, `BUILDER`, `FOUNDER_ONLY`. Lower roles never receive `FOUNDER_ONLY` documents or citations.
5. **TypeScript AI SDK Workshop & AI Code Workshop**
   - Multi-language generator & static validator (TypeScript AI SDK v7+, Kotlin Firebase AI Logic, Python, Solidity).
   - Flags unbalanced delimiters, hardcoded credential patterns, `eval(`, `trygravity.ai` tracker URLs, deprecated `generateObject`/`maxSteps`, and floating Solidity pragmas.
6. **Universal Build Coordinator (Muse + Gemini Shared Governance)**
   - Shared task registry with builder assignment (`GEMINI_AI_STUDIO`, `META_MUSE`, `FOUNDER_HUMAN`), semantic version tags, immutable build history, unified line-by-line diff comparator, and active overlapping-file **conflict detection**.
7. **Smart Contract Workshop (Reuses Existing Factory — Zero Duplication)**
   - Filters and audits existing `SmartContractFactoryEngine.TEMPLATES` across **ERC-20**, **ERC-721**, **ERC-1155**, Royalty, and Vault standards, running the existing 7-dimension NFT Factory security auditor before staging.

---

## 3. Running & Testing

```bash
# Node.js >= 22 standalone backend (zero external npm packages required)
export ANIKA_TOOLKIT_ADMIN_KEY="<strong-random-admin-secret-at-least-24-chars>"
node backend/ai_application_toolkit/server.mjs

# Live HTTP + SSE + SQLite backend integration tests
node --test backend/ai_application_toolkit/test/toolkit.test.mjs

# Android policy checks + JVM acceptance suites
gradle verifyAnikaManifestPolicy verifyAnikaSecretsHygiene verifyAnikaHardwareReadiness \
  :app:testDebugUnitTest --tests "com.example.UniversalToolCenterExpansion3Test" --console=plain
```

> **Production Hosting Note:** Terminate TLS behind a reverse proxy (HTTPS only). Do not expose `ANIKA_TOOLKIT_ADMIN_KEY` or tenant `X-API-Key` values in source code, logs, or unencrypted backups.
