package com.example.data.local

import com.example.domain.ApprovalActionType
import com.example.domain.ApprovalDecisionStatus
import com.example.util.AppBuilderSecurityGuard
import com.example.util.AppPrivateAuditFileLogger
import kotlinx.coroutines.flow.Flow

/**
 * Repository abstraction for `anika.external.app.registry`, signed sync logs,
 * human approval queue, and linked Meta Muse v9.1 backlog tasks.
 */
class AppBuilderRepository(
    private val registryDao: ExternalAppRegistryDao,
    private val syncLogDao: ExternalAppSyncLogDao,
    private val approvalDao: ExternalAppApprovalDao,
    private val museTaskDao: MuseTaskDao,
    private val auditLogDao: AuditLogDao,
    private val fileAuditLogger: AppPrivateAuditFileLogger? = null
) {
    val registeredApps: Flow<List<ExternalAppRegistryEntity>> = registryDao.observeAll()
    val recentSyncLogs: Flow<List<ExternalAppSyncLogEntity>> = syncLogDao.observeRecent()
    val approvalQueue: Flow<List<ExternalAppApprovalEntity>> = approvalDao.observeAll()
    val linkedTasks: Flow<List<MuseTaskEntity>> = museTaskDao.observeAll()

    suspend fun upsertApp(entity: ExternalAppRegistryEntity) {
        registryDao.upsert(entity)
    }

    suspend fun getAppById(applicationId: String): ExternalAppRegistryEntity? =
        registryDao.getById(applicationId)

    suspend fun deleteApp(applicationId: String) {
        registryDao.deleteById(applicationId)
    }

    suspend fun updateDeploymentStatus(applicationId: String, status: String, url: String) {
        registryDao.updateDeploymentStatus(applicationId, status, url)
    }

    /**
     * Appends a hash-chained, secret-redacted audit entry to `external_app_sync_logs`,
     * global `audit_logs`, and app-private `audit.log`.
     */
    suspend fun recordSignedSyncEvent(
        applicationId: String,
        serviceId: String,
        platform: String,
        action: String,
        status: String,
        detail: String,
        commitSha: String = ""
    ): String {
        val now = System.currentTimeMillis()
        val prevDigest = syncLogDao.getLatestDigest() ?: AppBuilderSecurityGuard.GENESIS_DIGEST
        val cleanDetail = AppBuilderSecurityGuard.redactSecrets(detail).take(400)
        val digest = AppBuilderSecurityGuard.computeSignedAuditDigest(
            previousDigest = prevDigest,
            timestampMs = now,
            serviceId = serviceId,
            action = action,
            sanitizedDetail = "$applicationId|$status|$cleanDetail"
        )
        syncLogDao.insert(
            ExternalAppSyncLogEntity(
                applicationId = applicationId,
                serviceId = serviceId,
                platform = platform,
                action = action,
                status = status,
                commitSha = commitSha,
                detail = cleanDetail,
                auditDigest = digest,
                previousDigest = prevDigest,
                timestampMs = now
            )
        )
        auditLogDao.insert(
            AuditLogEntity(
                category = "APP_BUILDER_V91",
                action = action,
                detail = "[$serviceId] $cleanDetail (sha256:${digest.take(12)})",
                severity = if (status == "FAILED") "ERROR" else if (status == "WARNING") "WARN" else "INFO",
                timestamp = now
            )
        )
        fileAuditLogger?.append(
            category = "APP_BUILDER_V91",
            action = action,
            detail = "[$serviceId] $cleanDetail sha256:${digest.take(12)}",
            severity = if (status == "FAILED") "ERROR" else "INFO"
        )
        return digest
    }

    suspend fun enqueueApproval(
        applicationId: String,
        applicationName: String,
        actionType: ApprovalActionType,
        sourcePlatform: String,
        targetPlatform: String,
        branchName: String,
        summary: String
    ): Long {
        val now = System.currentTimeMillis()
        val cleanSummary = AppBuilderSecurityGuard.redactSecrets(summary).take(320)
        val prevDigest = syncLogDao.getLatestDigest() ?: AppBuilderSecurityGuard.GENESIS_DIGEST
        val digest = AppBuilderSecurityGuard.computeSignedAuditDigest(
            previousDigest = prevDigest,
            timestampMs = now,
            serviceId = "anika.app.builder.bridge",
            action = "ENQUEUE_${actionType.name}",
            sanitizedDetail = "$applicationId|$branchName|$cleanSummary"
        )
        val id = approvalDao.insert(
            ExternalAppApprovalEntity(
                applicationId = applicationId,
                applicationName = applicationName,
                actionType = actionType.name,
                sourcePlatform = sourcePlatform,
                targetPlatform = targetPlatform,
                branchName = branchName,
                summary = cleanSummary,
                riskLevel = actionType.defaultRisk,
                decisionStatus = ApprovalDecisionStatus.PENDING_HUMAN_REVIEW.name,
                auditDigest = digest,
                createdAtMs = now
            )
        )
        recordSignedSyncEvent(
            applicationId = applicationId,
            serviceId = "anika.app.builder.bridge",
            platform = targetPlatform,
            action = "APPROVAL_REQUESTED",
            status = "WARNING",
            detail = "Queued ${actionType.label} for $applicationName (${branchName.ifBlank { "no-branch" }}): $cleanSummary"
        )
        return id
    }

    suspend fun decideApproval(
        approvalId: Long,
        approved: Boolean,
        approverName: String,
        rationale: String
    ): Result<Unit> {
        val cleanApprover = approverName.trim()
        val cleanRationale = AppBuilderSecurityGuard.redactSecrets(rationale.trim())
        if (cleanApprover.length < 3) {
            return Result.failure(IllegalArgumentException("Explicit human approver name required (min 3 chars)."))
        }
        if (cleanRationale.length < 10) {
            return Result.failure(IllegalArgumentException("Decision rationale required (min 10 chars) for audit trail."))
        }
        val existing = approvalDao.getById(approvalId)
            ?: return Result.failure(IllegalArgumentException("Approval item #$approvalId not found."))
        val now = System.currentTimeMillis()
        val decision = if (approved) ApprovalDecisionStatus.APPROVED else ApprovalDecisionStatus.REJECTED
        val digest = AppBuilderSecurityGuard.computeSignedAuditDigest(
            previousDigest = existing.auditDigest,
            timestampMs = now,
            serviceId = "anika.app.builder.bridge",
            action = "DECISION_${decision.name}",
            sanitizedDetail = "${existing.applicationId}|$cleanApprover|$cleanRationale"
        )
        approvalDao.recordDecision(
            id = approvalId,
            status = decision.name,
            approver = cleanApprover,
            rationale = cleanRationale,
            digest = digest,
            decidedAtMs = now
        )
        recordSignedSyncEvent(
            applicationId = existing.applicationId,
            serviceId = "anika.app.builder.bridge",
            platform = existing.targetPlatform,
            action = "APPROVAL_${decision.name}",
            status = if (approved) "SUCCESS" else "WARNING",
            detail = "${existing.actionType} ${decision.name} by $cleanApprover: $cleanRationale"
        )
        return Result.success(Unit)
    }

    suspend fun addBacklogTask(
        title: String,
        moduleLabel: String,
        priority: String,
        requiresApproval: Boolean,
        note: String
    ): Long {
        return museTaskDao.insert(
            MuseTaskEntity(
                title = AppBuilderSecurityGuard.redactSecrets(title.trim()),
                domainModule = moduleLabel,
                targetRoute = "app_builder_command",
                priority = priority,
                status = "PLANNED",
                requiresSentinelApproval = requiresApproval,
                approvedByHuman = false,
                evidenceNote = AppBuilderSecurityGuard.redactSecrets(note.trim())
            )
        )
    }
}
