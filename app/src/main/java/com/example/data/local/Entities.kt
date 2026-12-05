package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "assets")
data class AssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val category: String,
    val valuationUsd: Double,
    val tokenSymbol: String,
    val tokenSupply: Double,
    val tokenUnitPriceUsd: Double,
    val tokenValueUsd: Double,
    val sha256Digest: String,
    val isAnchored: Boolean = false,
    val anchorTxHash: String? = null,
    val receiptBlock: Long? = null,
    val assetId: String = "",
    val ownerValuationWei: String = "0",
    val onChainTxHash: String? = null,
    val confirmedBlockNumber: Long? = null,
    val signerAddress: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tracked_transactions")
data class TrackedTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val txHash: String,
    val coinbaseTxId: String? = null,
    val chainId: Long = 8453L,
    val targetAddress: String,
    val assetId: Long? = null,
    val note: String = "",
    val status: String, // PENDING, CONFIRMED, REVERTED, HASH_MISSING
    val receiptBlock: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "verification_logs")
data class VerificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val inputHash: String,
    val rpcEndpoint: String,
    val rawResponse: String,
    val timestamp: Long = System.currentTimeMillis(),
    val missReason: String? = null,
    val isSuccess: Boolean = false
)

@Entity(tableName = "rpc_health_metrics")
data class RpcHealthMetricEntity(
    @PrimaryKey val endpointUrl: String,
    val endpointName: String,
    val lastSuccessfulPingAt: Long? = null,
    val lastLatencyMs: Long? = null,
    val consecutiveFailures: Int = 0,
    val gatewayTimeoutCount: Int = 0,
    val lastHttpStatus: Int? = null,
    val lastBlockNumber: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "phone_dispatch_logs")
data class PhoneDispatchLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dialedNumber: String,
    val extensionLabel: String,
    val actionType: String, // DIAL_INTENT, SMS_INTENT, AI_ROUTED
    val notes: String = "",
    val aiRoutingSummary: String? = null,
    val priority: String = "STANDARD",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_chat_messages")
data class AiChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val modeId: String,
    val modeLabel: String,
    val role: String, // "user" or "model"
    val content: String,
    val modelUsed: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "workspace_projects")
data class WorkspaceProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val moduleType: String,
    val targetNetwork: String,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "solidity_contracts")
data class SolidityContractEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val networkChainId: Long = 84532L,
    val sourceCode: String,
    val abiJson: String,
    val deployedAddress: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val category: String,
    val action: String,
    val detail: String,
    val severity: String = "INFO", // INFO, WARN, ERROR
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "finance_ledger_entries")
data class FinanceLedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entryType: String, // REVENUE, EXPENSE, TRANSFER, RESERVE
    val accountCode: String,
    val accountName: String,
    val department: String,
    val counterparty: String,
    val amountUsd: Double,
    val memo: String = "",
    val referenceCode: String = "",
    val status: String = "POSTED", // POSTED, PENDING, RECONCILED
    val entryDateMillis: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "finance_invoices")
data class FinanceInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val invoiceNumber: String,
    val clientName: String,
    val clientEmail: String = "",
    val department: String,
    val lineItemDescription: String,
    val subtotalUsd: Double,
    val taxRatePct: Double = 0.0,
    val totalUsd: Double,
    val paymentTerms: String = "Net 30",
    val status: String = "DRAFT", // DRAFT, SENT, PAID, VOID
    val issuedAt: Long = System.currentTimeMillis(),
    val dueAt: Long = System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000
)

@Entity(tableName = "finance_budgets")
data class FinanceBudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val department: String,
    val fiscalQuarter: String,
    val allocatedUsd: Double,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "muse_tasks")
data class MuseTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val domainModule: String,
    val targetRoute: String,
    val priority: String = "NORMAL", // LOW, NORMAL, HIGH, CRITICAL
    val status: String = "PLANNED", // PLANNED, IMPLEMENTED, OPERATIONAL, TESTED, VERIFIED, BLOCKED
    val requiresSentinelApproval: Boolean = false,
    val approvedByHuman: Boolean = false,
    val approverIdentity: String? = null,
    val evidenceNote: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "muse_memory")
data class MuseMemoryEntity(
    @PrimaryKey val key: String,
    val namespace: String,
    val value: String,
    val sourceModule: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "muse_governance_gates")
data class MuseGovernanceGateEntity(
    @PrimaryKey val gateKey: String,
    val gateName: String,
    val isPaused: Boolean = true,
    val reasonPaused: String = "",
    val approvedBy: String? = null,
    val approvalRationale: String? = null,
    val lastUpdatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "external_app_registry")
data class ExternalAppRegistryEntity(
    @PrimaryKey val applicationId: String,
    val applicationName: String,
    val platformOrigin: String, // LOVABLE, REPLIT, GITHUB, GITLAB, HYBRID_SYNCED
    val workspaceId: String = "",
    val projectId: String = "",
    val repositoryUrl: String = "",
    val primaryLanguage: String = "Unknown",
    val frontendFramework: String = "Unknown",
    val backendFramework: String = "Not Detected",
    val databaseTechnology: String = "None Detected",
    val authProvider: String = "Not Detected",
    val deploymentProvider: String = "Unconfigured",
    val applicationUrl: String = "",
    val lastSyncedCommit: String = "unknown",
    val lastInspectionDateMs: Long = 0L,
    val buildStatus: String = "UNKNOWN",
    val testStatus: String = "UNKNOWN",
    val securityStatus: String = "UNSCANNED",
    val ownershipPermissions: String = "read",
    val defaultBranch: String = "main",
    val healthScore: Int = 0,
    val backendCompletenessScore: Int = 0,
    val detectionSignals: String = "",
    val sourceOfTruthNote: String = "Original external app preserved as source of truth.",
    val isOriginalPreserved: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "external_app_sync_logs")
data class ExternalAppSyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val applicationId: String,
    val serviceId: String,
    val platform: String,
    val action: String,
    val status: String, // SUCCESS, WARNING, FAILED
    val commitSha: String = "",
    val detail: String,
    val auditDigest: String,
    val previousDigest: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "external_app_approvals")
data class ExternalAppApprovalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val applicationId: String,
    val applicationName: String,
    val actionType: String, // PRODUCTION_DEPLOY, DESTRUCTIVE_CHANGE, CREDENTIAL_CHANGE, FINANCIAL_OPERATION, BRANCH_MERGE, CROSS_PLATFORM_MIGRATION
    val sourcePlatform: String,
    val targetPlatform: String,
    val branchName: String = "",
    val summary: String,
    val riskLevel: String = "HIGH",
    val decisionStatus: String = "PENDING_HUMAN_REVIEW", // PENDING_HUMAN_REVIEW, APPROVED, REJECTED, EXECUTED
    val approverName: String? = null,
    val decisionRationale: String? = null,
    val auditDigest: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val decidedAtMs: Long? = null
)

