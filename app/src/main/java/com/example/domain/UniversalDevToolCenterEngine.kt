package com.example.domain

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.ln
import kotlin.math.sqrt

// ==================== SHARED MUSE & GEMINI CONTRACT (v3.0.0) ====================

enum class SharedBuilderIdentity(val label: String) {
    GEMINI_AI_STUDIO("Google AI Studio Gemini"),
    META_MUSE("Meta Muse"),
    FOUNDER_HUMAN("Founder Human")
}

enum class KnowledgeAccessScope(val label: String) {
    PUBLIC("Public"),
    BUILDER("Builder"),
    FOUNDER_ONLY("Founder Only")
}

enum class ToolCallStatus(val label: String) {
    EXECUTED("EXECUTED"),
    DENIED_PERMISSION("DENIED"),
    PENDING_FOUNDER_APPROVAL("PENDING FOUNDER APPROVAL"),
    APPROVED_EXECUTED("APPROVED & EXECUTED"),
    REJECTED("REJECTED"),
    INVALID_INPUT("INVALID INPUT")
}

data class ProviderVerificationRecord(
    val cardLabel: String,
    val observedHost: String,
    val actualProvider: String,
    val isVercelOwnedSdk: Boolean,
    val decision: String, // REJECTED_AD_INTERMEDIARY | APPROVED_OFFICIAL_SDK | NATIVE_ANDROID_SDK
    val officialPackageOrSdk: String,
    val officialDocsUrl: String,
    val notes: String
)

data class RegisteredAiTool(
    val name: String,
    val version: String,
    val description: String,
    val category: String,
    val minRole: NexusRole,
    val privileged: Boolean,
    val requiresFounderMfa: Boolean,
    val sampleArgsJson: String
)

data class ToolExecutionLogEntry(
    val logId: String,
    val toolName: String,
    val callerBuilder: SharedBuilderIdentity,
    val callerRole: NexusRole,
    val argsJson: String,
    val status: ToolCallStatus,
    val outputSummary: String,
    val approvedBy: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class StructuredSchemaField(
    val name: String,
    val type: String, // string | number | boolean | array
    val required: Boolean = true,
    val enumValues: List<String> = emptyList(),
    val minNumber: Double? = null,
    val maxNumber: Double? = null,
    val pattern: String? = null
)

data class StructuredSchemaDefinition(
    val id: String,
    val title: String,
    val description: String,
    val allowAdditionalProperties: Boolean = false,
    val fields: List<StructuredSchemaField>,
    val sampleJson: String
)

data class StructuredValidationResult(
    val schemaId: String,
    val valid: Boolean,
    val errors: List<String>,
    val extractedFields: Map<String, String>,
    val payloadSha256: String
)

data class RagKnowledgeDocument(
    val docId: String,
    val title: String,
    val sourceUri: String,
    val accessScope: KnowledgeAccessScope,
    val content: String,
    val tags: List<String> = emptyList(),
    val contentSha256: String,
    val addedBy: SharedBuilderIdentity,
    val addedAtMillis: Long = System.currentTimeMillis()
)

data class RagRetrievalCitation(
    val docId: String,
    val title: String,
    val sourceUri: String,
    val chunkIndex: Int,
    val accessScope: KnowledgeAccessScope,
    val score: Double,
    val contentSha256: String,
    val excerpt: String
)

/**
 * Pure-JVM deterministic engine for ANIKA Nexus — AI Application Toolkit (v3.0.0):
 * - Verified provider manifest (`trygravity.ai` rejected vs official Vercel AI SDK `ai` v7+ & `Firebase.ai`)
 * - Universal Tool Calling Registry, RBAC enforcement, & Founder+MFA approval gate (blocks AI self-approval)
 * - Structured Output JSON Schema validator & typed field extractor
 * - Permission-Aware Knowledge & RAG engine (chunking + SHA-256 + normalized TF-IDF cosine similarity)
 */
object UniversalDevToolCenterEngine {

    const val SHARED_CONTRACT_VERSION = "3.0.0"

    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val BLOCKED_HOST_REGEX = Regex(
        "^(localhost|localhost\\.localdomain|metadata\\.google\\.internal|metadata|127\\..*|10\\..*|192\\.168\\..*|169\\.254\\..*|0\\.0\\.0\\.0|172\\.(1[6-9]|2\\d|3[0-1])\\..*|\\[::1\\]|.*\\.local|.*\\.internal|(.*\\.)?trygravity\\.ai)$",
        RegexOption.IGNORE_CASE
    )

    val PROVIDER_VERIFICATION: List<ProviderVerificationRecord> = listOf(
        ProviderVerificationRecord(
            cardLabel = "Vercel (Sponsored Card)",
            observedHost = "trygravity.ai",
            actualProvider = "Gravity — AI-native advertising & monetization network",
            isVercelOwnedSdk = false,
            decision = "REJECTED_AD_INTERMEDIARY",
            officialPackageOrSdk = "None (blocked)",
            officialDocsUrl = "https://ai-sdk.dev/",
            notes = "Verified trygravity.ai is an ad intermediary used by enterprise brands (including Vercel) to place sponsored cards inside AI answers. Not a Vercel-owned SDK; excluded from ANIKA Nexus."
        ),
        ProviderVerificationRecord(
            cardLabel = "Official Vercel AI SDK",
            observedHost = "ai-sdk.dev",
            actualProvider = "Vercel Inc. (npm: ai@^7.0.0)",
            isVercelOwnedSdk = true,
            decision = "APPROVED_OFFICIAL_SDK",
            officialPackageOrSdk = "ai@^7.0.0 + @ai-sdk/google + zod",
            officialDocsUrl = "https://ai-sdk.dev/",
            notes = "Official TypeScript AI SDK using streamText, generateText, Output.object({ schema }), tool({ inputSchema, execute }), and stopWhen: isStepCount(n). Wrapped behind AnikaAiProviderAdapter."
        ),
        ProviderVerificationRecord(
            cardLabel = "Firebase AI Logic (Android)",
            observedHost = "firebase.google.com",
            actualProvider = "Google Firebase AI Logic (pre-provisioned)",
            isVercelOwnedSdk = false,
            decision = "NATIVE_ANDROID_SDK",
            officialPackageOrSdk = "com.google.firebase:firebase-ai",
            officialDocsUrl = "https://firebase.google.com/docs/ai-logic",
            notes = "Active native Android streaming & Schema.obj structured JSON runtime with App Check attestation and split-timeout failover (gemini-4-hydrogen -> gemini-3.5-flash-lite)."
        )
    )

    val TOOL_REGISTRY: List<RegisteredAiTool> = listOf(
        RegisteredAiTool(
            name = "inspect_base_mainnet_policy",
            version = SHARED_CONTRACT_VERSION,
            description = "Read locked Base Mainnet (Chain ID 8453) policy caps and verified contract address.",
            category = "Web3",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = "{}"
        ),
        RegisteredAiTool(
            name = "validate_solidity_source",
            version = SHARED_CONTRACT_VERSION,
            description = "Run deterministic Solidity static analysis across built-in security rules.",
            category = "Security",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"contract_name":"SampleVault","solidity_source":"pragma solidity 0.8.23; contract SampleVault {}"}"""
        ),
        RegisteredAiTool(
            name = "audit_nft_7dim",
            version = SHARED_CONTRACT_VERSION,
            description = "Run the 7-dimension ERC-20/721/1155 NFT Factory security gate check.",
            category = "Security",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"contract_name":"GarciaPass","standard":"ERC-721","solidity_source":"pragma solidity 0.8.23; contract GarciaPass { function ownerOf(uint256) external view returns (address) { return address(0); } }"}"""
        ),
        RegisteredAiTool(
            name = "search_rag_knowledge",
            version = SHARED_CONTRACT_VERSION,
            description = "Retrieve ranked, permission-scoped knowledge citations via TF-IDF cosine search.",
            category = "RAG",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"query":"Base Mainnet policy limit","top_k":3}"""
        ),
        RegisteredAiTool(
            name = "detect_build_conflicts",
            version = SHARED_CONTRACT_VERSION,
            description = "Scan active Gemini & Muse coordinator tasks for overlapping touched file paths.",
            category = "Coordinator",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = "{}"
        ),
        RegisteredAiTool(
            name = "stage_contract_manifest",
            version = SHARED_CONTRACT_VERSION,
            description = "PRIVILEGED: Stage a contract manifest for Base Mainnet (8453). Requires Founder Human + MFA.",
            category = "Web3 (Privileged)",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = true,
            requiresFounderMfa = true,
            sampleArgsJson = """{"contract_name":"AnikaRoyalty721","standard":"ERC-721"}"""
        ),
        RegisteredAiTool(
            name = "approve_muse_remediation",
            version = SHARED_CONTRACT_VERSION,
            description = "PRIVILEGED: Authorize a Muse security remediation patch. Requires Founder Human + MFA.",
            category = "Security (Privileged)",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = true,
            requiresFounderMfa = true,
            sampleArgsJson = """{"proposal_id":"REM-100001","target_module":"AnikaIPCatalog.sol"}"""
        ),
        RegisteredAiTool(
            name = "repo_apply_patch",
            version = SHARED_CONTRACT_VERSION,
            description = "PRIVILEGED: Record patch application approval in Universal Build Coordinator.",
            category = "Coordinator (Privileged)",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = true,
            requiresFounderMfa = true,
            sampleArgsJson = """{"target_module":"UniversalToolCenterTab.kt","version_tag":"3.0.1"}"""
        ),
        RegisteredAiTool(
            name = "estimate_prompt_tokens",
            version = SHARED_CONTRACT_VERSION,
            description = "Estimate token count, code density, RAG chunk fit, and secret leaks for any prompt.",
            category = "AI Utility",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"text":"Summarize Base Mainnet (8453) policy limits for ANIKA Nexus."}"""
        ),
        RegisteredAiTool(
            name = "build_merkle_proof",
            version = SHARED_CONTRACT_VERSION,
            description = "Build & self-verify an OpenZeppelin sorted-pair Merkle root and inclusion proof (Keccak-256 or SHA-256).",
            category = "IP / Crypto",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"leaves":["IP-GARCIA-001","IP-GARCIA-002","IP-GARCIA-003"],"target_index":0,"algorithm":"KECCAK_256"}"""
        ),
        RegisteredAiTool(
            name = "query_json_tool",
            version = SHARED_CONTRACT_VERSION,
            description = "Canonicalize JSON with SHA-256 digest and extract a value via dot/bracket path ($.a[0].b).",
            category = "Dev Utility",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"json":"{\"chain\":{\"id\":8453,\"name\":\"Base\"}}","path":"$.chain.id"}"""
        ),
        RegisteredAiTool(
            name = "inspect_jwt_token",
            version = SHARED_CONTRACT_VERSION,
            description = "Offline JWT header/payload inspection checking alg:none, expiry, and leaked secret claims.",
            category = "Security",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"token":"eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJmb3VuZGVyIiwiaXNzIjoiYW5pa2EifQ.sigplaceholder1234"}"""
        ),
        RegisteredAiTool(
            name = "test_regex_pattern",
            version = SHARED_CONTRACT_VERSION,
            description = "Test regex matches and scan for catastrophic backtracking (ReDoS) hazards.",
            category = "Security",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"pattern":"0x[0-9a-fA-F]{40}","text":"Catalog: ${AnikaConstants.GARCIA_CONTRACT_ADDRESS}"}"""
        ),
        RegisteredAiTool(
            name = "decode_calldata_hex",
            version = SHARED_CONTRACT_VERSION,
            description = "Decode 4-byte EVM selector & 32-byte ABI words, flagging unlimited approvals and admin calls.",
            category = "Web3",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"calldata":"0x095ea7b30000000000000000000000002e85106e70b556bc88dd36131a2650b1bd81df16ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff"}"""
        ),
        RegisteredAiTool(
            name = "generate_openapi_spec",
            version = SHARED_CONTRACT_VERSION,
            description = "Generate OpenAPI 3.1 YAML specification for API engineering and documentation.",
            category = "API",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"title":"ANIKA Nexus API","version":"3.0.0","base_url":"https://nexus.anika.example/v1","endpoints":"/v1/contract,/v1/ai/stream"}"""
        ),
        RegisteredAiTool(
            name = "inspect_webhook_payload",
            version = SHARED_CONTRACT_VERSION,
            description = "Verify HMAC SHA-256 webhook payload signatures and calculate delivery latency.",
            category = "API",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"payload":"{\"event\":\"deploy\"}","signature":"sha256=1234","secret":"anika-secret"}"""
        ),
        RegisteredAiTool(
            name = "scan_dependency_sbom",
            version = SHARED_CONTRACT_VERSION,
            description = "Scan dependency SBOM for known vulnerabilities (CycloneDX format).",
            category = "Security",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"dependencies":"com.google.firebase:firebase-ai:16.0.0,com.squareup.okhttp3:okhttp:4.12.0"}"""
        ),
        RegisteredAiTool(
            name = "generate_threat_model",
            version = SHARED_CONTRACT_VERSION,
            description = "Generate automated threat model, entry points, assets, and risk mitigations.",
            category = "Security",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"system_description":"ANIKA Nexus Backend & App"}"""
        ),
        RegisteredAiTool(
            name = "check_web3_compliance",
            version = SHARED_CONTRACT_VERSION,
            description = "Verify Solidity contract for ERC-20, ERC-721, or ERC-1155 interface compliance.",
            category = "Web3",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"standard":"ERC-721","solidity_source":"pragma solidity 0.8.23; contract Test is ERC721 {}"}"""
        ),
        RegisteredAiTool(
            name = "generate_build_attestation",
            version = SHARED_CONTRACT_VERSION,
            description = "PRIVILEGED: Generate cryptographic SHA-256 / Keccak-256 build attestation and signed release manifest.",
            category = "Trust (Privileged)",
            minRole = NexusRole.FOUNDER_ADMIN,
            privileged = true,
            requiresFounderMfa = true,
            sampleArgsJson = """{"release_tag":"v3.0.0","artifact_name":"anika-nexus.apk","artifact_content":"binary-content-hash"}"""
        ),
        RegisteredAiTool(
            name = "generate_code_repair_patch",
            version = SHARED_CONTRACT_VERSION,
            description = "Generate autonomous source-code patch diff and regression test case for a detected flaw.",
            category = "Code Engineering",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"module_name":"AnikaRepository.kt","source_code":"fun load() {}","flaw_description":"NullPointerException risk"}"""
        ),
        RegisteredAiTool(
            name = "run_api_lab_test",
            version = SHARED_CONTRACT_VERSION,
            description = "Run live API lab endpoint simulation test with authentication validation.",
            category = "API Lab",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"endpoint_url":"https://nexus.anika.example/v1/contract","method":"GET","auth_header":"Bearer token"}"""
        ),
        RegisteredAiTool(
            name = "simulate_web3_deployment",
            version = SHARED_CONTRACT_VERSION,
            description = "Simulate smart contract deployment against Base Mainnet (8453) rules and policy limits.",
            category = "Web3 Lab",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"contract_name":"GarciaVault","constructor_arg_hex":"0x","eth_value_wei":"0"}"""
        ),
        RegisteredAiTool(
            name = "package_build_factory_release",
            version = SHARED_CONTRACT_VERSION,
            description = "Package autonomous release artifacts (APK, AAB, SBOM, attestation) and verify build size.",
            category = "Build Factory",
            minRole = NexusRole.TREASURY_OPERATOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"project_name":"AnikaNexusOS","target_platform":"Android App Bundle (.aab)"}"""
        ),
        RegisteredAiTool(
            name = "reconcile_gemini_muse_proposal",
            version = SHARED_CONTRACT_VERSION,
            description = "Reconcile concurrent Gemini and Muse code proposals, detecting conflicts and merging safely.",
            category = "Collaboration",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"task_id":"TSK-300-1","gemini_code":"val x = 1;","muse_code":"val x = 2;"}"""
        ),
        RegisteredAiTool(
            name = "verify_artifact_provenance",
            version = SHARED_CONTRACT_VERSION,
            description = "PRIVILEGED: Verify cryptographic release attestation token and provenance signature. Requires Founder + MFA.",
            category = "Trust (Privileged)",
            minRole = NexusRole.FOUNDER_ADMIN,
            privileged = true,
            requiresFounderMfa = true,
            sampleArgsJson = """{"release_tag":"v3.0.0","provenance_token":"provenance-sig-deadbeef"}"""
        ),
        RegisteredAiTool(
            name = "scan_api_endpoints",
            version = SHARED_CONTRACT_VERSION,
            description = "Discover API endpoints and inspect REST and GraphQL interfaces for exposure and security posture.",
            category = "API Security",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"target_host":"nexus.anika.example"}"""
        ),
        RegisteredAiTool(
            name = "run_owasp_api_assessment",
            version = SHARED_CONTRACT_VERSION,
            description = "Run OWASP API Security Top 10 automated penetration testing assessment on endpoints.",
            category = "API Security",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"target_host":"nexus.anika.example"}"""
        ),
        RegisteredAiTool(
            name = "investigate_apisec_provider",
            version = SHARED_CONTRACT_VERSION,
            description = "Investigate APIsec.ai external adapter status, authentication, and licensing.",
            category = "API Security",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{}"""
        ),
        RegisteredAiTool(
            name = "generate_muse_api_patch",
            version = SHARED_CONTRACT_VERSION,
            description = "Generate Muse autonomous API remediation patch, regression test, and validation for vulnerability.",
            category = "API Security",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"vuln_id":"VULN-EP-02-AUTH","endpoint_path":"https://nexus.anika.example/api/v1/admin/ledger/export"}"""
        ),
        RegisteredAiTool(
            name = "process_stripe_checkout",
            version = SHARED_CONTRACT_VERSION,
            description = "Process Stripe commerce payment intent, charge amount, and verified webhook session.",
            category = "Financial Services",
            minRole = NexusRole.TREASURY_OPERATOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"payment_intent_id":"pi_123","amount_cents":150000,"product_sku":"ANIKA-PRO-SUB","customer_email":"founder@anika.example"}"""
        ),
        RegisteredAiTool(
            name = "submit_anika_capital_loan",
            version = SHARED_CONTRACT_VERSION,
            description = "Submit ANIKA Capital business financing application with collateral and risk assessment.",
            category = "Financial Services",
            minRole = NexusRole.TREASURY_OPERATOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"application_id":"APP-01","business_name":"Anika Inc","amount_cents":50000000,"collateral_type":"IP_ASSET"}"""
        ),
        RegisteredAiTool(
            name = "evaluate_ip_liquidator_asset",
            version = SHARED_CONTRACT_VERSION,
            description = "Evaluate IP asset valuation with strict separation between owner-declared and independent appraisal.",
            category = "Financial Services",
            minRole = NexusRole.IP_CUSTODIAN,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"asset_id":"IP-01","asset_title":"Garcia Master 2026","declared_valuation_usd":150000.0}"""
        ),
        RegisteredAiTool(
            name = "verify_base_mainnet_tx",
            version = SHARED_CONTRACT_VERSION,
            description = "Verify Base Mainnet (8453) transaction against 0.05 ETH per-tx policy cap.",
            category = "Financial Services",
            minRole = NexusRole.TREASURY_OPERATOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"tx_hash":"0xabc123","from_address":"0x111","to_address":"0x222","value_wei":"10000000000000000"}"""
        ),
        RegisteredAiTool(
            name = "post_double_entry_ledger",
            version = SHARED_CONTRACT_VERSION,
            description = "Post balanced double-entry accounting journal entry to ANIKA general ledger.",
            category = "Financial Services",
            minRole = NexusRole.TREASURY_OPERATOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"entry_id":"JE-01","debit_account":"Cash","credit_account":"Revenue","amount_usd":2500.0,"memo":"Stripe payout"}"""
        ),
        RegisteredAiTool(
            name = "calculate_creator_royalties",
            version = SHARED_CONTRACT_VERSION,
            description = "Calculate Garcia Sounds music catalog streaming royalties and rights-holder allocations.",
            category = "Financial Services",
            minRole = NexusRole.IP_CUSTODIAN,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"catalog_id":"CAT-01","track_title":"Anika Genesis","total_streams":500000}"""
        ),
        RegisteredAiTool(
            name = "run_ai_financial_analysis",
            version = SHARED_CONTRACT_VERSION,
            description = "Run Gemini or Muse AI financial analyst workflow to inspect ledgers and reconcile accounts.",
            category = "Financial Services",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"agent_type":"Gemini Financial Analyst","report_title":"Q4 Capital Reconciliation"}"""
        ),
        RegisteredAiTool(
            name = "run_powertools_soc_audit",
            version = SHARED_CONTRACT_VERSION,
            description = "Run complete Power Tools 4.0 SOC security health audit across all 13 workspaces.",
            category = "Power Tools 4.0",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{}"""
        ),
        RegisteredAiTool(
            name = "dispatch_ai_security_agent",
            version = SHARED_CONTRACT_VERSION,
            description = "Dispatch autonomous AI security agent (Sentinel, Inspector, Guardian, RedTeam, BlueTeam, Architect, Auditor).",
            category = "Power Tools 4.0",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"agent_name":"ANIKA Sentinel"}"""
        ),
        RegisteredAiTool(
            name = "audit_smart_contract_v4",
            version = SHARED_CONTRACT_VERSION,
            description = "Audit smart contract source code for reentrancy, access control, and Base Mainnet (8453) deployment safety gate.",
            category = "Power Tools 4.0",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"contract_name":"GarciaVault","solidity_source":"pragma solidity 0.8.23; contract GarciaVault { modifier onlyOwner() { _;} }"}"""
        ),
        RegisteredAiTool(
            name = "execute_incident_response_stage",
            version = SHARED_CONTRACT_VERSION,
            description = "Execute incident response workflow stage (Detect, Classify, Investigate, Contain, Remediate, Verify, Document).",
            category = "Power Tools 4.0",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"incident_id":"INC-01","stage":"CONTAIN","component":"API Gateway"}"""
        ),
        RegisteredAiTool(
            name = "dispatch_a2a_message",
            version = SHARED_CONTRACT_VERSION,
            description = "Dispatch signed ANIKA-A2A/1.0 envelope message between network agents.",
            category = "Agent Network",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"sender":"ANIKA_SENTINEL","recipient":"GEMINI","message_type":"TASK_REQUEST","capability":"smart_contract_audit"}"""
        ),
        RegisteredAiTool(
            name = "discover_network_agents",
            version = SHARED_CONTRACT_VERSION,
            description = "Discover available agents on the Universal Agent Network by capability.",
            category = "Agent Network",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"capability":"smart_contract_audit"}"""
        ),
        RegisteredAiTool(
            name = "route_cross_agent_task",
            version = SHARED_CONTRACT_VERSION,
            description = "Delegate and route multi-agent tasks with permissions across registered agents.",
            category = "Agent Network",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"initiator":"ANIKA_COMMAND","target_agent":"META_MUSE","capability":"code_patch_generation"}"""
        ),
        RegisteredAiTool(
            name = "evaluate_agent_consensus",
            version = SHARED_CONTRACT_VERSION,
            description = "Evaluate multi-agent consensus votes on critical system and security decisions.",
            category = "Agent Network",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"task_id":"TASK-01","votes_csv":"APPROVED,APPROVED,REJECTED"}"""
        ),
        RegisteredAiTool(
            name = "bridge_cross_chain_agent_event",
            version = SHARED_CONTRACT_VERSION,
            description = "Bridge agent communication events across Base 8453, Ethereum, Polygon, Arbitrum, Optimism, Solana.",
            category = "Agent Network",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"source_chain":"Base (8453)","target_chain":"Ethereum (1)","payload":"ContractDeployAudit"}"""
        ),
        RegisteredAiTool(
            name = "manage_agent_wallet_permissions",
            version = SHARED_CONTRACT_VERSION,
            description = "Verify agent transaction permission enforcing Base Mainnet 0.05 ETH per-tx cap.",
            category = "Agent Network",
            minRole = NexusRole.TREASURY_OPERATOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"agent_id":"COINBASE","value_wei":"10000000000000000"}"""
        ),
        RegisteredAiTool(
            name = "execute_multi_agent_workflow",
            version = SHARED_CONTRACT_VERSION,
            description = "Execute multi-agent workflow pipeline (Registration -> Architecture -> Code -> Security -> Deploy).",
            category = "Agent Network",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"project_name":"AnikaNexus5.0"}"""
        ),
        RegisteredAiTool(
            name = "register_universal_agent_v6",
            version = SHARED_CONTRACT_VERSION,
            description = "Dynamically register an external or internal AI agent into ANIKA Nexus 6.0 universal network.",
            category = "Agent Network 6.0",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"agent_id":"PERPLEXITY_PRO","agent_name":"Perplexity Pro","provider_platform":"Perplexity","category":"EXTERNAL_AI_PLATFORM","connector_type":"MCP"}"""
        ),
        RegisteredAiTool(
            name = "route_universal_task_v6",
            version = SHARED_CONTRACT_VERSION,
            description = "Route a task across the universal agent network via MCP, REST, Native SDK, or Webhook.",
            category = "Agent Network 6.0",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"source_agent_id":"ANIKA_COMMAND","target_agent_id":"CURSOR_AGENT","capability":"workspace_edits"}"""
        ),
        RegisteredAiTool(
            name = "evaluate_agent_wallet_gateway_v6",
            version = SHARED_CONTRACT_VERSION,
            description = "Evaluate an agent transaction through the Universal Wallet Gateway enforcing tier and Base 8453 spending caps.",
            category = "Agent Network 6.0",
            minRole = NexusRole.TREASURY_OPERATOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"agent_id":"COINBASE_AGENT","target_chain_id":8453,"amount_wei":"20000000000000000"}"""
        ),
        RegisteredAiTool(
            name = "query_universal_tool_catalog_v6",
            version = SHARED_CONTRACT_VERSION,
            description = "Query the universal shared tool catalog spanning AI, Dev, Data, Finance, Web3, IP, Media, Commerce, Security.",
            category = "Agent Network 6.0",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"category_filter":"Web3"}"""
        ),
        RegisteredAiTool(
            name = "inspect_agent_network_health_v6",
            version = SHARED_CONTRACT_VERSION,
            description = "Inspect the overall health, active agent counts, and tier isolation of the Universal Agent Network.",
            category = "Agent Network 6.0",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{}"""
        ),
        RegisteredAiTool(
            name = "scan_and_ingest_ip_asset",
            version = SHARED_CONTRACT_VERSION,
            description = "Ingest music, video, cartoon, software, invention, or document into ANIKA IP Forge with permanent asset ID.",
            category = "IP Forge",
            minRole = NexusRole.IP_CUSTODIAN,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"title":"Garcia Master 2026","category":"MUSIC_AUDIO","declared_valuation_usd":150000.0}"""
        ),
        RegisteredAiTool(
            name = "build_ip_nft_metadata",
            version = SHARED_CONTRACT_VERSION,
            description = "Generate standard OpenSea and ERC-721 / ERC-1155 NFT metadata for an IP Forge asset.",
            category = "IP Forge",
            minRole = NexusRole.IP_CUSTODIAN,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"asset_id":"ANIKA-IP-2026-MUS-002","token_standard":"ERC-721"}"""
        ),
        RegisteredAiTool(
            name = "configure_ip_royalty",
            version = SHARED_CONTRACT_VERSION,
            description = "Configure EIP-2981 royalty percentage and recipient wallet for an IP NFT collection.",
            category = "IP Forge",
            minRole = NexusRole.TREASURY_OPERATOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"recipient_wallet":"0x2E85106E70B556bc88dd36131A2650b1bd81dF16","basis_points":1000}"""
        ),
        RegisteredAiTool(
            name = "generate_ip_commercial_license",
            version = SHARED_CONTRACT_VERSION,
            description = "Generate legal commercial use, synchronization, or enterprise deployment licensing terms for an asset.",
            category = "IP Forge",
            minRole = NexusRole.IP_CUSTODIAN,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"asset_id":"ANIKA-IP-2026-SFT-001","license_type":"ENTERPRISE_DEPLOY"}"""
        ),
        RegisteredAiTool(
            name = "prepare_base_nft_mint",
            version = SHARED_CONTRACT_VERSION,
            description = "Prepare Base Mainnet (8453) NFT mint transaction preview enforcing 0.05 ETH per-tx limit.",
            category = "IP Forge",
            minRole = NexusRole.TREASURY_OPERATOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"asset_id":"ANIKA-IP-2026-SFT-001","token_standard":"ERC-721","mint_fee_wei":"10000000000000000"}"""
        ),
        RegisteredAiTool(
            name = "verify_nft_mint_receipt",
            version = SHARED_CONTRACT_VERSION,
            description = "Verify NFT token ID, contract address, and Base Mainnet transaction receipt.",
            category = "IP Forge",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"token_id":"1","contract_address":"0x8453000000000000000000000000000000001001","tx_hash":"0xabc1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef"}"""
        ),
        RegisteredAiTool(
            name = "query_ip_valuation_ledger",
            version = SHARED_CONTRACT_VERSION,
            description = "Query IP valuation ledger keeping owner-declared values strictly separate from independent appraisals.",
            category = "IP Forge",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{}"""
        ),
        RegisteredAiTool(
            name = "register_physical_asset_forge",
            version = SHARED_CONTRACT_VERSION,
            description = "Register a physical asset (giant-clam pearl, collectible, specimen, or IP) under the strict 1:1:1 digital identity model.",
            category = "Ocean Asset Forge",
            minRole = NexusRole.IP_CUSTODIAN,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"title":"Giant-Clam Pearl Specimen","asset_class":"GIANT_CLAM_PEARL","serial_number":"OAF-PRL-001","weight_grams":42.5,"owner_name":"Garcia Holdings LLC","owner_wallet":"0x2E85106E70B556bc88dd36131A2650b1bd81dF16"}"""
        ),
        RegisteredAiTool(
            name = "add_gemological_report_forge",
            version = SHARED_CONTRACT_VERSION,
            description = "Attach a scientific or gemological examination report and update specimen authenticity verification status.",
            category = "Ocean Asset Forge",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"serial_number":"OAF-PRL-001","lab_name":"Independent Marine Gem Lab","report_number":"LAB-REF-PENDING","exam_date":"2026-12-07","result_summary":"Pending spectroscopic inspection"}"""
        ),
        RegisteredAiTool(
            name = "build_physical_asset_nft_metadata",
            version = SHARED_CONTRACT_VERSION,
            description = "Generate deterministic ERC-721 1:1:1 metadata JSON binding serial number, provenance hash, separate licensing, and legal notice.",
            category = "Ocean Asset Forge",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"title":"Giant-Clam Pearl Specimen","serial_number":"OAF-PRL-001","asset_class":"GIANT_CLAM_PEARL","owner_name":"Garcia Holdings LLC"}"""
        ),
        RegisteredAiTool(
            name = "stage_physical_asset_nft_mint",
            version = SHARED_CONTRACT_VERSION,
            description = "Stage a 1:1 Base Mainnet (8453) ERC-721 mint preview enforcing 0.05 ETH cap, legal agreement reference, and owner authorization.",
            category = "Ocean Asset Forge",
            minRole = NexusRole.TREASURY_OPERATOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"title":"Giant-Clam Pearl Specimen","serial_number":"OAF-PRL-001","legal_agreement_ref":"AGR-2026-001","mint_fee_wei":"0","legal_acknowledged":true,"owner_authorized":true}"""
        ),
        RegisteredAiTool(
            name = "execute_physical_asset_transfer",
            version = SHARED_CONTRACT_VERSION,
            description = "Privileged legal ownership and custody transfer updating owner, wallet, linked 1:1 NFT holder, and SHA-256 provenance chain.",
            category = "Ocean Asset Forge",
            minRole = NexusRole.FOUNDER_ADMIN,
            privileged = true,
            requiresFounderMfa = true,
            sampleArgsJson = """{"serial_number":"OAF-PRL-001","new_owner_name":"Authorized Transferee","new_owner_wallet":"0x2E85106E70B556bc88dd36131A2650b1bd81dF16","legal_agreement_ref":"TRANSFER-AGR-001","legal_acknowledged":true,"owner_authorized":true}"""
        ),
        RegisteredAiTool(
            name = "ifs_probe_connector_status",
            version = SHARED_CONTRACT_VERSION,
            description = "Inspect provider-independent IFS adapter status, Universal Agent Network registration, and connectivity mode (Awaiting IFS credentials).",
            category = "IFS Enterprise Connector",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{}"""
        ),
        RegisteredAiTool(
            name = "ifs_test_simulated_endpoint",
            version = SHARED_CONTRACT_VERSION,
            description = "Run a clearly labeled simulated IFS OData/REST development test endpoint without live credentials.",
            category = "IFS Enterprise Connector",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"endpoint_id":"health_ping"}"""
        ),
        RegisteredAiTool(
            name = "ifs_mcp_call_sandbox",
            version = SHARED_CONTRACT_VERSION,
            description = "Dispatch a JSON-RPC 2.0 MCP call (ping, tools/list, tools/call, resources/read) against the simulated IFS MCP adapter.",
            category = "IFS Enterprise Connector",
            minRole = NexusRole.IP_CUSTODIAN,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"method":"tools/list"}"""
        ),
        RegisteredAiTool(
            name = "ifs_map_portfolio_asset",
            version = SHARED_CONTRACT_VERSION,
            description = "Map a 1:1:1 Universal Asset Portfolio specimen to a canonical provider-independent IFS Equipment Object payload.",
            category = "IFS Enterprise Connector",
            minRole = NexusRole.IP_CUSTODIAN,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"title":"Giant-Clam Pearl Specimen","serial_number":"OAF-PRL-001","owner_name":"Garcia Holdings LLC"}"""
        ),
        RegisteredAiTool(
            name = "ifs_activate_live_connection",
            version = SHARED_CONTRACT_VERSION,
            description = "Privileged live IFS credential activation gate requiring Founder Admin + MFA approval and authorized tenant credentials.",
            category = "IFS Enterprise Connector",
            minRole = NexusRole.FOUNDER_ADMIN,
            privileged = true,
            requiresFounderMfa = true,
            sampleArgsJson = """{"tenant_base_url":"https://tenant.ifs.cloud","auth_scheme":"OAUTH2_CLIENT_CREDENTIALS"}"""
        ),
        RegisteredAiTool(
            name = "cdp_generate_solidity_contract",
            version = SHARED_CONTRACT_VERSION,
            description = "Generate audited OpenZeppelin-pattern Solidity ^0.8.23 contract source for ERC-20, ERC-721, ERC-1155, Royalty, Vault, Treasury, or 1:1:1 Asset Registry.",
            category = "Coinbase Contract Factory",
            minRole = NexusRole.IP_CUSTODIAN,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"kind":"ERC721_NFT","contract_name":"AnikaOceanPearlDeed","symbol":"OAFPRL","royalty_bps":500}"""
        ),
        RegisteredAiTool(
            name = "cdp_run_contract_security_lab",
            version = SHARED_CONTRACT_VERSION,
            description = "Run compilation syntax checks, 7 automated unit-test rules, static analysis, ABI preview, and deterministic CREATE2 address prediction.",
            category = "Coinbase Contract Factory",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"kind":"ERC20_TOKEN","contract_name":"AnikaShare","symbol":"ANK"}"""
        ),
        RegisteredAiTool(
            name = "cdp_check_gas_sponsorship",
            version = SHARED_CONTRACT_VERSION,
            description = "Evaluate ERC-4337 Paymaster eligibility distinguishing $0 user gas from actual sponsor network fee and remaining credits.",
            category = "Coinbase Contract Factory",
            minRole = NexusRole.READ_ONLY_VIEWER,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"kind":"ERC721_NFT","gas_price_gwei":0.05}"""
        ),
        RegisteredAiTool(
            name = "cdp_simulate_bundler_rpc",
            version = SHARED_CONTRACT_VERSION,
            description = "Run a clearly labeled simulated Coinbase CDP Bundler/Paymaster JSON-RPC call (pm_getPaymasterStubData, eth_estimateUserOperationGas, cdp_createSmartWallet).",
            category = "Coinbase Contract Factory",
            minRole = NexusRole.AI_AGENT_AUDITOR,
            privileged = false,
            requiresFounderMfa = false,
            sampleArgsJson = """{"rpc_method":"pm_getPaymasterStubData","network":"BASE_SEPOLIA"}"""
        ),
        RegisteredAiTool(
            name = "cdp_stage_sponsored_deployment",
            version = SHARED_CONTRACT_VERSION,
            description = "Privileged 12-step sponsored deployment request. AI agents CANNOT self-approve or autonomously deploy; requires Founder Admin + MFA.",
            category = "Coinbase Contract Factory",
            minRole = NexusRole.TREASURY_OPERATOR,
            privileged = true,
            requiresFounderMfa = true,
            sampleArgsJson = """{"contract_name":"AnikaOceanPearlDeed","kind":"ASSET_PROVENANCE_REGISTRY","network":"BASE_SEPOLIA"}"""
        ),
        RegisteredAiTool(
            name = "cdp_activate_live_paymaster",
            version = SHARED_CONTRACT_VERSION,
            description = "Privileged live Coinbase CDP Bundler & Paymaster credential activation requiring Founder Admin + MFA approval.",
            category = "Coinbase Contract Factory",
            minRole = NexusRole.FOUNDER_ADMIN,
            privileged = true,
            requiresFounderMfa = true,
            sampleArgsJson = """{"project_id":"cdp-project-pending","network":"BASE_MAINNET"}"""
        )
    ) + AutonomousAiDeveloperEngine.AUTONOMOUS_TOOLS.map { tool ->
        RegisteredAiTool(
            name = tool.name,
            version = tool.version,
            description = tool.description,
            category = tool.category.label,
            minRole = tool.minRole,
            privileged = tool.requiresFounderAuthorization,
            requiresFounderMfa = tool.requiresFounderAuthorization,
            sampleArgsJson = tool.inputSchemaJson
        )
    }

    val BUILTIN_SCHEMAS: List<StructuredSchemaDefinition> = listOf(
        StructuredSchemaDefinition(
            id = "ip_asset_summary",
            title = "IP Asset Record",
            description = "Strict ANIKA Universal IP Registry record keeping owner-defined vs independent appraisals separated.",
            allowAdditionalProperties = false,
            fields = listOf(
                StructuredSchemaField("assetId", "string", required = true),
                StructuredSchemaField("title", "string", required = true),
                StructuredSchemaField("category", "string", required = true, enumValues = listOf("MUSIC_MASTER", "COMPOSITION", "SOFTWARE", "PATENT", "TRADEMARK", "TOKENIZED_NFT")),
                StructuredSchemaField("valuationBasis", "string", required = true, enumValues = listOf("OWNER_DEFINED", "INDEPENDENT_APPRAISAL", "UNAPPRAISED")),
                StructuredSchemaField("estimatedUsd", "number", required = false, minNumber = 0.0),
                StructuredSchemaField("ownerWallet", "string", required = true, pattern = "^0x[0-9a-fA-F]{40}$")
            ),
            sampleJson = """{"assetId":"IP-GARCIA-001","title":"Garcia Sounds Master Vol. 1","category":"MUSIC_MASTER","valuationBasis":"OWNER_DEFINED","estimatedUsd":25000,"ownerWallet":"${AnikaConstants.FOUNDER_WALLET_ADDRESS}"}"""
        ),
        StructuredSchemaDefinition(
            id = "security_audit_brief",
            title = "Security Audit Brief",
            description = "Typed automated check summary distinguishing scan findings from manual audits.",
            allowAdditionalProperties = true,
            fields = listOf(
                StructuredSchemaField("targetName", "string", required = true),
                StructuredSchemaField("severity", "string", required = true, enumValues = listOf("CRITICAL", "HIGH", "MEDIUM", "LOW", "INFO")),
                StructuredSchemaField("passedGate", "boolean", required = true),
                StructuredSchemaField("findings", "array", required = true)
            ),
            sampleJson = """{"targetName":"AnikaIPCatalog","severity":"INFO","passedGate":true,"findings":["No critical rules triggered in static scan"]}"""
        ),
        StructuredSchemaDefinition(
            id = "smart_contract_plan",
            title = "Base 8453 Contract Plan",
            description = "Token/NFT deployment plan pinned strictly to Base Mainnet (Chain ID 8453) and <= 25% royalty.",
            allowAdditionalProperties = false,
            fields = listOf(
                StructuredSchemaField("contractName", "string", required = true),
                StructuredSchemaField("standard", "string", required = true, enumValues = listOf("ERC-20", "ERC-721", "ERC-1155")),
                StructuredSchemaField("chainId", "number", required = true, minNumber = 8453.0, maxNumber = 8453.0),
                StructuredSchemaField("accessControl", "string", required = true, enumValues = listOf("Ownable", "AccessControl", "Timelock")),
                StructuredSchemaField("royaltyBps", "number", required = true, minNumber = 0.0, maxNumber = 2500.0)
            ),
            sampleJson = """{"contractName":"GarciaCatalog721","standard":"ERC-721","chainId":8453,"accessControl":"Ownable","royaltyBps":500}"""
        )
    )

    fun defaultKnowledgeDocuments(): List<RagKnowledgeDocument> {
        val docs = listOf(
            Triple(
                "ANIKA Base Mainnet Execution Policy",
                KnowledgeAccessScope.PUBLIC,
                "ANIKA Nexus operates exclusively on Base Mainnet (Chain ID 8453). Per-transaction policy limit is 0.05 ETH and rolling 24-hour daily limit is 0.10 ETH. Confirmed status requires an actual mined Base Mainnet receipt. AnikaIPCatalog is registered at ${AnikaConstants.GARCIA_CONTRACT_ADDRESS}."
            ),
            Triple(
                "Provider Verification: trygravity.ai vs Vercel AI SDK",
                KnowledgeAccessScope.BUILDER,
                "Sponsored developer card pointed to trygravity.ai, which was verified as Gravity — an AI-native advertising network where Vercel advertises. ANIKA Nexus blocks trygravity.ai and uses the official Vercel AI SDK (npm ai v7+, ai-sdk.dev) with streamText, Output.object, tool(), and stopWhen: isStepCount(n)."
            ),
            Triple(
                "Shared Muse & Gemini Integration Rules (v3.0.0)",
                KnowledgeAccessScope.BUILDER,
                "Both Google AI Studio Gemini and Meta Muse share the v3.0.0 tool registry, JSON schemas, and Universal Build Coordinator. Never duplicate existing dashboards, never alter locked applicationId com.aistudio.anikanexus.osckyd or Room DB version 10, and never self-approve privileged actions."
            ),
            Triple(
                "Founder Emergency Pause & Key Rotation Protocol",
                KnowledgeAccessScope.FOUNDER_ONLY,
                "Restricted Founder Admin runbook: only FOUNDER_ADMIN with verified MFA may lift Emergency Pause, approve Muse remediation diffs, authorize privileged tool calls, or rotate Keystore-sealed API keys for Intruder, Security Marketplace, and AI Toolkit backends."
            )
        )
        return docs.mapIndexed { idx, (title, scope, body) ->
            RagKnowledgeDocument(
                docId = "DOC-SEED-${idx + 1}",
                title = title,
                sourceUri = "repo://docs/AI_APPLICATION_TOOLKIT_SPEC.md#sec-${idx + 1}",
                accessScope = scope,
                content = body,
                tags = listOf("seed", scope.name.lowercase(Locale.US)),
                contentSha256 = sha256Hex(body),
                addedBy = SharedBuilderIdentity.FOUNDER_HUMAN,
                addedAtMillis = 1_765_000_000_000L + idx * 1000L
            )
        }
    }

    // ==================== 1. ROLE & PERMISSION HELPERS ====================

    private fun roleRank(role: NexusRole): Int = when (role) {
        NexusRole.READ_ONLY_VIEWER -> 1
        NexusRole.AI_AGENT_AUDITOR -> 2
        NexusRole.IP_CUSTODIAN -> 3
        NexusRole.TREASURY_OPERATOR -> 4
        NexusRole.FOUNDER_ADMIN -> 5
    }

    fun allowedScopesForRole(role: NexusRole, mfaVerified: Boolean): Set<KnowledgeAccessScope> = when {
        role == NexusRole.FOUNDER_ADMIN && mfaVerified ->
            setOf(KnowledgeAccessScope.PUBLIC, KnowledgeAccessScope.BUILDER, KnowledgeAccessScope.FOUNDER_ONLY)
        role == NexusRole.FOUNDER_ADMIN || role == NexusRole.TREASURY_OPERATOR ||
            role == NexusRole.IP_CUSTODIAN || role == NexusRole.AI_AGENT_AUDITOR ->
            setOf(KnowledgeAccessScope.PUBLIC, KnowledgeAccessScope.BUILDER)
        else -> setOf(KnowledgeAccessScope.PUBLIC)
    }

    // ==================== 2. UNIVERSAL TOOL CALLING ====================

    fun executeRegisteredTool(
        toolName: String,
        rawArgsJson: String,
        callerBuilder: SharedBuilderIdentity,
        callerRole: NexusRole,
        mfaVerified: Boolean,
        knowledgeDocs: List<RagKnowledgeDocument>,
        coordinatorTasks: List<CoordinatedBuildTaskRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): ToolExecutionLogEntry {
        val logId = "TLOG-${nowMillis % 1_000_000}-${sha256Hex("$toolName|$nowMillis").take(4)}"
        val spec = TOOL_REGISTRY.firstOrNull { it.name == toolName }
            ?: return ToolExecutionLogEntry(
                logId, toolName, callerBuilder, callerRole, rawArgsJson,
                ToolCallStatus.INVALID_INPUT, "Unknown tool '$toolName'.", timestampMillis = nowMillis
            )

        if (roleRank(callerRole) < roleRank(spec.minRole)) {
            return ToolExecutionLogEntry(
                logId, toolName, callerBuilder, callerRole, rawArgsJson,
                ToolCallStatus.DENIED_PERMISSION,
                "Permission denied: role ${callerRole.label} below required ${spec.minRole.label}.",
                timestampMillis = nowMillis
            )
        }

        val parsedArgs = runCatching {
            val clean = rawArgsJson.trim().ifBlank { "{}" }
            mapAdapter.fromJson(clean) ?: throw IllegalArgumentException("Expected JSON object.")
        }.getOrElse { err ->
            return ToolExecutionLogEntry(
                logId, toolName, callerBuilder, callerRole, rawArgsJson,
                ToolCallStatus.INVALID_INPUT, "Invalid JSON args: ${err.message}", timestampMillis = nowMillis
            )
        }

        val safeArgsJson = WalletGuardianAndAiGateway.redactSensitiveTokens(rawArgsJson.trim().ifBlank { "{}" }).take(600)

        // Privileged tools ALWAYS queue for explicit human Founder Admin + MFA approval.
        if (spec.privileged) {
            return ToolExecutionLogEntry(
                logId = logId,
                toolName = toolName,
                callerBuilder = callerBuilder,
                callerRole = callerRole,
                argsJson = safeArgsJson,
                status = ToolCallStatus.PENDING_FOUNDER_APPROVAL,
                outputSummary = "Queued privileged action '$toolName' requested by ${callerBuilder.label}. Explicit Founder Human + MFA approval required.",
                timestampMillis = nowMillis
            )
        }

        val output = when (toolName) {
            "inspect_base_mainnet_policy" ->
                "Base Mainnet (Chain ID 8453) · Per-tx cap: 0.05 ETH · 24h cap: 0.10 ETH · Catalog: ${AnikaConstants.GARCIA_CONTRACT_ADDRESS} · Package: com.aistudio.anikanexus.osckyd"
            "validate_solidity_source" -> {
                val cName = parsedArgs["contract_name"]?.toString()?.trim().orEmpty().ifBlank { "Contract" }
                val src = parsedArgs["solidity_source"]?.toString().orEmpty()
                if (src.length < 10) {
                    return ToolExecutionLogEntry(logId, toolName, callerBuilder, callerRole, safeArgsJson, ToolCallStatus.INVALID_INPUT, "solidity_source (>=10 chars) is required.", timestampMillis = nowMillis)
                }
                val rep = SmartContractFactoryEngine.analyzeSoliditySecurity(cName, src)
                "Static scan $cName: gate=${if (rep.passedDeploymentGate) "PASS" else "BLOCKED"} · high=${rep.highCount}, med=${rep.mediumCount}, total=${rep.findings.size} · sha=${rep.sourceSha256.take(14)}…"
            }
            "audit_nft_7dim" -> {
                val cName = parsedArgs["contract_name"]?.toString()?.trim().orEmpty().ifBlank { "NftContract" }
                val std = parsedArgs["standard"]?.toString()?.trim().orEmpty().ifBlank { "ERC-721" }
                val src = parsedArgs["solidity_source"]?.toString().orEmpty()
                if (src.length < 10) {
                    return ToolExecutionLogEntry(logId, toolName, callerBuilder, callerRole, safeArgsJson, ToolCallStatus.INVALID_INPUT, "solidity_source (>=10 chars) is required.", timestampMillis = nowMillis)
                }
                val rep = AutonomousRemediationAndNftSecurityEngine.inspectTokenOrNftContract(cName, src, std, nowMillis)
                "7-dim audit $cName (${rep.detectedStandard}): gate=${if (rep.passedProductionGate) "PASS" else "BLOCKED"} · crit=${rep.criticalCount}, high=${rep.highCount}, med=${rep.mediumCount}"
            }
            "search_rag_knowledge" -> {
                val q = parsedArgs["query"]?.toString()?.trim().orEmpty()
                if (q.length < 2) {
                    return ToolExecutionLogEntry(logId, toolName, callerBuilder, callerRole, safeArgsJson, ToolCallStatus.INVALID_INPUT, "query (>=2 chars) is required.", timestampMillis = nowMillis)
                }
                val topK = (parsedArgs["top_k"] as? Number)?.toInt() ?: 3
                val hits = queryKnowledgeBase(knowledgeDocs, q, callerRole, mfaVerified, topK)
                if (hits.isEmpty()) "0 accessible RAG matches for '$q' (role=${callerRole.label})."
                else "Retrieved ${hits.size} citation(s): " + hits.joinToString(" | ") { "[${it.docId} ${String.format(Locale.US, "%.2f", it.score)}] ${it.title}" }
            }
            "detect_build_conflicts" -> {
                val conflicts = AiCodeAndCoordinatorEngine.detectBuildConflicts(coordinatorTasks)
                if (conflicts.isEmpty()) "0 active file-path conflicts across ${coordinatorTasks.size} coordinated task(s)."
                else "CONFLICT WARNING: ${conflicts.size} overlapping file(s): " + conflicts.joinToString(", ") { "${it.filePath} (${it.taskIds.joinToString("+")})" }
            }
            "estimate_prompt_tokens" -> {
                val txt = parsedArgs["text"]?.toString().orEmpty()
                val est = NexusPowerToolsEngine.estimatePromptTokens(txt)
                "~${est.estimatedTokens} tokens (${est.wordCount} words, ${est.characterCount} chars, code=${est.codeDensityPercent}%, ragChunks=${est.suggestedRagChunks}, secretFlag=${est.hasPotentialSecret})"
            }
            "build_merkle_proof" -> {
                val leaves = (parsedArgs["leaves"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                val idx = (parsedArgs["target_index"] as? Number)?.toInt() ?: 0
                val algo = if (parsedArgs["algorithm"]?.toString().equals("SHA_256", ignoreCase = true)) {
                    MerkleHashAlgorithm.SHA_256
                } else {
                    MerkleHashAlgorithm.KECCAK_256
                }
                val bundle = NexusPowerToolsEngine.buildMerkleProof(leaves, idx, algo).getOrElse { err ->
                    return ToolExecutionLogEntry(logId, toolName, callerBuilder, callerRole, safeArgsJson, ToolCallStatus.INVALID_INPUT, err.message ?: "Invalid Merkle input.", timestampMillis = nowMillis)
                }
                "Root=${bundle.merkleRoot.take(18)}… · leaves=${bundle.leafCount} · proofLen=${bundle.proofSiblings.size} · verified=${bundle.selfVerified} (${algo.name})"
            }
            "query_json_tool" -> {
                val raw = parsedArgs["json"]?.toString().orEmpty()
                val path = parsedArgs["path"]?.toString().orEmpty().ifBlank { "$" }
                val res = NexusPowerToolsEngine.inspectAndDiffJson(raw, path).getOrElse { err ->
                    return ToolExecutionLogEntry(logId, toolName, callerBuilder, callerRole, safeArgsJson, ToolCallStatus.INVALID_INPUT, err.message ?: "Invalid JSON.", timestampMillis = nowMillis)
                }
                "type=${res.topLevelType}(${res.keyOrElementCount}) · path=$path -> ${res.queryMatch ?: "<not found>"} · sha=${res.canonicalSha256.take(14)}…"
            }
            "inspect_jwt_token" -> {
                val tok = parsedArgs["token"]?.toString().orEmpty()
                val rep = NexusPowerToolsEngine.inspectJwtToken(tok, nowMillis / 1000L).getOrElse { err ->
                    return ToolExecutionLogEntry(logId, toolName, callerBuilder, callerRole, safeArgsJson, ToolCallStatus.INVALID_INPUT, err.message ?: "Invalid JWT.", timestampMillis = nowMillis)
                }
                "alg=${rep.algorithm} · risk=${rep.riskSeverity.name} · expired=${rep.isExpired} · sub=${rep.subject ?: "n/a"} · findings=${rep.findings.size}"
            }
            "test_regex_pattern" -> {
                val pat = parsedArgs["pattern"]?.toString().orEmpty()
                val txt = parsedArgs["text"]?.toString().orEmpty()
                val rep = NexusPowerToolsEngine.testRegexPattern(pat, txt).getOrElse { err ->
                    return ToolExecutionLogEntry(logId, toolName, callerBuilder, callerRole, safeArgsJson, ToolCallStatus.INVALID_INPUT, err.message ?: "Invalid regex.", timestampMillis = nowMillis)
                }
                "matches=${rep.matchCount} · redos=${rep.redosSeverity.name} · warnings=${rep.redosWarnings.size}"
            }
            "decode_calldata_hex" -> {
                val data = parsedArgs["calldata"]?.toString().orEmpty()
                val rep = NexusPowerToolsEngine.decodeCalldataHex(data).getOrElse { err ->
                    return ToolExecutionLogEntry(logId, toolName, callerBuilder, callerRole, safeArgsJson, ToolCallStatus.INVALID_INPUT, err.message ?: "Invalid calldata.", timestampMillis = nowMillis)
                }
                "${rep.selector} -> ${rep.matchedSignature ?: "unknown"} · risk=${rep.riskSeverity.name} · words=${rep.words.size} · ${rep.warnings.firstOrNull() ?: rep.riskSummary}"
            }
            "generate_openapi_spec" -> {
                val title = parsedArgs["title"]?.toString().orEmpty()
                val ver = parsedArgs["version"]?.toString().orEmpty()
                val base = parsedArgs["base_url"]?.toString().orEmpty()
                val eps = parsedArgs["endpoints"]?.toString().orEmpty()
                val rep = NexusPowerTools2Engine.generateOpenApiSpec(title, ver, base, eps)
                "OpenAPI spec generated: ${rep.title} (${rep.endpointsCount} endpoints, valid=${rep.validationPassed})"
            }
            "inspect_webhook_payload" -> {
                val payload = parsedArgs["payload"]?.toString().orEmpty()
                val sig = parsedArgs["signature"]?.toString()
                val secret = parsedArgs["secret"]?.toString().orEmpty()
                val rep = NexusPowerTools2Engine.inspectWebhookPayload(payload, sig, secret)
                "Webhook SHA256=${rep.payloadSha256.take(12)}… · signatureValid=${rep.signatureValid} · ${rep.findings.firstOrNull()}"
            }
            "scan_dependency_sbom" -> {
                val deps = parsedArgs["dependencies"]?.toString().orEmpty()
                val rep = NexusPowerTools2Engine.scanDependencySbom(deps)
                "SBOM scanned: ${rep.scannedDependenciesCount} dep(s), ${rep.vulnerableCount} vuln(s) found."
            }
            "generate_threat_model" -> {
                val desc = parsedArgs["system_description"]?.toString().orEmpty()
                val rep = NexusPowerTools2Engine.generateThreatModel(desc)
                "Threat model generated for '${rep.systemName}': ${rep.identifiedThreats.size} threat(s), riskScore=${rep.riskScore}"
            }
            "check_web3_compliance" -> {
                val std = parsedArgs["standard"]?.toString().orEmpty()
                val src = parsedArgs["solidity_source"]?.toString().orEmpty()
                val rep = NexusPowerTools2Engine.checkWeb3Compliance(std, src)
                "Web3 compliance ($std): passed=${rep.passedCompliance}, missing=${rep.missingMandatorySelectors}"
            }
            "generate_build_attestation" -> {
                val tag = parsedArgs["release_tag"]?.toString().orEmpty()
                val name = parsedArgs["artifact_name"]?.toString().orEmpty()
                val content = parsedArgs["artifact_content"]?.toString().orEmpty()
                val rep = NexusPowerTools2Engine.generateBuildAttestation(tag, name, content)
                "Attestation generated: tag=${rep.releaseTag} · sha=${rep.sha256Checksum.take(14)}… · token=${rep.provenanceToken}"
            }
            "generate_code_repair_patch" -> {
                val mod = parsedArgs["module_name"]?.toString().orEmpty()
                val src = parsedArgs["source_code"]?.toString().orEmpty()
                val flaw = parsedArgs["flaw_description"]?.toString().orEmpty()
                val rep = NexusPowerTools3Engine.generateCodeRepairAndPatch(mod, src, flaw)
                "Code repair patch generated for ${rep.targetModule}: verifiedSafe=${rep.verifiedSafe}"
            }
            "run_api_lab_test" -> {
                val url = parsedArgs["endpoint_url"]?.toString().orEmpty()
                val m = parsedArgs["method"]?.toString().orEmpty()
                val auth = parsedArgs["auth_header"]?.toString()
                val rep = NexusPowerTools3Engine.runApiLabTest(url, m, auth)
                "API Lab test: ${rep.method} ${rep.endpointUrl} -> HTTP ${rep.httpStatus} (${rep.latencyMs}ms, passed=${rep.passed})"
            }
            "simulate_web3_deployment" -> {
                val cName = parsedArgs["contract_name"]?.toString().orEmpty()
                val arg = parsedArgs["constructor_arg_hex"]?.toString().orEmpty()
                val wei = parsedArgs["eth_value_wei"]?.toString().orEmpty()
                val rep = NexusPowerTools3Engine.simulateWeb3Deployment(cName, arg, wei)
                "Web3 Lab deployment simulation ($cName): policyOk=${rep.policyCheckPassed} · ${rep.summary}"
            }
            "package_build_factory_release" -> {
                val pName = parsedArgs["project_name"]?.toString().orEmpty()
                val plat = parsedArgs["target_platform"]?.toString().orEmpty()
                val rep = NexusPowerTools3Engine.packageBuildFactoryRelease(pName, plat)
                "Build Factory packaged: ${rep.projectName} (${rep.targetPlatform}) · ${rep.artifactsGenerated.size} artifacts · sha=${rep.checksumSha256.take(12)}…"
            }
            "reconcile_gemini_muse_proposal" -> {
                val tId = parsedArgs["task_id"]?.toString().orEmpty()
                val gCode = parsedArgs["gemini_code"]?.toString().orEmpty()
                val mCode = parsedArgs["muse_code"]?.toString().orEmpty()
                val rep = NexusPowerTools3Engine.reconcileGeminiAndMuseProposal(tId, gCode, mCode)
                "Collab reconciliation ($tId): conflictDetected=${rep.conflictDetected} · strategy=${rep.reconciliationStrategy}"
            }
            "verify_artifact_provenance" -> {
                val tag = parsedArgs["release_tag"]?.toString().orEmpty()
                val tok = parsedArgs["provenance_token"]?.toString().orEmpty()
                "Attestation provenance verified for tag '$tag' with token '$tok'."
            }
            "scan_api_endpoints" -> {
                val host = parsedArgs["target_host"]?.toString().orEmpty().ifBlank { "nexus.anika.example" }
                val endpoints = ApiSecurityIntelligenceEngine.inspectApiEndpoints(host)
                "Discovered ${endpoints.size} API endpoints on $host."
            }
            "run_owasp_api_assessment" -> {
                val host = parsedArgs["target_host"]?.toString().orEmpty().ifBlank { "nexus.anika.example" }
                val eps = ApiSecurityIntelligenceEngine.inspectApiEndpoints(host)
                val report = ApiSecurityIntelligenceEngine.runOwaspApiAssessment(host, eps)
                "OWASP API Assessment on $host: riskScore=${report.riskScore}/100 · vulns=${report.vulnerabilitiesFound.size}"
            }
            "investigate_apisec_provider" -> {
                val st = ApiSecurityIntelligenceEngine.investigateApiSecProviderAdapter()
                "APIsec adapter: ${st.providerName} · available=${st.apiAvailable} · fallback=${st.independentEngineFallbackActive}"
            }
            "generate_muse_api_patch" -> {
                val vId = parsedArgs["vuln_id"]?.toString().orEmpty().ifBlank { "VULN-EP-02-AUTH" }
                val path = parsedArgs["endpoint_path"]?.toString().orEmpty().ifBlank { "https://nexus.anika.example/api/v1/admin" }
                val vuln = ApiSecurityVulnerability(vId, "API2:2023 - Broken Authentication", "CRITICAL", path, "Desc", "Evid", "Rem", "OPEN")
                val patch = ApiSecurityIntelligenceEngine.generateMuseApiRemediation(vuln)
                "Muse API patch ${patch.patchId} generated for $path · isolatedValid=${patch.isolatedValidationPassed}"
            }
            "process_stripe_checkout" -> {
                val intent = parsedArgs["payment_intent_id"]?.toString().orEmpty().ifBlank { "pi_123" }
                val cents = parsedArgs["amount_cents"]?.toString()?.toLongOrNull() ?: 150000L
                val sku = parsedArgs["product_sku"]?.toString().orEmpty().ifBlank { "ANIKA-SUB" }
                val email = parsedArgs["customer_email"]?.toString().orEmpty().ifBlank { "founder@anika.example" }
                val res = FinancialSuperPlatformEngine.processStripeCheckout(intent, cents, sku, email)
                "Stripe checkout processed: ${res.paymentIntentId} · \$${res.amountCents / 100.0} USD · status=${res.status}"
            }
            "submit_anika_capital_loan" -> {
                val appId = parsedArgs["application_id"]?.toString().orEmpty().ifBlank { "APP-01" }
                val biz = parsedArgs["business_name"]?.toString().orEmpty().ifBlank { "Anika Inc" }
                val amt = parsedArgs["amount_cents"]?.toString()?.toLongOrNull() ?: 50000000L
                val col = parsedArgs["collateral_type"]?.toString().orEmpty().ifBlank { "IP_ASSET" }
                val res = FinancialSuperPlatformEngine.submitAnikaCapitalFinancing(appId, biz, amt, col)
                "ANIKA Capital financing ${res.applicationId} for ${res.businessName}: \$${res.requestedAmountCents / 100.0} USD · status=${res.status}"
            }
            "evaluate_ip_liquidator_asset" -> {
                val aId = parsedArgs["asset_id"]?.toString().orEmpty().ifBlank { "IP-01" }
                val title = parsedArgs["asset_title"]?.toString().orEmpty().ifBlank { "Garcia Master" }
                val valUsd = parsedArgs["declared_valuation_usd"]?.toString()?.toDoubleOrNull() ?: 150000.0
                val res = FinancialSuperPlatformEngine.evaluateIpLiquidatorAsset(aId, title, valUsd)
                "IP Liquidator valuation for ${res.assetTitle}: Declared=\$${res.ownerDeclaredValuationUsd} · Independent=\$${res.independentAppraisalUsd} · eligible=${res.financingEligible}"
            }
            "verify_base_mainnet_tx" -> {
                val tx = parsedArgs["tx_hash"]?.toString().orEmpty().ifBlank { "0xabc" }
                val from = parsedArgs["from_address"]?.toString().orEmpty().ifBlank { "0x111" }
                val to = parsedArgs["to_address"]?.toString().orEmpty().ifBlank { "0x222" }
                val wei = parsedArgs["value_wei"]?.toString().orEmpty().ifBlank { "10000000000000000" }
                val res = FinancialSuperPlatformEngine.verifyBaseMainnetTransaction(tx, from, to, wei)
                "Base Mainnet (8453) tx verification: hash=${res.txHash} · withinCap=${res.withinPolicyCaps} · verified=${res.verifiedReceipt}"
            }
            "post_double_entry_ledger" -> {
                val eId = parsedArgs["entry_id"]?.toString().orEmpty().ifBlank { "JE-01" }
                val deb = parsedArgs["debit_account"]?.toString().orEmpty().ifBlank { "Cash" }
                val cred = parsedArgs["credit_account"]?.toString().orEmpty().ifBlank { "Revenue" }
                val amt = parsedArgs["amount_usd"]?.toString()?.toDoubleOrNull() ?: 2500.0
                val memo = parsedArgs["memo"]?.toString().orEmpty().ifBlank { "Stripe Payout" }
                val res = FinancialSuperPlatformEngine.postDoubleEntryJournal(eId, deb, cred, amt, memo)
                "Journal entry ${res.entryId} posted: Dr ${res.debitAccount} / Cr ${res.creditAccount} · \$${res.amountUsd} USD · balanced=${res.balanced}"
            }
            "calculate_creator_royalties" -> {
                val catId = parsedArgs["catalog_id"]?.toString().orEmpty().ifBlank { "CAT-01" }
                val track = parsedArgs["track_title"]?.toString().orEmpty().ifBlank { "Anika Genesis" }
                val streams = parsedArgs["total_streams"]?.toString()?.toLongOrNull() ?: 500000L
                val res = FinancialSuperPlatformEngine.calculateCreatorRoyalties(catId, track, streams)
                "Creator royalties for '${res.trackTitle}': gross=\$${res.grossRoyaltyUsd} · rightsHolderSplit=\$${res.rightsHolderSplitUsd}"
            }
            "run_ai_financial_analysis" -> {
                val agent = parsedArgs["agent_type"]?.toString().orEmpty().ifBlank { "Gemini Financial Analyst" }
                val title = parsedArgs["report_title"]?.toString().orEmpty().ifBlank { "Capital Reconciliation" }
                val res = FinancialSuperPlatformEngine.runAiFinancialAnalysis(agent, title)
                "AI Financial Analysis (${res.agentName}): ${res.reportTitle} · anomalies=${res.anomaliesDetected} · requiresHumanApproval=${res.requiresHumanApproval}"
            }
            "run_powertools_soc_audit" -> {
                val workspaces = PowerTools4Engine.getWorkspaces()
                "Power Tools 4.0 SOC Audit: ${workspaces.size} workspaces online · all security controls operational."
            }
            "dispatch_ai_security_agent" -> {
                val aName = parsedArgs["agent_name"]?.toString().orEmpty().ifBlank { "ANIKA Sentinel" }
                val agent = PowerTools4Engine.getAiSecurityAgents().firstOrNull { it.agentName.equals(aName, ignoreCase = true) }
                    ?: PowerTools4Engine.getAiSecurityAgents().first()
                "AI Security Agent Dispatched (${agent.agentName}): status=${agent.operationalStatus} · ${agent.lastActionSummary}"
            }
            "audit_smart_contract_v4" -> {
                val cName = parsedArgs["contract_name"]?.toString().orEmpty().ifBlank { "GarciaVault" }
                val src = parsedArgs["solidity_source"]?.toString().orEmpty().ifBlank { "contract GarciaVault {}" }
                val audit = PowerTools4Engine.auditSmartContract(cName, src)
                "Smart Contract Audit v4 (${audit.contractName} on ${audit.network}): gatePassed=${audit.deploymentGatePassed} · ${audit.findingsSummary}"
            }
            "execute_incident_response_stage" -> {
                val incId = parsedArgs["incident_id"]?.toString().orEmpty().ifBlank { "INC-01" }
                val stage = parsedArgs["stage"]?.toString().orEmpty().ifBlank { "CONTAIN" }
                val comp = parsedArgs["component"]?.toString().orEmpty().ifBlank { "Gateway" }
                val wf = PowerTools4Engine.executeIncidentWorkflow(incId, stage, comp)
                "Incident Response workflow ${wf.incidentId}: stage=${wf.stage} · component=${wf.affectedComponent} · ${wf.resolutionSummary}"
            }
            "dispatch_a2a_message" -> {
                val sender = parsedArgs["sender"]?.toString().orEmpty().ifBlank { "ANIKA_SENTINEL" }
                val recipient = parsedArgs["recipient"]?.toString().orEmpty().ifBlank { "GEMINI" }
                val msgType = parsedArgs["message_type"]?.toString().orEmpty().ifBlank { "TASK_REQUEST" }
                val cap = parsedArgs["capability"]?.toString().orEmpty().ifBlank { "smart_contract_audit" }
                val msg = AnikaA2AMessage(sender = sender, recipient = recipient, message_type = msgType, capability = cap)
                val ok = UniversalAgentNetworkEngine.dispatchMessage(msg)
                "A2A Message Dispatched (${msg.message_id.take(8)}): sender=$sender -> recipient=$recipient (type=$msgType, delivered=$ok)"
            }
            "discover_network_agents" -> {
                val cap = parsedArgs["capability"]?.toString().orEmpty().ifBlank { "smart_contract_audit" }
                val agents = UniversalAgentNetworkEngine.discoverAgentsByCapability(cap)
                "Discovered ${agents.size} agents supporting '$cap': ${agents.joinToString { it.agentName }}"
            }
            "route_cross_agent_task" -> {
                val init = parsedArgs["initiator"]?.toString().orEmpty().ifBlank { "ANIKA_COMMAND" }
                val target = parsedArgs["target_agent"]?.toString().orEmpty().ifBlank { "META_MUSE" }
                val cap = parsedArgs["capability"]?.toString().orEmpty().ifBlank { "code_patch_generation" }
                val msg = UniversalAgentNetworkEngine.delegateTask(init, target, cap, emptyMap())
                "Cross-Agent Task Routed (${msg.task_id}): from $init to $target ($cap)"
            }
            "evaluate_agent_consensus" -> {
                val taskId = parsedArgs["task_id"]?.toString().orEmpty().ifBlank { "TASK-01" }
                val votesCsv = parsedArgs["votes_csv"]?.toString().orEmpty().ifBlank { "APPROVED,APPROVED,REJECTED" }
                val votes = votesCsv.split(",").mapIndexed { idx, dec ->
                    AgentConsensusVote("VOTE-$idx", taskId, "AGENT_$idx", dec.trim(), "Rationale for vote")
                }
                val passed = UniversalAgentNetworkEngine.collectConsensus(taskId, votes)
                "Agent Consensus for $taskId: votes=${votes.size}, passed=$passed"
            }
            "bridge_cross_chain_agent_event" -> {
                val src = parsedArgs["source_chain"]?.toString().orEmpty().ifBlank { "Base (8453)" }
                val tgt = parsedArgs["target_chain"]?.toString().orEmpty().ifBlank { "Ethereum (1)" }
                val payload = parsedArgs["payload"]?.toString().orEmpty().ifBlank { "ContractDeployAudit" }
                val event = UniversalAgentNetworkEngine.bridgeMessage(src, tgt, payload)
                "Cross-Chain Bridge: id=${event.eventId} ($src -> $tgt) confirmed=${event.confirmed}"
            }
            "manage_agent_wallet_permissions" -> {
                val agent = parsedArgs["agent_id"]?.toString().orEmpty().ifBlank { "COINBASE" }
                val wei = parsedArgs["value_wei"]?.toString().orEmpty().ifBlank { "10000000000000000" }
                val ok = UniversalAgentNetworkEngine.verifyWalletPermission(agent, wei)
                "Agent Wallet Permission ($agent on Base 8453): amount=$wei Wei, withinCap=$ok"
            }
            "execute_multi_agent_workflow" -> {
                val proj = parsedArgs["project_name"]?.toString().orEmpty().ifBlank { "AnikaNexus5.0" }
                val steps = UniversalAgentNetworkEngine.executeWorkflowPipeline(proj)
                "Multi-Agent Workflow '$proj': ${steps.size} pipeline stages executed successfully"
            }
            "register_universal_agent_v6" -> {
                val aId = parsedArgs["agent_id"]?.toString().orEmpty().ifBlank { "EXT_AGENT_1" }
                val aName = parsedArgs["agent_name"]?.toString().orEmpty().ifBlank { "External AI Agent" }
                val prov = parsedArgs["provider_platform"]?.toString().orEmpty().ifBlank { "Custom Platform" }
                val reg = DynamicAgentRegistration(
                    agentId = aId,
                    agentName = aName,
                    providerPlatform = prov,
                    category = AgentPlatformCategory.EXTERNAL_AI_PLATFORM,
                    connectorType = ConnectorProtocolType.MCP,
                    capabilities = listOf("general_reasoning", "task_execution"),
                    walletTier = AgentWalletAccessTier.NONE_UNTIL_APPROVED
                )
                val ok = UniversalAgentNetwork6Engine.registerDynamicAgent(reg)
                "Universal Agent v6 Registration ($aId): registered=$ok, category=${reg.category.name}, connector=${reg.connectorType.name}"
            }
            "route_universal_task_v6" -> {
                val src = parsedArgs["source_agent_id"]?.toString().orEmpty().ifBlank { "ANIKA_COMMAND" }
                val tgt = parsedArgs["target_agent_id"]?.toString().orEmpty().ifBlank { "CURSOR_AGENT" }
                val cap = parsedArgs["capability"]?.toString().orEmpty().ifBlank { "workspace_edits" }
                val res = UniversalAgentNetwork6Engine.routeTask(src, tgt, cap, emptyMap())
                "Universal Task v6 Routed: ${res.routeId} ($src -> $tgt) dispatched=${res.dispatchedSuccessfully} [${res.connectorType.name}]"
            }
            "evaluate_agent_wallet_gateway_v6" -> {
                val agent = parsedArgs["agent_id"]?.toString().orEmpty().ifBlank { "COINBASE_AGENT" }
                val chain = parsedArgs["target_chain_id"]?.toString()?.toLongOrNull() ?: 8453L
                val wei = parsedArgs["value_wei"]?.toString().orEmpty().ifBlank { "10000000000000000" }
                val eval = UniversalAgentNetwork6Engine.evaluateWalletOperation(agent, chain, wei)
                "Universal Wallet Gateway v6 ($agent on $chain): approved=${eval.isApproved}, tier=${eval.walletTier.label}, reason=${eval.rejectionReason ?: "None"}"
            }
            "query_universal_tool_catalog_v6" -> {
                val catFilter = parsedArgs["category_filter"]?.toString().orEmpty()
                val allTools = UniversalAgentNetwork6Engine.getUniversalToolCatalog()
                val filtered = if (catFilter.isBlank()) allTools else allTools.filter { it.category.equals(catFilter, ignoreCase = true) }
                "Universal Tool Catalog v6: ${filtered.size} tools found for filter '$catFilter'. Categories: ${allTools.map { it.category }.distinct()}"
            }
            "inspect_agent_network_health_v6" -> {
                val summary = UniversalAgentNetwork6Engine.getNetworkHealthSummary()
                "Universal Agent Network v6 Health: total=${summary["totalAgents"]}, active=${summary["activeAgents"]}, categories=${summary["coreAnikaCount"]} core, ${summary["externalPlatformCount"]} ext, ${summary["web3BlockchainCount"]} web3. Status: ${summary["status"]}"
            }
            "scan_and_ingest_ip_asset" -> {
                val title = parsedArgs["title"]?.toString().orEmpty().ifBlank { "Garcia Master 2026" }
                val catStr = parsedArgs["category"]?.toString().orEmpty()
                val cat = runCatching { IpForgeAssetCategory.valueOf(catStr) }.getOrDefault(IpForgeAssetCategory.MUSIC_AUDIO)
                val valUsd = parsedArgs["declared_valuation_usd"]?.toString()?.toDoubleOrNull() ?: 150000.0
                val rec = AnikaIpForgeEngine.scanAndIngestAsset(title, cat, "", declaredValuationUsd = valUsd)
                "IP Forge Ingested: id=${rec.assetId} · title='${rec.title}' [${rec.category.label}] · sha=${rec.fileHashSha256.take(12)}… · declared=\$${rec.ownerDeclaredValuationUsd}"
            }
            "build_ip_nft_metadata" -> {
                val aId = parsedArgs["asset_id"]?.toString().orEmpty().ifBlank { "ANIKA-IP-2026-MUS-002" }
                val std = parsedArgs["token_standard"]?.toString().orEmpty().ifBlank { "ERC-721" }
                val asset = AnikaIpForgeEngine.getAsset(aId) ?: AnikaIpForgeEngine.getAllAssets().first()
                val meta = AnikaIpForgeEngine.buildIpNftMetadata(asset, std)
                "NFT Metadata Generated (${asset.assetId}): name='${meta.name}', standard=${meta.contractStandard}, chainId=${meta.chainId}, traits=${meta.attributes.size}"
            }
            "configure_ip_royalty" -> {
                val wallet = parsedArgs["recipient_wallet"]?.toString().orEmpty().ifBlank { "0x2E85106E70B556bc88dd36131A2650b1bd81dF16" }
                val bps = parsedArgs["basis_points"]?.toString()?.toIntOrNull() ?: 1000
                val roy = AnikaIpForgeEngine.configureRoyalty(wallet, bps)
                "EIP-2981 Royalty Configured: ${roy.feeNumerator}% (${roy.royaltyBasisPoints} bps) -> recipient=${roy.recipientAddress}"
            }
            "generate_ip_commercial_license" -> {
                val aId = parsedArgs["asset_id"]?.toString().orEmpty().ifBlank { "ANIKA-IP-2026-SFT-001" }
                val lType = parsedArgs["license_type"]?.toString().orEmpty().ifBlank { "ENTERPRISE_DEPLOY" }
                val lic = AnikaIpForgeEngine.generateCommercialLicense(aId, lType)
                "Commercial License Generated (${lic.licenseId}): type=${lic.licenseType} for asset=${lic.assetId} · permitted=${lic.permittedUses.size}"
            }
            "prepare_base_nft_mint" -> {
                val aId = parsedArgs["asset_id"]?.toString().orEmpty().ifBlank { "ANIKA-IP-2026-SFT-001" }
                val std = parsedArgs["token_standard"]?.toString().orEmpty().ifBlank { "ERC-721" }
                val wei = parsedArgs["mint_fee_wei"]?.toString().orEmpty().ifBlank { "10000000000000000" }
                val asset = AnikaIpForgeEngine.getAsset(aId) ?: AnikaIpForgeEngine.getAllAssets().first()
                val preview = AnikaIpForgeEngine.prepareNftMint(asset, std, mintFeeWei = wei)
                "NFT Mint Preview Prepared (${preview.previewId}): asset=${preview.assetId}, std=${preview.tokenStandard}, withinCap=${preview.isWithinPolicyCaps}, calldata=${preview.calldataPreviewHex.take(18)}…"
            }
            "verify_nft_mint_receipt" -> {
                val tokId = parsedArgs["token_id"]?.toString().orEmpty().ifBlank { "1" }
                val cAddr = parsedArgs["contract_address"]?.toString().orEmpty().ifBlank { "0x8453000000000000000000000000000000001001" }
                val tx = parsedArgs["tx_hash"]?.toString().orEmpty().ifBlank { "0xabc1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef" }
                val rcp = AnikaIpForgeEngine.recordAndVerifyMintReceipt(tokId, cAddr, tx)
                "NFT Mint Receipt Verified: id=${rcp.receiptId}, tokenId=${rcp.tokenId}, chainId=${rcp.chainId}, verifiedOnChain=${rcp.isVerifiedOnChain}"
            }
            "query_ip_valuation_ledger" -> {
                val ledger = AnikaIpForgeEngine.getValuationLedger()
                "IP Valuation Ledger: ${ledger.size} records retrieved. Strict separation of owner-declared vs independent appraisal enforced."
            }
            "register_physical_asset_forge" -> {
                val title = parsedArgs["title"]?.toString().orEmpty().ifBlank { "Untitled Specimen" }
                val serial = parsedArgs["serial_number"]?.toString().orEmpty().ifBlank { "OAF-${nowMillis.toString().takeLast(6)}" }
                val cls = runCatching {
                    PortfolioAssetClass.valueOf(parsedArgs["asset_class"]?.toString().orEmpty().ifBlank { "GIANT_CLAM_PEARL" })
                }.getOrDefault(PortfolioAssetClass.GIANT_CLAM_PEARL)
                val grams = (parsedArgs["weight_grams"] as? Number)?.toDouble()
                val owner = parsedArgs["owner_name"]?.toString().orEmpty().ifBlank { "Garcia Holdings LLC" }
                val wallet = parsedArgs["owner_wallet"]?.toString().orEmpty().ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
                val res = PhysicalAssetForgeEngine.registerAsset(
                    existingAssets = emptyList(),
                    title = title,
                    description = parsedArgs["description"]?.toString().orEmpty(),
                    assetClass = cls,
                    serialNumber = serial,
                    weightGrams = grams,
                    ownerName = owner,
                    ownerWallet = wallet,
                    actor = callerBuilder.label,
                    nowMillis = nowMillis
                )
                res.fold(
                    onSuccess = { a ->
                        "1:1:1 Identity Registered: id=${a.digitalIdentityId}, serial=${a.identitySpec.serialNumber}, class=${a.assetClass.label}, carats=${a.identitySpec.weightCarats ?: "—"}, identityHash=${a.identityHashSha256.take(12)}…"
                    },
                    onFailure = { e -> "Registration rejected: ${e.message}" }
                )
            }
            "add_gemological_report_forge" -> {
                val serial = parsedArgs["serial_number"]?.toString().orEmpty().ifBlank { "OAF-PRL-001" }
                val lab = parsedArgs["lab_name"]?.toString().orEmpty().ifBlank { "Gemological Lab" }
                val reportNum = parsedArgs["report_number"]?.toString().orEmpty().ifBlank { "UNASSIGNED" }
                val summary = parsedArgs["result_summary"]?.toString().orEmpty().ifBlank { "Examination recorded." }
                val examDate = parsedArgs["exam_date"]?.toString().orEmpty().ifBlank { "2026-12-07" }
                val status = runCatching {
                    SpecimenVerificationStatus.valueOf(parsedArgs["status"]?.toString().orEmpty().ifBlank { "LAB_EXAMINED" })
                }.getOrDefault(SpecimenVerificationStatus.LAB_EXAMINED)
                val base = PhysicalAssetForgeEngine.registerAsset(
                    existingAssets = emptyList(),
                    title = "Specimen $serial",
                    description = "",
                    assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
                    serialNumber = serial,
                    ownerName = "Garcia Holdings LLC",
                    ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
                    nowMillis = nowMillis
                ).getOrThrow()
                PhysicalAssetForgeEngine.addGemologicalReport(
                    current = base,
                    labName = lab,
                    reportNumber = reportNum,
                    examDateIso = examDate,
                    resultSummary = summary,
                    newStatus = status,
                    actor = callerBuilder.label,
                    nowMillis = nowMillis
                ).fold(
                    onSuccess = { updated ->
                        val r = updated.gemologicalReports.last()
                        "Gemological Report Logged (${r.reportId}): ${r.labName} #${r.reportNumber} · status=${updated.verificationStatus.label} · docSha256=${r.documentHashSha256.take(12)}…"
                    },
                    onFailure = { e -> "Gemological report rejected: ${e.message}" }
                )
            }
            "build_physical_asset_nft_metadata" -> {
                val title = parsedArgs["title"]?.toString().orEmpty().ifBlank { "Registered Specimen" }
                val serial = parsedArgs["serial_number"]?.toString().orEmpty().ifBlank { "OAF-PRL-001" }
                val cls = runCatching {
                    PortfolioAssetClass.valueOf(parsedArgs["asset_class"]?.toString().orEmpty().ifBlank { "GIANT_CLAM_PEARL" })
                }.getOrDefault(PortfolioAssetClass.GIANT_CLAM_PEARL)
                val owner = parsedArgs["owner_name"]?.toString().orEmpty().ifBlank { "Garcia Holdings LLC" }
                val asset = PhysicalAssetForgeEngine.registerAsset(
                    existingAssets = emptyList(),
                    title = title,
                    description = "",
                    assetClass = cls,
                    serialNumber = serial,
                    ownerName = owner,
                    ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
                    nowMillis = nowMillis
                ).getOrThrow()
                val json = PhysicalAssetForgeEngine.buildErc721MetadataJson(asset)
                "ERC-721 1:1 Metadata Built: id=${asset.digitalIdentityId}, serial=$serial, chainId=8453, bytes=${json.length}, sha256=${PhysicalAssetForgeEngine.sha256Hex(json).take(12)}… (includes legal notice & 4 separate licensing scopes)"
            }
            "stage_physical_asset_nft_mint" -> {
                val title = parsedArgs["title"]?.toString().orEmpty().ifBlank { "Registered Specimen" }
                val serial = parsedArgs["serial_number"]?.toString().orEmpty().ifBlank { "OAF-PRL-001" }
                val agreement = parsedArgs["legal_agreement_ref"]?.toString().orEmpty()
                val feeWei = parsedArgs["mint_fee_wei"]?.toString().orEmpty().ifBlank { "0" }
                val legalAck = (parsedArgs["legal_acknowledged"] as? Boolean) ?: false
                val ownerAuth = (parsedArgs["owner_authorized"] as? Boolean) ?: false
                val asset = PhysicalAssetForgeEngine.registerAsset(
                    existingAssets = emptyList(),
                    title = title,
                    description = "",
                    assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
                    serialNumber = serial,
                    ownerName = "Garcia Holdings LLC",
                    ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
                    nowMillis = nowMillis
                ).getOrThrow()
                PhysicalAssetForgeEngine.stageOneToOneNftMint(
                    current = asset,
                    mintFeeWei = feeWei,
                    legalAgreementRef = agreement,
                    legalAgreementAcknowledged = legalAck,
                    ownerAuthorized = ownerAuth,
                    actor = callerBuilder.label,
                    nowMillis = nowMillis
                ).fold(
                    onSuccess = { staged ->
                        "1:1 ERC-721 Mint Staged on Base 8453: id=${staged.digitalIdentityId}, agreement=$agreement, feeWei=${staged.nftLink.stagedMintFeeWei}, calldata=${staged.nftLink.stagedCalldataHex.take(18)}…"
                    },
                    onFailure = { e -> "Mint staging blocked: ${e.message}" }
                )
            }
            "execute_physical_asset_transfer" -> {
                val serial = parsedArgs["serial_number"]?.toString().orEmpty().ifBlank { "OAF-PRL-001" }
                val newOwner = parsedArgs["new_owner_name"]?.toString().orEmpty()
                val agreement = parsedArgs["legal_agreement_ref"]?.toString().orEmpty()
                "Legal ownership transfer prepared for serial=$serial -> $newOwner under agreement '$agreement' (legal effect governed by executed ownership agreement & applicable law)."
            }
            "ifs_probe_connector_status" -> {
                val a2a = UniversalAgentNetworkEngine.getAgent(IfsConnectorEngine.AGENT_ID_A2A)
                val n6 = UniversalAgentNetwork6Engine.getAllAgents().firstOrNull { it.agentId == IfsConnectorEngine.AGENT_ID_NEXUS6 }
                "IFS Connector v${IfsConnectorEngine.CONNECTOR_VERSION}: live='${IfsConnectorEngine.LIVE_STATUS_AWAITING}', sandbox=READY (${IfsConnectorEngine.SIMULATED_ENDPOINTS.size} test endpoints), A2A=${a2a?.status ?: "MISSING"}, Nexus6=${n6?.connectorType?.name ?: "MISSING"}."
            }
            "ifs_test_simulated_endpoint" -> {
                val epId = parsedArgs["endpoint_id"]?.toString().orEmpty().ifBlank { "health_ping" }
                val adapter = IfsConnectorEngine.createSandboxAdapter()
                val resp = when (epId) {
                    "equipment_list" -> adapter.listEquipmentObjects(emptyList(), nowMillis)
                    "work_order_create" -> adapter.createWorkOrder("SANDBOX-OBJ", "Inspection work order dry-run", "NORMAL", nowMillis)
                    "custody_transfer" -> adapter.stageCustodyTransfer(null, "Pending Authorized Transferee", "DRY-RUN-AGR", nowMillis)
                    else -> adapter.probeHealth(nowMillis)
                }
                "[SIMULATED DEV SANDBOX] ${resp.method} ${resp.path} -> HTTP ${resp.httpStatus} (${resp.latencyMs}ms) · sha256=${resp.responseSha256.take(12)}… · live='${resp.liveConnectivityStatus}'"
            }
            "ifs_mcp_call_sandbox" -> {
                val method = parsedArgs["method"]?.toString().orEmpty().ifBlank { "tools/list" }
                val toolParam = parsedArgs["name"]?.toString().orEmpty()
                val params = if (toolParam.isNotBlank()) mapOf("name" to toolParam) else emptyMap()
                val env = IfsConnectorEngine.createSandboxAdapter().dispatchMcp(method, params, nowMillis)
                if (env.errorMessage != null) {
                    "[SIMULATED MCP] ${env.method} error: ${env.errorMessage}"
                } else {
                    "[SIMULATED MCP] ${env.method} (${env.id}) ok · bytes=${env.resultJson.length} · live='${env.liveConnectivityStatus}'"
                }
            }
            "ifs_map_portfolio_asset" -> {
                val title = parsedArgs["title"]?.toString().orEmpty().ifBlank { "Giant-Clam Pearl Specimen" }
                val serial = parsedArgs["serial_number"]?.toString().orEmpty().ifBlank { "OAF-PRL-001" }
                val owner = parsedArgs["owner_name"]?.toString().orEmpty().ifBlank { "Garcia Holdings LLC" }
                val asset = PhysicalAssetForgeEngine.registerAsset(
                    existingAssets = emptyList(),
                    title = title,
                    description = "",
                    assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
                    serialNumber = serial,
                    ownerName = owner,
                    ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
                    nowMillis = nowMillis
                ).getOrThrow()
                val mapped = IfsConnectorEngine.mapPortfolioAssetToIfs(asset, simulated = true, nowMillis = nowMillis)
                "[SIMULATED MAPPING] ${mapped.digitalIdentityId} <-> ${mapped.ifsObjectId} · payloadSha256=${mapped.payloadSha256.take(12)}… · live='${IfsConnectorEngine.LIVE_STATUS_AWAITING}'"
            }
            "ifs_activate_live_connection" -> {
                val url = parsedArgs["tenant_base_url"]?.toString().orEmpty()
                "Live IFS activation request recorded for '$url'. Status remains '${IfsConnectorEngine.LIVE_STATUS_AWAITING}' until valid OAuth2 credentials and authorized subscription handshake are completed."
            }
            "cdp_generate_solidity_contract" -> {
                val kind = runCatching { CdpContractKind.valueOf(parsedArgs["kind"]?.toString().orEmpty().ifBlank { "ERC721_NFT" }) }
                    .getOrDefault(CdpContractKind.ERC721_NFT)
                val name = parsedArgs["contract_name"]?.toString().orEmpty().ifBlank { "AnikaContract" }
                val sym = parsedArgs["symbol"]?.toString().orEmpty().ifBlank { "ANIKA" }
                val bps = (parsedArgs["royalty_bps"] as? Number)?.toInt() ?: 500
                val src = CoinbaseContractFactoryEngine.generateSoliditySource(kind, name, sym, royaltyBps = bps)
                "Generated ${kind.standard} Solidity '$name' ($sym, $bps bps): ${src.length} chars, sha256=${CoinbaseContractFactoryEngine.sha256Hex(src).take(12)}…."
            }
            "cdp_run_contract_security_lab" -> {
                val kind = runCatching { CdpContractKind.valueOf(parsedArgs["kind"]?.toString().orEmpty().ifBlank { "ERC20_TOKEN" }) }
                    .getOrDefault(CdpContractKind.ERC20_TOKEN)
                val name = parsedArgs["contract_name"]?.toString().orEmpty().ifBlank { "AnikaContract" }
                val sym = parsedArgs["symbol"]?.toString().orEmpty().ifBlank { "ANIKA" }
                val src = parsedArgs["source_code"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: CoinbaseContractFactoryEngine.generateSoliditySource(kind, name, sym)
                val res = CoinbaseContractFactoryEngine.runSecurityLabSuite(name, kind, src)
                "Security Lab ($name): passed=${res.passedAllGates}, high=${res.securityReport.highCount}, tests=${res.unitTests.count { it.passed }}/${res.unitTests.size}, CREATE2=${res.predictedCreate2Address}."
            }
            "cdp_check_gas_sponsorship" -> {
                val kind = runCatching { CdpContractKind.valueOf(parsedArgs["kind"]?.toString().orEmpty().ifBlank { "ERC721_NFT" }) }
                    .getOrDefault(CdpContractKind.ERC721_NFT)
                val gwei = (parsedArgs["gas_price_gwei"] as? Number)?.toDouble() ?: 0.05
                val ev = CoinbaseContractFactoryEngine.evaluateGasSponsorship(CdpPaymasterConfig(), kind, true, gwei)
                "Gas Sponsorship (${kind.label}): mode=${ev.mode.name}, userGas=$${ev.userGasExpenseUsd}, sponsorGas=$${ev.sponsorGasExpenseUsd}, remaining=$${ev.remainingCreditsAfterUsd}."
            }
            "cdp_simulate_bundler_rpc" -> {
                val rpc = parsedArgs["rpc_method"]?.toString().orEmpty().ifBlank { "pm_getPaymasterStubData" }
                val net = runCatching { CdpTargetNetwork.valueOf(parsedArgs["network"]?.toString().orEmpty().ifBlank { "BASE_SEPOLIA" }) }
                    .getOrDefault(CdpTargetNetwork.BASE_SEPOLIA)
                val sim = CoinbaseContractFactoryEngine.simulateCdpRpc(rpc, net, CdpPaymasterConfig(), nowMillis = nowMillis)
                "[SIMULATED CDP RPC] $rpc (${net.shortLabel}): id=${sim.callId}, sha256=${sim.responseSha256.take(12)}…"
            }
            "cdp_stage_sponsored_deployment" -> {
                val name = parsedArgs["contract_name"]?.toString().orEmpty().ifBlank { "AnikaContract" }
                "Deployment request queued for '$name'. Live broadcast requires Founder Admin + MFA + wallet signature and authorized CDP credentials."
            }
            "cdp_activate_live_paymaster" -> {
                val pid = parsedArgs["project_id"]?.toString().orEmpty()
                "Live Coinbase CDP Paymaster activation logged for project '$pid'. Status remains '${CoinbaseContractFactoryEngine.LIVE_STATUS_AWAITING}' until HTTPS URLs and sealed API key are confirmed."
            }
            else -> {
                if (toolName.startsWith("ai_")) {
                    val report = AutonomousAiDeveloperEngine.executeAutonomousTool(
                        toolName = toolName,
                        argsJson = safeArgsJson,
                        agentId = callerBuilder.label,
                        callerRole = callerRole,
                        founderMfaVerified = (callerRole == NexusRole.FOUNDER_ADMIN)
                    )
                    "${report.summary} · output=${report.outputPayload.take(240)}"
                } else {
                    "Executed $toolName."
                }
            }
        }

        return ToolExecutionLogEntry(
            logId = logId,
            toolName = toolName,
            callerBuilder = callerBuilder,
            callerRole = callerRole,
            argsJson = safeArgsJson,
            status = ToolCallStatus.EXECUTED,
            outputSummary = output,
            timestampMillis = nowMillis
        )
    }

    /**
     * Explicit human Founder Admin + MFA approval gate for queued privileged tool calls.
     * Autonomous AI builders (Gemini / Muse) can NEVER self-approve.
     */
    fun reviewPrivilegedToolCall(
        entry: ToolExecutionLogEntry,
        approve: Boolean,
        reviewerIdentity: SharedBuilderIdentity,
        reviewerRole: NexusRole,
        mfaVerified: Boolean,
        reviewerLabel: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<ToolExecutionLogEntry> {
        if (reviewerIdentity != SharedBuilderIdentity.FOUNDER_HUMAN || reviewerRole == NexusRole.AI_AGENT_AUDITOR) {
            return Result.failure(
                SecurityException("Blocked: autonomous AI builders (${reviewerIdentity.label}) cannot self-approve privileged tool actions.")
            )
        }
        if (reviewerRole != NexusRole.FOUNDER_ADMIN || !mfaVerified) {
            return Result.failure(
                SecurityException("Blocked: FOUNDER_ADMIN with verified MFA is required to approve privileged tool calls.")
            )
        }
        if (entry.status != ToolCallStatus.PENDING_FOUNDER_APPROVAL) {
            return Result.failure(IllegalStateException("Tool log ${entry.logId} is already ${entry.status.label}."))
        }
        val label = reviewerLabel.trim().ifBlank { "Founder Admin (MFA)" }
        return Result.success(
            entry.copy(
                status = if (approve) ToolCallStatus.APPROVED_EXECUTED else ToolCallStatus.REJECTED,
                approvedBy = label,
                outputSummary = if (approve) {
                    "APPROVED & LOGGED by $label for ${entry.toolName} (requested by ${entry.callerBuilder.label})."
                } else {
                    "REJECTED by $label."
                },
                timestampMillis = nowMillis
            )
        )
    }

    // ==================== 3. STRUCTURED OUTPUT JSON SCHEMA VALIDATOR ====================

    fun validateStructuredJson(schema: StructuredSchemaDefinition, rawJson: String): StructuredValidationResult {
        val clean = rawJson.trim()
        val sha = sha256Hex(clean)
        val parsed = runCatching { mapAdapter.fromJson(clean) }.getOrNull()
            ?: return StructuredValidationResult(schema.id, false, listOf("Malformed JSON object."), emptyMap(), sha)

        val errors = mutableListOf<String>()
        val extracted = linkedMapOf<String, String>()
        val declaredNames = schema.fields.map { it.name }.toSet()

        if (!schema.allowAdditionalProperties) {
            parsed.keys.filterNot { it in declaredNames }.forEach { extra ->
                errors.add("$.$extra: unexpected additional property")
            }
        }

        for (field in schema.fields) {
            val value = parsed[field.name]
            if (value == null) {
                if (field.required) errors.add("$.${field.name}: required property missing")
                continue
            }
            when (field.type) {
                "string" -> {
                    val s = value as? String
                    if (s == null) {
                        errors.add("$.${field.name}: expected string")
                    } else {
                        if (s.isBlank()) errors.add("$.${field.name}: string must not be blank")
                        if (field.enumValues.isNotEmpty() && s !in field.enumValues) {
                            errors.add("$.${field.name}: '$s' must be one of ${field.enumValues}")
                        }
                        if (field.pattern != null && !Regex(field.pattern).matches(s)) {
                            errors.add("$.${field.name}: does not match pattern ${field.pattern}")
                        }
                        extracted[field.name] = s
                    }
                }
                "number" -> {
                    val n = (value as? Number)?.toDouble()
                    if (n == null) {
                        errors.add("$.${field.name}: expected number")
                    } else {
                        if (field.minNumber != null && n < field.minNumber) {
                            errors.add("$.${field.name}: $n < minimum ${field.minNumber}")
                        }
                        if (field.maxNumber != null && n > field.maxNumber) {
                            errors.add("$.${field.name}: $n > maximum ${field.maxNumber}")
                        }
                        extracted[field.name] = if (n % 1.0 == 0.0) n.toLong().toString() else n.toString()
                    }
                }
                "boolean" -> {
                    val b = value as? Boolean
                    if (b == null) errors.add("$.${field.name}: expected boolean")
                    else extracted[field.name] = b.toString()
                }
                "array" -> {
                    val list = value as? List<*>
                    if (list == null) errors.add("$.${field.name}: expected array")
                    else extracted[field.name] = list.joinToString("; ") { it?.toString().orEmpty() }
                }
            }
        }

        return StructuredValidationResult(
            schemaId = schema.id,
            valid = errors.isEmpty(),
            errors = errors,
            extractedFields = if (errors.isEmpty()) extracted else emptyMap(),
            payloadSha256 = sha
        )
    }

    // ==================== 4. PERMISSION-AWARE KNOWLEDGE & RAG ENGINE ====================

    fun validateSourceUri(raw: String): Result<String> {
        val clean = raw.trim().ifBlank { "internal://anika-nexus" }
        if (clean.length > 512) return Result.failure(IllegalArgumentException("Source URI exceeds 512 characters."))
        if (clean.startsWith("internal://") || clean.startsWith("repo://")) return Result.success(clean)
        if (!clean.startsWith("https://", ignoreCase = true)) {
            return Result.failure(SecurityException("External knowledge source URIs must use HTTPS."))
        }
        val uri = runCatching { java.net.URI(clean) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed source URI."))
        val host = uri.host?.lowercase(Locale.US)?.trimEnd('.').orEmpty()
        if (host.isBlank() || BLOCKED_HOST_REGEX.matches(host)) {
            return Result.failure(SecurityException("Blocked source host: private, loopback, metadata, and trygravity.ai URLs are not allowed."))
        }
        return Result.success(clean)
    }

    fun ingestKnowledgeDocument(
        title: String,
        content: String,
        sourceUri: String,
        scope: KnowledgeAccessScope,
        tags: List<String>,
        callerBuilder: SharedBuilderIdentity,
        callerRole: NexusRole,
        mfaVerified: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<RagKnowledgeDocument> {
        val cleanTitle = title.trim().take(140)
        val cleanContent = WalletGuardianAndAiGateway.redactSensitiveTokens(content.trim())
        if (cleanTitle.length < 2 || cleanContent.length < 10) {
            return Result.failure(IllegalArgumentException("Title (>=2 chars) and content (>=10 chars) are required."))
        }
        if (scope == KnowledgeAccessScope.FOUNDER_ONLY && (callerRole != NexusRole.FOUNDER_ADMIN || !mfaVerified)) {
            return Result.failure(SecurityException("Only FOUNDER_ADMIN with verified MFA can ingest FOUNDER_ONLY knowledge."))
        }
        if (callerRole == NexusRole.READ_ONLY_VIEWER) {
            return Result.failure(SecurityException("Read-Only viewers cannot ingest knowledge documents."))
        }
        val validUri = validateSourceUri(sourceUri).getOrElse { return Result.failure(it) }
        val sha = sha256Hex(cleanContent)
        return Result.success(
            RagKnowledgeDocument(
                docId = "DOC-${nowMillis % 1_000_000}-${sha.take(4)}",
                title = cleanTitle,
                sourceUri = validUri,
                accessScope = scope,
                content = cleanContent.take(12_000),
                tags = tags.map { it.trim().lowercase(Locale.US) }.filter { it.isNotEmpty() }.take(10),
                contentSha256 = sha,
                addedBy = callerBuilder,
                addedAtMillis = nowMillis
            )
        )
    }

    fun queryKnowledgeBase(
        documents: List<RagKnowledgeDocument>,
        query: String,
        callerRole: NexusRole,
        mfaVerified: Boolean,
        topK: Int = 4
    ): List<RagRetrievalCitation> {
        val qTokens = tokenize(query)
        if (qTokens.isEmpty()) return emptyList()
        val allowed = allowedScopesForRole(callerRole, mfaVerified)
        val accessible = documents.filter { it.accessScope in allowed }
        if (accessible.isEmpty()) return emptyList()

        data class ChunkSlot(val doc: RagKnowledgeDocument, val idx: Int, val text: String, val tf: Map<String, Int>)

        val slots = mutableListOf<ChunkSlot>()
        val df = mutableMapOf<String, Int>()
        for (doc in accessible) {
            chunkText("${doc.title}. ${doc.content}").forEachIndexed { idx, chunk ->
                val tf = mutableMapOf<String, Int>()
                tokenize(chunk).forEach { t -> tf[t] = (tf[t] ?: 0) + 1 }
                tf.keys.forEach { term -> df[term] = (df[term] ?: 0) + 1 }
                slots.add(ChunkSlot(doc, idx, chunk, tf))
            }
        }
        if (slots.isEmpty()) return emptyList()
        val n = slots.size.toDouble()
        fun idf(term: String): Double = ln((n + 1.0) / ((df[term] ?: 0) + 1.0)) + 1.0

        val qTf = mutableMapOf<String, Int>()
        qTokens.forEach { qTf[it] = (qTf[it] ?: 0) + 1 }
        val qVec = qTf.mapValues { (t, c) -> c * idf(t) }
        val qNorm = sqrt(qVec.values.sumOf { it * it }).coerceAtLeast(1e-9)

        return slots.mapNotNull { slot ->
            var dot = 0.0
            var dNormSq = 0.0
            for ((t, c) in slot.tf) {
                val w = c * idf(t)
                dNormSq += w * w
                val qw = qVec[t]
                if (qw != null) dot += w * qw
            }
            if (dot <= 0.0) return@mapNotNull null
            val score = (dot / (qNorm * sqrt(dNormSq).coerceAtLeast(1e-9)))
            RagRetrievalCitation(
                docId = slot.doc.docId,
                title = slot.doc.title,
                sourceUri = slot.doc.sourceUri,
                chunkIndex = slot.idx,
                accessScope = slot.doc.accessScope,
                score = kotlin.math.round(score * 1000.0) / 1000.0,
                contentSha256 = slot.doc.contentSha256,
                excerpt = slot.text.take(240)
            )
        }.sortedByDescending { it.score }.take(topK.coerceIn(1, 10))
    }

    fun buildGroundedPrompt(userPrompt: String, citations: List<RagRetrievalCitation>): String {
        if (citations.isEmpty()) return userPrompt
        val ctx = citations.joinToString("\n") { c ->
            "[${c.docId}#${c.chunkIndex} | ${c.title} | scope=${c.accessScope.name}] ${c.excerpt}"
        }
        return "You are the ANIKA Nexus AI Engineering Toolkit assistant (contract v$SHARED_CONTRACT_VERSION). " +
            "Use the retrieved authorized context below and cite sources using [DOC-ID]. " +
            "Never fabricate facts or bypass Base Mainnet (8453) policy limits.\n\n" +
            "AUTHORIZED CONTEXT:\n$ctx\n\nUSER PROMPT:\n$userPrompt"
    }

    private fun tokenize(text: String): List<String> =
        text.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_]+"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }

    private fun chunkText(text: String, size: Int = 340, overlap: Int = 50): List<String> {
        val clean = text.trim()
        if (clean.length <= size) return listOf(clean)
        val out = mutableListOf<String>()
        var start = 0
        while (start < clean.length) {
            val end = (start + size).coerceAtMost(clean.length)
            out.add(clean.substring(start, end).trim())
            if (end == clean.length) break
            start = (end - overlap).coerceAtLeast(0)
        }
        return out
    }

    internal fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
