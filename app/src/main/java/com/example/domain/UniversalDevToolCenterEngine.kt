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
        )
    )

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
            else -> "Executed $toolName."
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
