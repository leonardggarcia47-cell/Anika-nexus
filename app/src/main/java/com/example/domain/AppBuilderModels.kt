package com.example.domain

/**
 * Meta Muse v9.1 — ANIKA App Builder Connectivity Engine domain contracts.
 *
 * Service identifiers match the v9.1 Addendum verbatim:
 * - lovable.platform.adapter
 * - replit.platform.adapter
 * - anika.external.app.registry
 * - anika.app.builder.bridge
 * - anika.application.intelligence
 */
object AppBuilderServiceIds {
    const val LOVABLE_ADAPTER = "lovable.platform.adapter"
    const val REPLIT_ADAPTER = "replit.platform.adapter"
    const val UNIFIED_REGISTRY = "anika.external.app.registry"
    const val CROSS_PLATFORM_BRIDGE = "anika.app.builder.bridge"
    const val APPLICATION_INTELLIGENCE = "anika.application.intelligence"
    const val GITHUB_SYNC = "github.repository.sync"
    const val GITLAB_SYNC = "gitlab.repository.sync"
}

enum class BuilderPlatformOrigin(val label: String, val shortCode: String) {
    LOVABLE("Lovable", "LVB"),
    REPLIT("Replit", "RPL"),
    GITHUB("GitHub", "GHB"),
    GITLAB("GitLab", "GLB"),
    HYBRID_SYNCED("Hybrid (Synced)", "HYB");

    companion object {
        fun fromString(raw: String): BuilderPlatformOrigin =
            entries.find { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: GITHUB
    }
}

enum class ConnectorAuthState(val label: String) {
    DISCONNECTED("DISCONNECTED"),
    CONFIGURED_UNVERIFIED("CONFIGURED · UNVERIFIED"),
    AUTHENTICATED("AUTHENTICATED"),
    REPO_WORKFLOW_ONLY("REPO WORKFLOW ONLY"),
    AUTH_ERROR("AUTH ERROR")
}

enum class ApprovalActionType(val label: String, val defaultRisk: String) {
    PRODUCTION_DEPLOY("Production Deployment", "CRITICAL"),
    DESTRUCTIVE_CHANGE("Destructive Change", "CRITICAL"),
    CREDENTIAL_CHANGE("Credential / Secret Change", "HIGH"),
    FINANCIAL_OPERATION("Financial / Billing Operation", "CRITICAL"),
    BRANCH_MERGE("Branch Merge to Protected Ref", "HIGH"),
    CROSS_PLATFORM_MIGRATION("Cross-Platform Source Migration", "HIGH");

    companion object {
        fun fromString(raw: String): ApprovalActionType =
            entries.find { it.name.equals(raw, ignoreCase = true) } ?: PRODUCTION_DEPLOY
    }
}

enum class ApprovalDecisionStatus(val label: String) {
    PENDING_HUMAN_REVIEW("PENDING APPROVAL"),
    APPROVED("APPROVED"),
    REJECTED("REJECTED"),
    EXECUTED("EXECUTED")
}

enum class BridgeWorkflowPath(
    val title: String,
    val routeSummary: String,
    val migrationNote: String
) {
    LOVABLE_TO_REPLIT_VIA_GITHUB(
        title = "Lovable → Replit",
        routeSummary = "Lovable → GitHub → Meta Muse → Replit",
        migrationNote = "Uses Lovable GitHub two-way sync and Replit's verified GitHub/Lovable import workflow. Original Lovable project remains source of truth until approved migration."
    ),
    REPLIT_TO_LOVABLE_VIA_GITHUB(
        title = "Replit → Lovable",
        routeSummary = "Replit → GitHub → Meta Muse → Lovable",
        migrationNote = "Pushes verified Replit branch to GitHub, inspects stack compatibility (React/Vite/Tailwind/Supabase), then imports via supported GitHub connection. No undocumented direct migration assumed."
    ),
    GITHUB_TO_LOVABLE(
        title = "GitHub → Lovable",
        routeSummary = "GitHub → Meta Muse → Lovable",
        migrationNote = "Creates isolated development branch in GitHub and registers metadata for Lovable API/MCP synchronization."
    ),
    GITHUB_TO_REPLIT(
        title = "GitHub → Replit",
        routeSummary = "GitHub → Meta Muse → Replit",
        migrationNote = "Inspects repository runtime requirements (.replit / Nix modules) and prepares an approved isolated branch for Replit import."
    ),
    INSPECT_AND_BRANCH_ONLY(
        title = "Audit & Branch Only",
        routeSummary = "Origin → Meta Muse → Isolated Branch",
        migrationNote = "Read-only inspection with optional isolated review branch (muse/v91-*). Never overwrites the production branch."
    )
}

data class ConnectorStatusSnapshot(
    val serviceId: String,
    val platformName: String,
    val authState: ConnectorAuthState = ConnectorAuthState.DISCONNECTED,
    val connectionMode: String,
    val endpointUrl: String = "",
    val accountIdentity: String? = null,
    val grantedScopes: String? = null,
    val discoveredCount: Int = 0,
    val availableMcpTools: List<String> = emptyList(),
    val lastVerifiedAtMs: Long? = null,
    val maskedTokenPreview: String = "Not connected",
    val capabilitySummary: String,
    val honestStatusNote: String,
    val lastError: String? = null
)

data class DiscoveredExternalRepo(
    val externalId: String,
    val name: String,
    val fullName: String,
    val owner: String,
    val repositoryUrl: String,
    val defaultBranch: String,
    val primaryLanguage: String,
    val homepageUrl: String,
    val isPrivate: Boolean,
    val description: String,
    val permissionsSummary: String,
    val updatedAtIso: String,
    val platformHint: BuilderPlatformOrigin,
    val workspaceId: String = owner
)

data class DiscoveredSourceFile(
    val path: String,
    val sizeBytes: Long,
    val sha: String,
    val contentPreview: String? = null
)

data class RepoInspectionPayload(
    val fullName: String,
    val owner: String,
    val repoName: String,
    val repositoryUrl: String,
    val defaultBranch: String,
    val latestCommitSha: String,
    val latestCommitMessage: String,
    val primaryLanguage: String,
    val homepageUrl: String,
    val isPrivate: Boolean,
    val permissionsSummary: String,
    val buildStatus: String,
    val deploymentStatus: String,
    val deploymentUrl: String,
    val filePaths: List<String>,
    val keyFilesContent: Map<String, String>,
    val sampleSourceFiles: List<DiscoveredSourceFile>,
    val inspectedAtMs: Long = System.currentTimeMillis()
)

data class DeploymentProbeResult(
    val url: String,
    val isReachable: Boolean,
    val httpStatusCode: Int?,
    val latencyMs: Long,
    val detail: String,
    val checkedAtMs: Long = System.currentTimeMillis()
)

data class BranchCommitComparison(
    val repoFullName: String,
    val baseBranch: String,
    val headBranch: String,
    val status: String, // ahead, behind, diverged, identical
    val aheadBy: Int,
    val behindBy: Int,
    val changedFilesCount: Int,
    val sampleChangedFiles: List<String>,
    val hasPotentialConflict: Boolean,
    val summary: String
)

data class DotReplitMetadata(
    val runCommand: String? = null,
    val entrypoint: String? = null,
    val modules: List<String> = emptyList(),
    val deploymentTarget: String? = null,
    val deploymentBuild: String? = null,
    val deploymentRun: String? = null,
    val exposedPorts: List<String> = emptyList()
)

data class SecurityAuditFinding(
    val severity: String, // CRITICAL, HIGH, MEDIUM, LOW, INFO
    val ruleId: String,
    val title: String,
    val affectedPath: String,
    val remediation: String
)

data class DuplicateAppCandidate(
    val appIdA: String,
    val appNameA: String,
    val originA: String,
    val appIdB: String,
    val appNameB: String,
    val originB: String,
    val similarityScorePct: Int,
    val matchReason: String
)

data class ArchitectureIntelligenceReport(
    val detectedOrigin: BuilderPlatformOrigin,
    val detectionSignals: List<String>,
    val primaryLanguage: String,
    val frontendFramework: String,
    val backendFramework: String,
    val databaseTechnology: String,
    val authProvider: String,
    val deploymentProvider: String,
    val detectedApiEndpoints: List<String>,
    val detectedDbTables: List<String>,
    val dependencyCount: Int,
    val detectedIntegrations: List<String>,
    val dotReplitMetadata: DotReplitMetadata?,
    val securityFindings: List<SecurityAuditFinding>,
    val securityStatus: String, // VERIFIED_CLEAN, REVIEW_WARNINGS, ACTION_REQUIRED
    val testStatus: String, // DETECTED_TESTS, NO_TESTS_FOUND, CI_PASSING, CI_FAILING
    val backendCompletenessScore: Int, // 0..100
    val performanceNotes: List<String>,
    val featureGaps: List<String>,
    val upgradeRecommendations: List<String>,
    val overallHealthScore: Int // 0..100
)

data class BridgeWorkflowStep(
    val stepNumber: Int,
    val title: String,
    val detail: String,
    val status: MuseCapabilityStatus,
    val requiresHumanApproval: Boolean = false
)

data class AppBuilderAcceptanceCheck(
    val group: String, // Lovable, Replit, Shared
    val id: String,
    val requirement: String,
    val status: MuseCapabilityStatus,
    val evidence: String
)
