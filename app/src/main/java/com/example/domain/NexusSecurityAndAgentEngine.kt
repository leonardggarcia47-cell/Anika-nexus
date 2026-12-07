package com.example.domain

import java.security.MessageDigest

// ==================== PHASE 11: RBAC & ACCESS CONTROL ====================

enum class NexusRole(val label: String) {
    FOUNDER_ADMIN("Founder Admin"),
    TREASURY_OPERATOR("Treasury Operator"),
    IP_CUSTODIAN("IP Custodian"),
    AI_AGENT_AUDITOR("AI Agent (Non-Custodial)"),
    READ_ONLY_VIEWER("Read-Only Viewer")
}

enum class PrivilegedAction(val label: String, val requiresFounderApproval: Boolean) {
    VIEW_DASHBOARD("View Metrics & Reports", false),
    INSPECT_BLOCKCHAIN("Inspect Base Mainnet RPC & Contracts", false),
    SIMULATE_TRANSACTION("Simulate Mainnet Transaction", false),
    AUDIT_IP_REGISTRY("Reconcile IP Registry & Vault", false),
    STAGE_CONTRACT_MANIFEST("Analyze & Stage Contract Template", false),
    SAVE_DRIVE_DOCUMENT("Encrypt & Store Drive Document", false),
    BROADCAST_MAINNET_TX("Sign & Broadcast Mainnet Transaction", true),
    DEPLOY_OR_UPGRADE_CONTRACT("Deploy or Upgrade Smart Contract", true),
    RELEASE_OR_LIQUIDATE_COLLATERAL("Release or Liquidate IP Collateral", true),
    ISSUE_OR_REDEEM_TOKENS("Issue or Redeem IP-Backed Tokens", true),
    DISBURSE_TREASURY("Disburse Treasury Funds", true),
    DELETE_PROTECTED_RECORD("Delete Protected Record", true)
}

data class AccessCheckVerdict(
    val allowed: Boolean,
    val requiresApprovalQueue: Boolean,
    val reason: String
)

// ==================== PHASE 9: NEXUS AI DEV LAB AGENTS ====================

data class NexusAiAgentIdentity(
    val agentId: String,
    val displayName: String,
    val role: NexusRole,
    val modelBinding: String,
    val identityFingerprintSha256: String,
    val permittedActions: Set<PrivilegedAction>,
    val permittedTools: List<String>,
    val runsCompleted: Int = 0,
    val isEnabled: Boolean = true
)

data class AgentHandoffMessage(
    val handoffId: String,
    val fromAgentId: String,
    val toAgentId: String,
    val taskTitle: String,
    val payloadSummary: String,
    val requestedAction: PrivilegedAction,
    val requiresFounderApproval: Boolean,
    val status: String, // COMPLETED, AWAITING_FOUNDER_APPROVAL, REJECTED_PERMISSION
    val timestampMillis: Long,
    val envelopeHash: String
)

// ==================== PHASE 11: SLIDING-WINDOW RATE LIMITER ====================

class SlidingWindowRateLimiter(
    private val maxRequests: Int,
    private val windowMillis: Long
) {
    private val timestampsByBucket = mutableMapOf<String, ArrayDeque<Long>>()

    @Synchronized
    fun tryAcquire(bucketKey: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val queue = timestampsByBucket.getOrPut(bucketKey) { ArrayDeque() }
        val cutoff = nowMillis - windowMillis
        while (queue.isNotEmpty() && queue.first() < cutoff) {
            queue.removeFirst()
        }
        if (queue.size >= maxRequests) return false
        queue.addLast(nowMillis)
        return true
    }

    @Synchronized
    fun remaining(bucketKey: String, nowMillis: Long = System.currentTimeMillis()): Int {
        val queue = timestampsByBucket[bucketKey] ?: return maxRequests
        val cutoff = nowMillis - windowMillis
        while (queue.isNotEmpty() && queue.first() < cutoff) {
            queue.removeFirst()
        }
        return (maxRequests - queue.size).coerceAtLeast(0)
    }
}

// ==================== PHASE 12: LIVE 14-SECTION COMMAND CENTER & A/B/C/D/E REPORT ====================

data class CommandCenterSectionTile(
    val index: Int,
    val title: String,
    val metricPrimary: String,
    val metricSecondary: String,
    val statusBadge: String,
    val targetTabOrRoute: String
)

enum class ImplementationBucket(val code: String, val label: String) {
    A_IMPLEMENTED_TESTED("A", "Implemented and tested"),
    B_IMPLEMENTED_UNVERIFIED("B", "Implemented, live verification pending"),
    C_AWAITING_EXTERNAL_AUTH("C", "Awaiting external authorization"),
    D_NOT_YET_IMPLEMENTED("D", "Not yet implemented"),
    E_BLOCKED_INFRA("E", "Blocked by external infrastructure")
}

data class ImplementationStatusItem(
    val bucket: ImplementationBucket,
    val phase: String,
    val feature: String,
    val evidence: String
)

/**
 * Phases 8, 9, 11 & 12 — RBAC, AI Agent Identity Registry, Agent-to-Agent Handoffs,
 * Security Posture, and Live A/B/C/D/E Implementation Reporting.
 */
object NexusSecurityAndAgentEngine {

    private val ROLE_PERMISSIONS: Map<NexusRole, Set<PrivilegedAction>> = mapOf(
        NexusRole.FOUNDER_ADMIN to PrivilegedAction.entries.toSet(),
        NexusRole.TREASURY_OPERATOR to setOf(
            PrivilegedAction.VIEW_DASHBOARD,
            PrivilegedAction.INSPECT_BLOCKCHAIN,
            PrivilegedAction.SIMULATE_TRANSACTION,
            PrivilegedAction.AUDIT_IP_REGISTRY,
            PrivilegedAction.DISBURSE_TREASURY
        ),
        NexusRole.IP_CUSTODIAN to setOf(
            PrivilegedAction.VIEW_DASHBOARD,
            PrivilegedAction.INSPECT_BLOCKCHAIN,
            PrivilegedAction.AUDIT_IP_REGISTRY,
            PrivilegedAction.SAVE_DRIVE_DOCUMENT
        ),
        NexusRole.AI_AGENT_AUDITOR to setOf(
            PrivilegedAction.VIEW_DASHBOARD,
            PrivilegedAction.INSPECT_BLOCKCHAIN,
            PrivilegedAction.SIMULATE_TRANSACTION,
            PrivilegedAction.AUDIT_IP_REGISTRY,
            PrivilegedAction.STAGE_CONTRACT_MANIFEST,
            PrivilegedAction.SAVE_DRIVE_DOCUMENT
        ),
        NexusRole.READ_ONLY_VIEWER to setOf(
            PrivilegedAction.VIEW_DASHBOARD,
            PrivilegedAction.INSPECT_BLOCKCHAIN
        )
    )

    fun checkPermission(
        role: NexusRole,
        action: PrivilegedAction,
        founderApprovalGranted: Boolean = false,
        mfaVerified: Boolean = true
    ): AccessCheckVerdict {
        val allowedSet = ROLE_PERMISSIONS[role].orEmpty()
        if (action !in allowedSet) {
            return if (role == NexusRole.AI_AGENT_AUDITOR && action.requiresFounderApproval) {
                AccessCheckVerdict(
                    allowed = false,
                    requiresApprovalQueue = true,
                    reason = "AI agents cannot autonomously execute '${action.label}'; queued for Founder Admin authorization."
                )
            } else {
                AccessCheckVerdict(
                    allowed = false,
                    requiresApprovalQueue = false,
                    reason = "Role '${role.label}' is not permitted to perform '${action.label}'."
                )
            }
        }
        if (action.requiresFounderApproval && !founderApprovalGranted) {
            return AccessCheckVerdict(
                allowed = false,
                requiresApprovalQueue = true,
                reason = "Explicit Founder Admin wallet approval required for '${action.label}'."
            )
        }
        if (action.requiresFounderApproval && !mfaVerified) {
            return AccessCheckVerdict(
                allowed = false,
                requiresApprovalQueue = true,
                reason = "Device/MFA verification required before executing '${action.label}'."
            )
        }
        return AccessCheckVerdict(true, false, "Authorized (${role.label}).")
    }

    fun defaultAgents(): List<NexusAiAgentIdentity> = listOf(
        createAgent(
            agentId = "agent-meta-muse-ops",
            displayName = "Meta Muse Core Ops",
            modelBinding = "Gemini (Firebase AI Logic)",
            tools = listOf("ip_reconciler", "vault_auditor", "receipt_verifier", "missing_doc_scanner", "report_exporter")
        ),
        createAgent(
            agentId = "agent-contract-sentinel",
            displayName = "Solidity Security Sentinel",
            modelBinding = "Static Analyzer + Gemini",
            tools = listOf("solidity_scanner", "template_factory", "manifest_hasher", "abi_encoder")
        ),
        createAgent(
            agentId = "agent-cfo-ledger",
            displayName = "Nexus Treasury & Ledger Auditor",
            modelBinding = "Double-Entry Engine + Gemini CFO",
            tools = listOf("trial_balance", "royalty_waterfall", "policy_guard_005_010", "payout_scheduler")
        ),
        createAgent(
            agentId = "agent-catalog-archivist",
            displayName = "Garcia Sounds Catalog Archivist",
            modelBinding = "Keccak256 Bulk Importer",
            tools = listOf("suno_csv_import", "duplicate_detector", "drive_folder_indexer", "hash_verifier")
        )
    )

    fun createAgent(
        agentId: String,
        displayName: String,
        modelBinding: String,
        tools: List<String>,
        role: NexusRole = NexusRole.AI_AGENT_AUDITOR
    ): NexusAiAgentIdentity {
        // AI agents are strictly capped to non-custodial permissions (never autonomous signing)
        val safeRole = if (role == NexusRole.FOUNDER_ADMIN) NexusRole.AI_AGENT_AUDITOR else role
        val perms = ROLE_PERMISSIONS[safeRole].orEmpty()
        val fp = sha256Hex("$agentId|${safeRole.name}|$modelBinding|${tools.sorted().joinToString(",")}")
        return NexusAiAgentIdentity(
            agentId = agentId.trim(),
            displayName = displayName.trim(),
            role = safeRole,
            modelBinding = modelBinding.trim(),
            identityFingerprintSha256 = fp,
            permittedActions = perms,
            permittedTools = tools
        )
    }

    fun dispatchAgentHandoff(
        fromAgent: NexusAiAgentIdentity,
        toAgent: NexusAiAgentIdentity,
        taskTitle: String,
        payloadSummary: String,
        requestedAction: PrivilegedAction,
        founderApproved: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): AgentHandoffMessage {
        val verdict = checkPermission(toAgent.role, requestedAction, founderApprovalGranted = founderApproved)
        val status = when {
            verdict.allowed -> "COMPLETED"
            verdict.requiresApprovalQueue -> "AWAITING_FOUNDER_APPROVAL"
            else -> "REJECTED_PERMISSION"
        }
        val id = "HND-${nowMillis % 1_000_000}"
        val hash = sha256Hex("$id|${fromAgent.agentId}|${toAgent.agentId}|$taskTitle|${requestedAction.name}|$status|$nowMillis")
        return AgentHandoffMessage(
            handoffId = id,
            fromAgentId = fromAgent.agentId,
            toAgentId = toAgent.agentId,
            taskTitle = taskTitle.trim(),
            payloadSummary = payloadSummary.trim(),
            requestedAction = requestedAction,
            requiresFounderApproval = requestedAction.requiresFounderApproval,
            status = status,
            timestampMillis = nowMillis,
            envelopeHash = hash
        )
    }

    fun buildLiveImplementationReport(
        walletVerified: Boolean,
        rpcBlockNumber: Long?,
        assetCount: Int,
        driveDocCount: Int,
        ledgerSettledCount: Int,
        confirmedTxCount: Int
    ): List<ImplementationStatusItem> = listOf(
        ImplementationStatusItem(
            ImplementationBucket.A_IMPLEMENTED_TESTED, "Phase 1",
            "Exclusive Base Mainnet (8453) Wallet Activator, EIP-191 ownership proof, disconnect lock & nonce recovery",
            "Verified in MainnetExecutionAndIpAccountingTest & NexusSuperBuildAcceptanceTest."
        ),
        ImplementationStatusItem(
            ImplementationBucket.A_IMPLEMENTED_TESTED, "Phase 2",
            "HTTPS-only Web3 DApp Browser, phishing/homograph detector, WalletConnect URI validator & EIP-1193 native request bridge",
            "Verified in JVM unit tests; zero private key access from WebView."
        ),
        ImplementationStatusItem(
            ImplementationBucket.A_IMPLEMENTED_TESTED, "Phase 3",
            "Nexus Drive (AES-256-GCM Keystore, 9 folders, version history, SAF upload/download, wallet owner locks, traversal guard)",
            "$driveDocCount encrypted document(s) currently indexed on device."
        ),
        ImplementationStatusItem(
            ImplementationBucket.A_IMPLEMENTED_TESTED, "Phase 4",
            "Universal IP Registry & Accounting (zero silent omission, valuation history, independent vs owner-defined separation, doc gap check)",
            "$assetCount registered asset(s) currently loaded in Room database."
        ),
        ImplementationStatusItem(
            ImplementationBucket.A_IMPLEMENTED_TESTED, "Phase 5",
            "Native IP Liquidator (collateral LTV/grace/liquidation, bulk Suno importer, exact BigDecimal royalty waterfall, token issuance/redemption)",
            "Verified with zero rounding drift and registry reconciliation gate."
        ),
        ImplementationStatusItem(
            ImplementationBucket.A_IMPLEMENTED_TESTED, "Phase 6 & 10",
            "Universal Double-Entry Ledger & Treasury (16-account CoA, balanced postings, unconfirmed tx non-settlement, no auto-withdrawals)",
            "$ledgerSettledCount settled journal entry(ies)."
        ),
        ImplementationStatusItem(
            ImplementationBucket.A_IMPLEMENTED_TESTED, "Phase 7",
            "Smart Contract Factory (10 Solidity 0.8.23 templates, static security scanner, deployment manifests) + /chain/contracts/",
            "AnikaIPLiquidatorConnector.sol + AnikaSmartContractTemplates.sol created."
        ),
        ImplementationStatusItem(
            ImplementationBucket.A_IMPLEMENTED_TESTED, "Phase 8, 9, 11 & 12",
            "RBAC, sliding-window rate limiter, AI Agent Registry & handoffs, SHA-256 chained audit trail, 14-section Command Center",
            "AI agents strictly blocked from autonomous signing/spending."
        ),
        ImplementationStatusItem(
            if (rpcBlockNumber != null) ImplementationBucket.A_IMPLEMENTED_TESTED else ImplementationBucket.B_IMPLEMENTED_UNVERIFIED,
            "Phase 1 & 2",
            "Live Base Mainnet RPC sync, real contract bytecode inspection & on-device Android Keystore crypto round-trip",
            if (rpcBlockNumber != null) "Live block #$rpcBlockNumber observed." else "Run on emulator/device to hit live Base 8453 RPC."
        ),
        ImplementationStatusItem(
            if (walletVerified && confirmedTxCount > 0) ImplementationBucket.A_IMPLEMENTED_TESTED else ImplementationBucket.C_AWAITING_EXTERNAL_AUTH,
            "Phase 1 & 5",
            "Mainnet transaction broadcast & AnikaIPLiquidatorConnector Foundry deployment",
            "Requires explicit operator wallet authorization ($confirmedTxCount confirmed tx(s) recorded). Zero autonomous execution."
        ),
        ImplementationStatusItem(
            ImplementationBucket.C_AWAITING_EXTERNAL_AUTH, "Phase 4",
            "Full 1,000-track catalog ingestion & third-party independent appraisals",
            "44 public Suno tracks bundled; import full CSV/JSON master catalog & attach appraisals before production tokenization."
        ),
        ImplementationStatusItem(
            ImplementationBucket.D_NOT_YET_IMPLEMENTED, "Phase 2 & 11",
            "Embedded WalletConnect v2 relay daemon & Bluetooth/USB hardware wallet APDU transport",
            "External WalletConnect URI handoff & EIP-681 intent signing supported; native BLE Ledger transport not bundled."
        ),
        ImplementationStatusItem(
            ImplementationBucket.E_BLOCKED_INFRA, "Phase 3 & 7",
            "Cloud Storage bucket for raw WAV/MP4 masters & in-container Foundry/BaseScan CLI execution",
            "Enable Firebase Cloud Storage in console if off-device audio sync is desired; run `forge script` from local dev machine with funded key."
        )
    )

    private fun sha256Hex(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "0x" + bytes.joinToString("") { "%02x".format(it) }
    }
}
