# ANIKA NEXUS 5.0 — Universal Platform Architecture

**Organization:** ANIKA Incorporated · Garcia Holdings LLC  
**Primary Identity:** `leonardg.base.eth`  
**Founder Wallet:** `0x2E85106E70B556bc88dd36131A2650b1bd81dF16`  
**Target Networks:** Base Mainnet (`8453`) · Base Sepolia Testnet (`84532`)  
**Persistence:** Room SQLite v10 (50 entities, preserved unchanged) + Android Keystore AES-256-GCM / SHA-256 sealed Moshi JSON stores  

---

## 1. Foundational Layers

| Layer | Module | Role |
|---|---|---|
| Universal Identity & Constants | `domain/AnikaDomainModels.kt` | `leonardg.base.eth`, Founder wallet, Base `8453` & Base Sepolia `84532`, spending caps (`0.05 ETH/tx`, `0.10 ETH/24h`), RBAC roles |
| Universal Department Registry | `domain/UniversalDepartmentRegistry.kt` | All 8 organizational departments & 70 explicitly named agents with manifests, protocols, RBAC roles, non-autonomous guardrails (`autonomousExecutionAllowed = false`), wallet tier `NONE_UNTIL_APPROVED`, event subscriptions & external provider dependencies |
| Universal Platform Foundation | `domain/UniversalPlatformFoundationEngine.kt` | 12-type SHA-256 chained Event Bus (`verifyEventChain`), A2A/MCP message envelopes, dependency-checked & MFA-gated task delegation, verification-tiered memory (`VERIFIED_RECORD`, `GENERATED_ANALYSIS`, `UNVERIFIED_NOTE`), and live telemetry aggregator |
| Universal Asset Reconciliation | `domain/UniversalAssetReconciliationEngine.kt` | Deterministic permanent `UAI-ANIKA-<CODE>-<HASH8>` IDs unifying Room `AssetEntity`, 1:1:1 Physical Portfolio (`UniversalPortfolioAsset`), all 44 `SunoCatalog` tracks (version-preserving duplicate detection), `CdpDeploymentRecord`s, and 4-tab Google Sheets CSV/TSV imports with separated valuations |
| Universal Live Integration Gateway | `domain/UniversalIntegrationGatewayEngine.kt` & `network/UniversalGatewayHttpClient.kt` | All 13 enterprise/Web3 protocols, honest per-provider live status, HTTPS & private-host validation, isolated Keystore credential storage, and real OkHttp health probes |
| Creative, Docs & Marine Engines | `domain/UniversalDomainWorkspacesEngine.kt` | Motion Picture Studio (Anika/Leonard/Sara/Muse/Gemini roles, 6 production stages), Enterprise Documents & SHA-256 E-Sign Envelopes (`mailto:` zero-permission draft handoff + MFA-gated internal acknowledgment), and Marine Research / Giant Clam (`Tridacna gigas`) / Grants library |
| Encrypted Platform Store | `util/NexusUniversalPlatformStore.kt` | Pure-JVM `NexusUniversalPlatformCodec` (SHA-256 tamper-evident sealing + forbidden secret exclusion) and `NexusUniversalPlatformStore` (`nexus_universal_platform_v1.enc` + isolated `nexus_gateway_creds/gw_cred_<id>.enc`) |

---

## 2. Eight Organizational Departments (70 Named Agents)

1. **Executive Intelligence (`EXEC`)** — 6 agents (`AGT-EXEC-01..06`)
2. **Financial Intelligence (`FIN`)** — 9 agents (`AGT-FIN-01..09`)
3. **Web3 & Blockchain (`WEB3`)** — 10 agents (`AGT-WEB3-01..10`)
4. **Universal Asset Management (`UAM`)** — 8 agents (`AGT-UAM-01..08`)
5. **AI Research & Development (`AIRD`)** — 10 agents (`AGT-AIRD-01..10`)
6. **Music & Entertainment (`MEDIA`)** — 11 agents (`AGT-MEDIA-01..11`)
7. **Enterprise Operations (`ENT`)** — 8 agents (`AGT-ENT-01..08`)
8. **Education & Research (`EDU`)** — 8 agents (`AGT-EDU-01..08`)

**Total:** 70 unique agents. None may execute privileged or financial transactions autonomously; every privileged action requires `FOUNDER_ADMIN` role + verified MFA.

---

## 3. Master Command Center — 18 Canonical Workspaces

`MasterCommandCenterTab` (`ui/components/NexusCommandCenterTabs.kt`) exposes all 18 canonical workspaces mapped directly to tabs inside `MainnetExecutionHubScreen` (`tabs 0..20`), alongside quick links to all preserved original modules (`10-Step Tx`, `IP Accounting`, `Meta Muse Audit`, `Browser & Drive`, `Suno 44`, `AI Studio`, `Finance Dept`):

1. Universal Asset Portfolio (`tab 11`)
2. Agent Network (70 Agents · 8 Departments) (`tab 14`)
3. Live Integration Center (13 Protocols) (`tab 15`)
4. Universal Tool Registry & Dev Center (`tab 7`)
5. Coinbase Smart Contract Factory (`tab 13`)
6. Base Mainnet & Sepolia Execution (`tab 2`)
7. Ocean Asset Forge (1:1:1 Physical-to-NFT) (`tab 10`)
8. Universal IP Forge & Mint Pipeline (`tab 9`)
9. IFS Cloud Enterprise ERP Connector (`tab 12`)
10. Motion Picture Studio (`tab 16`)
11. Garcia Sounds & Music Catalog (`tab 5` / Suno 44)
12. Enterprise Documents & E-Signatures (`tab 17`)
13. Education & Curriculum (`tab 18`)
14. Marine Biology & Giant Clam Research (`tab 19`)
15. Universal Monitoring & Event Bus (`tab 20`)
16. Security Operations & Audit Trail (`tab 6`)
17. Treasury, Accounting & Royalties (`tab 3`)
18. AI Concierge & Knowledge Memory (`tab 14` / AI Studio)

---

## 4. Provider Connectivity Matrix (Honest Status)

### Built-In / Ready Without External API Keys
- **Room SQLite Database (v10):** Connected live (`local://anika_nexus_room_v10`).
- **Encrypted Nexus Drive (Android Keystore AES-256-GCM):** Connected live (`keystore://AES-256-GCM`).
- **Google Gemini (Firebase AI Logic + App Check):** Connected live (`firebase://ai-logic/app-check`, advisory-only).
- **Base Mainnet (8453) & Base Sepolia (84532) Public RPCs:** Staged for live `eth_blockNumber` HTTPS probe.
- **Google Sheets 4-Tab Offline Importer:** CSV/TSV parsing active locally (`GS1`–`GS4`).
- **Device Email Draft Handoff:** Zero-permission `ACTION_SENDTO` (`mailto:`) active locally.

### External Providers (Honest `AWAITING_CREDENTIALS` / `AWAITING_OAUTH`)
- Firebase Firestore Cloud Sync (activates on Google Sign-In via Credential Manager)
- Coinbase CDP Bundler & Paymaster (ERC-4337)
- Coinbase Account / Advanced Trade
- BaseScan Contract Verification API
- WalletConnect Relay v2
- Google Sheets & Drive Live API
- IFS Cloud ERP Connector (OData / MCP / OAuth 2.0)
- OpenAI API Adapter
- Anthropic Claude Adapter
- Stripe Commerce Gateway
- Automated Email Delivery API (SMTP/REST)
- External Electronic Signature Service (DocuSign / Adobe Sign)

---

## 5. Mandatory Accuracy & Legal Disclosures

- **Gas Sponsorship:** Sponsored ERC-4337 deployments allow a paymaster/sponsor to pay network fees on the user's behalf; blockchain execution still consumes gas and is never zero-cost.
- **Valuation Separation:** `ownerDeclaredValuationUsd`, `independentAppraisalUsd`, and `marketObservationUsd` are stored and totaled separately — never commingled.
- **Physical-to-NFT Legal Title:** Minting or transferring an NFT does not automatically transfer legal title to a physical specimen or property without executed off-chain legal documentation.
- **Electronic Signatures:** Internal e-signatures store a SHA-256 hash, signer identity, and timestamp inside the encrypted app audit store; externally binding DocuSign/Adobe Sign workflows require authorized provider credentials.
- **Storage & Permissions:** Zero new dangerous/prohibited Android permissions or ad SDKs were added.
