package com.example.domain

import java.security.MessageDigest
import java.util.Locale

// ==============================================================================
// ANIKA NEXUS — Universal Platform Foundation Engine
// 1. Universal Event Bus (all 12 event types + subscriber dispatch + SHA-256 chain)
// 2. Universal Agent Collaboration (A2A messaging, task delegation, dependencies)
// 3. Universal Memory & Knowledge (strictly distinguishes VERIFIED_RECORD vs
//    GENERATED_ANALYSIS vs UNVERIFIED_NOTE with source citations)
// 4. Universal Monitoring Snapshot (100% real telemetry metrics)
// ==============================================================================

data class NexusPlatformEvent(
    val eventId: String,
    val type: NexusEventType,
    val sourceModule: String,
    val actor: String,
    val subjectAssetId: String? = null,
    val summary: String,
    val notifiedAgentCount: Int,
    val notifiedDepartments: List<String>,
    val timestampMillis: Long,
    val previousHash: String,
    val eventHash: String
)

enum class DelegationTaskStatus(val label: String) {
    QUEUED("Queued"),
    IN_PROGRESS("In Progress"),
    AWAITING_FOUNDER_APPROVAL("Awaiting Founder Approval"),
    COMPLETED("Completed"),
    FAILED("Failed")
}

data class AgentCollaborationTask(
    val taskId: String,
    val title: String,
    val description: String,
    val fromAgentId: String,
    val toAgentId: String,
    val targetDepartment: AgentDepartment,
    val linkedUniversalAssetId: String? = null,
    val dependsOnTaskId: String? = null,
    val requiresFounderApproval: Boolean = false,
    val status: DelegationTaskStatus = DelegationTaskStatus.QUEUED,
    val resultSummary: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class AgentMessageEnvelope(
    val messageId: String,
    val fromAgentId: String,
    val toAgentId: String,
    val protocol: String, // A2A or MCP
    val subject: String,
    val body: String,
    val linkedUniversalAssetId: String? = null,
    val timestampMillis: Long,
    val payloadSha256: String
)

enum class MemoryScope(val label: String) {
    AGENT_WORKING("Agent Memory"),
    ORGANIZATION_SHARED("Org Knowledge"),
    PROJECT("Project Memory"),
    ASSET("Asset Memory"),
    DECISION_RECORD("Decision Record"),
    RESEARCH_LIBRARY("Research Library")
}

enum class KnowledgeVerificationTier(val label: String) {
    VERIFIED_RECORD("Verified Record"),
    GENERATED_ANALYSIS("Generated Analysis"),
    UNVERIFIED_NOTE("Unverified Info")
}

data class UniversalMemoryRecord(
    val memoryId: String,
    val scope: MemoryScope,
    val verificationTier: KnowledgeVerificationTier,
    val ownerAgentId: String,
    val title: String,
    val content: String,
    val sourceCitation: String,
    val linkedUniversalAssetId: String? = null,
    val version: Int = 1,
    val contentSha256: String,
    val createdAtMillis: Long
)

data class UniversalMonitoringSnapshot(
    val totalRegisteredAssets: Int,
    val assetsImportedCount: Int,
    val assetsAwaitingReconciliation: Int,
    val duplicateVersionsPreserved: Int,
    val nftsMatched: Int,
    val contractsMatched: Int,
    val departmentAgentsRegistered: Int,
    val agentsOperational: Int,
    val agentsAwaitingCredentials: Int,
    val liveProvidersConnected: Int,
    val totalProvidersTracked: Int,
    val availableSharedTools: Int,
    val runningWorkflows: Int,
    val completedWorkflows: Int,
    val failedTasks: Int,
    val pendingApprovals: Int,
    val eventBusCount: Int,
    val eventBusChainValid: Boolean,
    val roomDatabaseVersion: Int,
    val keystoreStoresLoaded: Int,
    val baseBlockNumber: Long?,
    val baseGasGwei: String,
    val apiHealthSummary: String,
    val openSecurityAlerts: Int,
    val auditEntriesChained: Int,
    val auditChainValid: Boolean
)

object UniversalPlatformFoundationEngine {

    const val PLATFORM_VERSION = "5.0.0-universal"

    fun publishEvent(
        existingChain: List<NexusPlatformEvent>,
        type: NexusEventType,
        sourceModule: String,
        actor: String,
        summary: String,
        subjectAssetId: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): NexusPlatformEvent {
        val prev = existingChain.lastOrNull()?.eventHash ?: "GENESIS"
        val cleanModule = sourceModule.trim().ifBlank { "ANIKA_NEXUS" }
        val cleanActor = actor.trim().ifBlank { AnikaConstants.PRIMARY_IDENTITY_ENS }
        val cleanSummary = summary.trim().take(360)
        val subscribers = UniversalDepartmentRegistry.subscribersFor(type)
        val depts = subscribers.map { it.department.code }.distinct()
        val id = "EVT-${sha256Hex("$prev|${type.topic}|$nowMillis|$cleanSummary").take(8).uppercase(Locale.US)}"
        val hash = computeEventHash(id, type.name, cleanModule, cleanActor, subjectAssetId.orEmpty(), cleanSummary, nowMillis, prev)
        return NexusPlatformEvent(
            eventId = id,
            type = type,
            sourceModule = cleanModule,
            actor = cleanActor,
            subjectAssetId = subjectAssetId?.takeIf { it.isNotBlank() },
            summary = cleanSummary,
            notifiedAgentCount = subscribers.size,
            notifiedDepartments = depts,
            timestampMillis = nowMillis,
            previousHash = prev,
            eventHash = hash
        )
    }

    fun verifyEventChain(chain: List<NexusPlatformEvent>): Boolean {
        var prev = "GENESIS"
        for (e in chain) {
            if (e.previousHash != prev) return false
            val expected = computeEventHash(
                e.eventId, e.type.name, e.sourceModule, e.actor,
                e.subjectAssetId.orEmpty(), e.summary, e.timestampMillis, e.previousHash
            )
            if (e.eventHash != expected) return false
            prev = e.eventHash
        }
        return true
    }

    fun delegateTask(
        existingTasks: List<AgentCollaborationTask>,
        title: String,
        description: String,
        fromAgentId: String,
        toAgentId: String,
        linkedUniversalAssetId: String? = null,
        dependsOnTaskId: String? = null,
        privilegedAction: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<AgentCollaborationTask> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Task title is required."))
        val sender = UniversalDepartmentRegistry.findById(fromAgentId)
            ?: return Result.failure(IllegalArgumentException("Unknown sender agent ID: $fromAgentId"))
        val receiver = UniversalDepartmentRegistry.findById(toAgentId)
            ?: return Result.failure(IllegalArgumentException("Unknown target agent ID: $toAgentId"))
        val depId = dependsOnTaskId?.trim()?.takeIf { it.isNotBlank() }
        if (depId != null && existingTasks.none { it.taskId == depId }) {
            return Result.failure(IllegalArgumentException("Dependency task $depId not found."))
        }
        val taskId = "TSK-${sha256Hex("${sender.agentId}|${receiver.agentId}|$cleanTitle|$nowMillis").take(8).uppercase(Locale.US)}"
        val initialStatus = if (privilegedAction) DelegationTaskStatus.AWAITING_FOUNDER_APPROVAL else DelegationTaskStatus.QUEUED
        return Result.success(
            AgentCollaborationTask(
                taskId = taskId,
                title = cleanTitle,
                description = description.trim(),
                fromAgentId = sender.agentId,
                toAgentId = receiver.agentId,
                targetDepartment = receiver.department,
                linkedUniversalAssetId = linkedUniversalAssetId?.takeIf { it.isNotBlank() },
                dependsOnTaskId = depId,
                requiresFounderApproval = privilegedAction,
                status = initialStatus,
                createdAtMillis = nowMillis,
                updatedAtMillis = nowMillis
            )
        )
    }

    fun advanceTaskStatus(
        task: AgentCollaborationTask,
        allTasks: List<AgentCollaborationTask>,
        nextStatus: DelegationTaskStatus,
        resultSummary: String = "",
        founderRole: NexusRole,
        mfaVerified: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<AgentCollaborationTask> {
        if (task.requiresFounderApproval && (nextStatus == DelegationTaskStatus.IN_PROGRESS || nextStatus == DelegationTaskStatus.COMPLETED)) {
            if (founderRole != NexusRole.FOUNDER_ADMIN || !mfaVerified) {
                return Result.failure(SecurityException("Privileged task ${task.taskId} requires Founder Admin role with verified MFA."))
            }
        }
        val depId = task.dependsOnTaskId
        if (depId != null && (nextStatus == DelegationTaskStatus.IN_PROGRESS || nextStatus == DelegationTaskStatus.COMPLETED)) {
            val dep = allTasks.firstOrNull { it.taskId == depId }
            if (dep == null || dep.status != DelegationTaskStatus.COMPLETED) {
                return Result.failure(IllegalStateException("Blocked: prerequisite task $depId is not yet completed."))
            }
        }
        return Result.success(
            task.copy(
                status = nextStatus,
                resultSummary = resultSummary.trim().ifBlank { task.resultSummary },
                updatedAtMillis = nowMillis
            )
        )
    }

    fun sendAgentMessage(
        fromAgentId: String,
        toAgentId: String,
        protocol: String = "A2A",
        subject: String,
        body: String,
        linkedUniversalAssetId: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<AgentMessageEnvelope> {
        val sender = UniversalDepartmentRegistry.findById(fromAgentId)
            ?: return Result.failure(IllegalArgumentException("Unknown sender agent: $fromAgentId"))
        val receiver = UniversalDepartmentRegistry.findById(toAgentId)
            ?: return Result.failure(IllegalArgumentException("Unknown recipient agent: $toAgentId"))
        val cleanSub = subject.trim()
        val cleanBody = body.trim()
        if (cleanSub.isEmpty() || cleanBody.isEmpty()) {
            return Result.failure(IllegalArgumentException("Message subject and body are required."))
        }
        val cleanProto = protocol.trim().uppercase(Locale.US).takeIf { it in setOf("A2A", "MCP", "REST", "EVENT_BUS") } ?: "A2A"
        val digest = sha256Hex("${sender.agentId}|${receiver.agentId}|$cleanProto|$cleanSub|$cleanBody|$nowMillis")
        return Result.success(
            AgentMessageEnvelope(
                messageId = "MSG-${digest.take(8).uppercase(Locale.US)}",
                fromAgentId = sender.agentId,
                toAgentId = receiver.agentId,
                protocol = cleanProto,
                subject = cleanSub,
                body = cleanBody,
                linkedUniversalAssetId = linkedUniversalAssetId?.takeIf { it.isNotBlank() },
                timestampMillis = nowMillis,
                payloadSha256 = digest
            )
        )
    }

    fun recordMemory(
        existing: List<UniversalMemoryRecord>,
        scope: MemoryScope,
        verificationTier: KnowledgeVerificationTier,
        ownerAgentId: String,
        title: String,
        content: String,
        sourceCitation: String,
        linkedUniversalAssetId: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<UniversalMemoryRecord> {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        if (cleanTitle.isEmpty() || cleanContent.isEmpty()) {
            return Result.failure(IllegalArgumentException("Memory title and content are required."))
        }
        val cleanCite = sourceCitation.trim()
        if (verificationTier == KnowledgeVerificationTier.VERIFIED_RECORD && cleanCite.isEmpty()) {
            return Result.failure(IllegalArgumentException("VERIFIED_RECORD entries must include a source citation or document reference."))
        }
        val priorVersion = existing.filter {
            it.scope == scope && it.title.equals(cleanTitle, ignoreCase = true)
        }.maxOfOrNull { it.version } ?: 0
        val digest = sha256Hex("${scope.name}|${verificationTier.name}|$cleanTitle|$cleanContent|$cleanCite|${priorVersion + 1}")
        return Result.success(
            UniversalMemoryRecord(
                memoryId = "MEM-${digest.take(8).uppercase(Locale.US)}",
                scope = scope,
                verificationTier = verificationTier,
                ownerAgentId = ownerAgentId.trim().ifBlank { "AGT-EXEC-01" },
                title = cleanTitle,
                content = cleanContent,
                sourceCitation = cleanCite.ifBlank { "Unverified / internal note" },
                linkedUniversalAssetId = linkedUniversalAssetId?.takeIf { it.isNotBlank() },
                version = priorVersion + 1,
                contentSha256 = digest,
                createdAtMillis = nowMillis
            )
        )
    }

    fun defaultVerifiedFoundationMemories(nowMillis: Long = 1765152000000L): List<UniversalMemoryRecord> = listOf(
        recordMemory(
            existing = emptyList(),
            scope = MemoryScope.ORGANIZATION_SHARED,
            verificationTier = KnowledgeVerificationTier.VERIFIED_RECORD,
            ownerAgentId = "AGT-EXEC-01",
            title = "Primary Identity & Base Network Binding",
            content = "Primary ENS identity: ${AnikaConstants.PRIMARY_IDENTITY_ENS}. Authorized founder wallet: ${AnikaConstants.FOUNDER_WALLET_ADDRESS}. Target networks: Base Mainnet (8453) and Base Sepolia (84532). Spending policy caps: 0.05 ETH/tx, 0.10 ETH rolling 24h.",
            sourceCitation = "AnikaDomainModels.kt · AnikaConstants",
            nowMillis = nowMillis
        ).getOrThrow(),
        recordMemory(
            existing = emptyList(),
            scope = MemoryScope.DECISION_RECORD,
            verificationTier = KnowledgeVerificationTier.VERIFIED_RECORD,
            ownerAgentId = "AGT-WEB3-09",
            title = "ERC-4337 Gas Sponsorship Distinction",
            content = CoinbaseContractFactoryEngine.GAS_SPONSORSHIP_DISTINCTION,
            sourceCitation = "CoinbaseContractFactoryEngine.kt · EIP-4337 v0.7",
            nowMillis = nowMillis
        ).getOrThrow(),
        recordMemory(
            existing = emptyList(),
            scope = MemoryScope.DECISION_RECORD,
            verificationTier = KnowledgeVerificationTier.VERIFIED_RECORD,
            ownerAgentId = "AGT-UAM-01",
            title = "1:1:1 Physical Asset to NFT Legal Title Rule",
            content = CoinbaseContractFactoryEngine.LEGAL_TITLE_NOTICE,
            sourceCitation = "PhysicalAssetForgeEngine.kt · ANIKA Ocean Asset Forge",
            nowMillis = nowMillis
        ).getOrThrow()
    )

    fun buildMonitoringSnapshot(
        reconciledAssets: List<ReconciledUniversalAsset>,
        providers: List<GatewayProviderState>,
        tasks: List<AgentCollaborationTask>,
        eventBus: List<NexusPlatformEvent>,
        pendingApprovals: Int,
        keystoreStoresLoaded: Int,
        baseBlockNumber: Long?,
        baseGasGwei: String?,
        openSecurityAlerts: Int,
        auditEntriesChained: Int,
        auditChainValid: Boolean,
        emergencyPause: Boolean
    ): UniversalMonitoringSnapshot {
        val connectedIds = providers.filter { it.status == GatewayConnectionStatus.CONNECTED_LIVE }.map { it.providerId }.toSet()
        val operationalAgents = UniversalDepartmentRegistry.ALL_AGENTS.count {
            it.runtimeStatus(connectedIds, emergencyPause) == AgentRuntimeStatus.OPERATIONAL
        }
        val awaitingAgents = UniversalDepartmentRegistry.ALL_AGENTS.count {
            it.runtimeStatus(connectedIds, emergencyPause) == AgentRuntimeStatus.AWAITING_PROVIDER_CREDENTIALS
        }
        val totalCalls = providers.sumOf { it.totalRequests }
        val totalErrors = providers.sumOf { it.errorCount }
        val healthText = if (totalCalls == 0) {
            "${connectedIds.size}/${providers.size} live · no errors"
        } else {
            val okPct = (((totalCalls - totalErrors).coerceAtLeast(0) * 100.0) / totalCalls)
            String.format(Locale.US, "%.0f%% OK (%d calls · %d err)", okPct, totalCalls, totalErrors)
        }
        return UniversalMonitoringSnapshot(
            totalRegisteredAssets = reconciledAssets.size,
            assetsImportedCount = reconciledAssets.count { it.status != ReconciliationStatus.AWAITING_RECONCILIATION },
            assetsAwaitingReconciliation = reconciledAssets.count { it.status == ReconciliationStatus.AWAITING_RECONCILIATION },
            duplicateVersionsPreserved = reconciledAssets.count { it.isVersionVariant },
            nftsMatched = reconciledAssets.count { !it.nftTokenId.isNullOrBlank() || !it.nftContractAddress.isNullOrBlank() },
            contractsMatched = reconciledAssets.count { !it.smartContractAddress.isNullOrBlank() },
            departmentAgentsRegistered = UniversalDepartmentRegistry.ALL_AGENTS.size,
            agentsOperational = operationalAgents,
            agentsAwaitingCredentials = awaitingAgents,
            liveProvidersConnected = connectedIds.size,
            totalProvidersTracked = providers.size,
            availableSharedTools = UniversalDevToolCenterEngine.TOOL_REGISTRY.size,
            runningWorkflows = tasks.count { it.status == DelegationTaskStatus.IN_PROGRESS || it.status == DelegationTaskStatus.QUEUED },
            completedWorkflows = tasks.count { it.status == DelegationTaskStatus.COMPLETED },
            failedTasks = tasks.count { it.status == DelegationTaskStatus.FAILED },
            pendingApprovals = pendingApprovals + tasks.count { it.status == DelegationTaskStatus.AWAITING_FOUNDER_APPROVAL },
            eventBusCount = eventBus.size,
            eventBusChainValid = verifyEventChain(eventBus),
            roomDatabaseVersion = 10,
            keystoreStoresLoaded = keystoreStoresLoaded,
            baseBlockNumber = baseBlockNumber,
            baseGasGwei = baseGasGwei ?: "—",
            apiHealthSummary = healthText,
            openSecurityAlerts = openSecurityAlerts,
            auditEntriesChained = auditEntriesChained,
            auditChainValid = auditChainValid
        )
    }

    private fun computeEventHash(
        id: String,
        type: String,
        module: String,
        actor: String,
        assetId: String,
        summary: String,
        ts: Long,
        prev: String
    ): String = sha256Hex("$id|$type|$module|$actor|$assetId|$summary|$ts|$prev")

    internal fun sha256Hex(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
