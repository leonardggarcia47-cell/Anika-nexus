package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AnikaDatabase
import com.example.data.local.AppBuilderRepository
import com.example.data.local.ExternalAppApprovalEntity
import com.example.data.local.ExternalAppRegistryEntity
import com.example.data.local.ExternalAppSyncLogEntity
import com.example.data.local.MuseTaskEntity
import com.example.domain.AppBuilderAcceptanceCheck
import com.example.domain.AppBuilderServiceIds
import com.example.domain.AppIntelligenceEngine
import com.example.domain.ApprovalActionType
import com.example.domain.ApprovalDecisionStatus
import com.example.domain.ArchitectureIntelligenceReport
import com.example.domain.BranchCommitComparison
import com.example.domain.BridgeWorkflowPath
import com.example.domain.BridgeWorkflowStep
import com.example.domain.BuilderPlatformOrigin
import com.example.domain.ConnectorAuthState
import com.example.domain.ConnectorStatusSnapshot
import com.example.domain.DeploymentProbeResult
import com.example.domain.DiscoveredExternalRepo
import com.example.domain.DiscoveredSourceFile
import com.example.domain.DuplicateAppCandidate
import com.example.network.AppBuilderHttpFactory
import com.example.network.GitHubSyncAdapter
import com.example.network.GitLabSyncAdapter
import com.example.network.LovablePlatformAdapter
import com.example.network.ReplitPlatformAdapter
import com.example.ui.screens.GeminiFailoverHelper
import com.example.util.AppBuilderCredentialVault
import com.example.util.AppBuilderSecurityGuard
import com.example.util.AppPrivateAuditFileLogger
import com.example.util.CredentialProviderKey
import com.google.firebase.ai.type.ThinkingLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppBuilderUiState(
    val selectedTab: Int = 0,
    val selectedOriginFilter: BuilderPlatformOrigin? = null,
    val isBusy: Boolean = false,
    val busyLabel: String = "",
    val vaultEncryptedByKeystore: Boolean = false,
    val lovableStatus: ConnectorStatusSnapshot = defaultLovableStatus(),
    val replitStatus: ConnectorStatusSnapshot = defaultReplitStatus(),
    val githubStatus: ConnectorStatusSnapshot = defaultGitHubStatus(),
    val gitlabStatus: ConnectorStatusSnapshot = defaultGitLabStatus(),
    val discoveredRepos: List<DiscoveredExternalRepo> = emptyList(),
    val registeredApps: List<ExternalAppRegistryEntity> = emptyList(),
    val selectedAppId: String? = null,
    val intelligenceByAppId: Map<String, ArchitectureIntelligenceReport> = emptyMap(),
    val sampleFilesByAppId: Map<String, List<DiscoveredSourceFile>> = emptyMap(),
    val viewedFilePath: String? = null,
    val viewedFileContent: String? = null,
    val lastDeploymentProbe: DeploymentProbeResult? = null,
    val lastCommitComparison: BranchCommitComparison? = null,
    val selectedBridgePath: BridgeWorkflowPath = BridgeWorkflowPath.LOVABLE_TO_REPLIT_VIA_GITHUB,
    val lastCreatedBranchByAppId: Map<String, String> = emptyMap(),
    val syncLogs: List<ExternalAppSyncLogEntity> = emptyList(),
    val approvals: List<ExternalAppApprovalEntity> = emptyList(),
    val backlogTasks: List<MuseTaskEntity> = emptyList(),
    val aiUpgradePlan: String? = null,
    val isGeneratingAiPlan: Boolean = false,
    val exportReportMarkdown: String? = null,
    val replitConnectorSpecMarkdown: String? = null,
    val hasComparedCommits: Boolean = false,
    val hasProbedDeployment: Boolean = false,
    val hasInspectedSourceFile: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
) {
    val allConnectors: List<ConnectorStatusSnapshot>
        get() = listOf(lovableStatus, replitStatus, githubStatus, gitlabStatus)

    val selectedApp: ExternalAppRegistryEntity?
        get() = registeredApps.firstOrNull { it.applicationId == selectedAppId }
            ?: registeredApps.firstOrNull()

    val selectedIntelligence: ArchitectureIntelligenceReport?
        get() = selectedApp?.let { intelligenceByAppId[it.applicationId] }

    val duplicates: List<DuplicateAppCandidate>
        get() = AppIntelligenceEngine.detectDuplicateApps(registeredApps)

    val pendingApprovalCount: Int
        get() = approvals.count { it.decisionStatus == ApprovalDecisionStatus.PENDING_HUMAN_REVIEW.name }

    val averageHealthScore: Int
        get() {
            val scored = registeredApps.filter { it.healthScore > 0 }
            return if (scored.isEmpty()) 0 else scored.sumOf { it.healthScore } / scored.size
        }

    val bridgeSteps: List<BridgeWorkflowStep>
        get() {
            val app = selectedApp
            val appApprovals = approvals.filter { app != null && it.applicationId == app.applicationId }
            return AppIntelligenceEngine.build12StepBridgeWorkflow(
                selectedApp = app,
                path = selectedBridgePath,
                hasFetchedSource = app != null && (!sampleFilesByAppId[app.applicationId].isNullOrEmpty() || hasInspectedSourceFile),
                createdBranchName = app?.let { lastCreatedBranchByAppId[it.applicationId] },
                hasPendingApproval = appApprovals.any { it.decisionStatus == ApprovalDecisionStatus.PENDING_HUMAN_REVIEW.name },
                hasApprovedRelease = appApprovals.any { it.decisionStatus == ApprovalDecisionStatus.APPROVED.name }
            )
        }

    val acceptanceMatrix: List<AppBuilderAcceptanceCheck>
        get() = AppIntelligenceEngine.evaluateAcceptanceMatrix(
            lovableStatus = lovableStatus,
            replitStatus = replitStatus,
            githubStatus = githubStatus,
            apps = registeredApps,
            hasComparedCommits = hasComparedCommits,
            hasProbedDeployment = hasProbedDeployment,
            hasInspectedSourceFile = hasInspectedSourceFile
        )
}

private fun defaultLovableStatus() = ConnectorStatusSnapshot(
    serviceId = AppBuilderServiceIds.LOVABLE_ADAPTER,
    platformName = "Lovable",
    authState = ConnectorAuthState.DISCONNECTED,
    connectionMode = "Official API / MCP + GitHub Sync",
    capabilitySummary = "Workspace discovery, project inventory, agent tasks, diffs, deployment & Supabase inspection.",
    honestStatusNote = "Not yet authorized. Enter your Lovable HTTPS MCP/API endpoint + token, or discover synced Lovable projects via GitHub."
)

private fun defaultReplitStatus() = ConnectorStatusSnapshot(
    serviceId = AppBuilderServiceIds.REPLIT_ADAPTER,
    platformName = "Replit",
    authState = ConnectorAuthState.REPO_WORKFLOW_ONLY,
    connectionMode = "Authenticated Git Workflow + Optional Official MCP",
    capabilitySummary = ".replit / replit.nix runtime parsing, GitHub/GitLab import-export, live *.replit.app probes, agent/storage inventory.",
    honestStatusNote = "No direct undocumented Replit connector is called. Uses verified GitHub/GitLab repo workflow (or user-provided official MCP endpoint)."
)

private fun defaultGitHubStatus() = ConnectorStatusSnapshot(
    serviceId = AppBuilderServiceIds.GITHUB_SYNC,
    platformName = "GitHub",
    authState = ConnectorAuthState.DISCONNECTED,
    connectionMode = "REST API v3 (api.github.com)",
    endpointUrl = GitHubSyncAdapter.API_BASE,
    capabilitySummary = "Shared two-way source sync, tree/file inspection, Actions CI status, commit compare, isolated muse/v91-* branching.",
    honestStatusNote = "Connect a least-privilege PAT for private repos & branching, or inspect any public repo without a token."
)

private fun defaultGitLabStatus() = ConnectorStatusSnapshot(
    serviceId = AppBuilderServiceIds.GITLAB_SYNC,
    platformName = "GitLab",
    authState = ConnectorAuthState.DISCONNECTED,
    connectionMode = "REST API v4 (alternative sync)",
    endpointUrl = GitLabSyncAdapter.DEFAULT_API_BASE,
    capabilitySummary = "Alternative Git repository synchronization, project discovery, and membership inventory.",
    honestStatusNote = "Optional alternative source sync. Connect a read_api/api Personal Access Token."
)

private data class LocalEphemeralState(
    val selectedTab: Int = 0,
    val selectedOriginFilter: BuilderPlatformOrigin? = null,
    val isBusy: Boolean = false,
    val busyLabel: String = "",
    val vaultEncrypted: Boolean = false,
    val lovableStatus: ConnectorStatusSnapshot = defaultLovableStatus(),
    val replitStatus: ConnectorStatusSnapshot = defaultReplitStatus(),
    val githubStatus: ConnectorStatusSnapshot = defaultGitHubStatus(),
    val gitlabStatus: ConnectorStatusSnapshot = defaultGitLabStatus(),
    val discoveredRepos: List<DiscoveredExternalRepo> = emptyList(),
    val selectedAppId: String? = null,
    val intelligenceByAppId: Map<String, ArchitectureIntelligenceReport> = emptyMap(),
    val sampleFilesByAppId: Map<String, List<DiscoveredSourceFile>> = emptyMap(),
    val viewedFilePath: String? = null,
    val viewedFileContent: String? = null,
    val lastDeploymentProbe: DeploymentProbeResult? = null,
    val lastCommitComparison: BranchCommitComparison? = null,
    val selectedBridgePath: BridgeWorkflowPath = BridgeWorkflowPath.LOVABLE_TO_REPLIT_VIA_GITHUB,
    val lastCreatedBranchByAppId: Map<String, String> = emptyMap(),
    val aiUpgradePlan: String? = null,
    val isGeneratingAiPlan: Boolean = false,
    val exportReportMarkdown: String? = null,
    val replitConnectorSpecMarkdown: String? = null,
    val hasComparedCommits: Boolean = false,
    val hasProbedDeployment: Boolean = false,
    val hasInspectedSourceFile: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class AppBuilderViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AnikaDatabase.getInstance(application)
    private val fileAuditLogger = AppPrivateAuditFileLogger(application)
    private val repository = AppBuilderRepository(
        registryDao = db.externalAppRegistryDao(),
        syncLogDao = db.externalAppSyncLogDao(),
        approvalDao = db.externalAppApprovalDao(),
        museTaskDao = db.museTaskDao(),
        auditLogDao = db.auditLogDao(),
        fileAuditLogger = fileAuditLogger
    )
    private val vault = AppBuilderCredentialVault(application)
    private val githubAdapter = GitHubSyncAdapter()
    private val gitlabAdapter = GitLabSyncAdapter()
    private val lovableAdapter = LovablePlatformAdapter(githubAdapter)
    private val replitAdapter = ReplitPlatformAdapter(githubAdapter)

    private val local = MutableStateFlow(LocalEphemeralState(vaultEncrypted = vault.isKeystoreEncrypted()))

    val uiState: StateFlow<AppBuilderUiState> = combine(
        local,
        repository.registeredApps,
        repository.recentSyncLogs,
        repository.approvalQueue,
        repository.linkedTasks
    ) { st, apps, logs, approvals, tasks ->
        AppBuilderUiState(
            selectedTab = st.selectedTab,
            selectedOriginFilter = st.selectedOriginFilter,
            isBusy = st.isBusy,
            busyLabel = st.busyLabel,
            vaultEncryptedByKeystore = st.vaultEncrypted,
            lovableStatus = st.lovableStatus,
            replitStatus = st.replitStatus,
            githubStatus = st.githubStatus,
            gitlabStatus = st.gitlabStatus,
            discoveredRepos = st.discoveredRepos,
            registeredApps = apps,
            selectedAppId = st.selectedAppId,
            intelligenceByAppId = st.intelligenceByAppId,
            sampleFilesByAppId = st.sampleFilesByAppId,
            viewedFilePath = st.viewedFilePath,
            viewedFileContent = st.viewedFileContent,
            lastDeploymentProbe = st.lastDeploymentProbe,
            lastCommitComparison = st.lastCommitComparison,
            selectedBridgePath = st.selectedBridgePath,
            lastCreatedBranchByAppId = st.lastCreatedBranchByAppId,
            syncLogs = logs,
            approvals = approvals,
            backlogTasks = tasks.filter { it.targetRoute == "app_builder_command" || it.domainModule.contains("App Builder", true) },
            aiUpgradePlan = st.aiUpgradePlan,
            isGeneratingAiPlan = st.isGeneratingAiPlan,
            exportReportMarkdown = st.exportReportMarkdown,
            replitConnectorSpecMarkdown = st.replitConnectorSpecMarkdown,
            hasComparedCommits = st.hasComparedCommits,
            hasProbedDeployment = st.hasProbedDeployment,
            hasInspectedSourceFile = st.hasInspectedSourceFile,
            errorMessage = st.errorMessage,
            infoMessage = st.infoMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppBuilderUiState())

    init {
        refreshConnectorPreviewsFromVault()
    }

    private fun refreshConnectorPreviewsFromVault() {
        val ghPreview = vault.getMaskedPreview(CredentialProviderKey.GITHUB_TOKEN)
        val glPreview = vault.getMaskedPreview(CredentialProviderKey.GITLAB_TOKEN)
        val glUrl = vault.getEndpointUrl(CredentialProviderKey.GITLAB_BASE_URL, GitLabSyncAdapter.DEFAULT_API_BASE)
        val lvPreview = vault.getMaskedPreview(CredentialProviderKey.LOVABLE_TOKEN)
        val lvUrl = vault.getEndpointUrl(CredentialProviderKey.LOVABLE_ENDPOINT)
        val rpPreview = vault.getMaskedPreview(CredentialProviderKey.REPLIT_MCP_TOKEN)
        val rpUrl = vault.getEndpointUrl(CredentialProviderKey.REPLIT_MCP_ENDPOINT)

        local.update { s ->
            s.copy(
                githubStatus = s.githubStatus.copy(
                    maskedTokenPreview = ghPreview,
                    authState = if (vault.hasSecret(CredentialProviderKey.GITHUB_TOKEN) && s.githubStatus.authState == ConnectorAuthState.DISCONNECTED)
                        ConnectorAuthState.CONFIGURED_UNVERIFIED else s.githubStatus.authState
                ),
                gitlabStatus = s.gitlabStatus.copy(
                    endpointUrl = glUrl,
                    maskedTokenPreview = glPreview,
                    authState = if (vault.hasSecret(CredentialProviderKey.GITLAB_TOKEN) && s.gitlabStatus.authState == ConnectorAuthState.DISCONNECTED)
                        ConnectorAuthState.CONFIGURED_UNVERIFIED else s.gitlabStatus.authState
                ),
                lovableStatus = s.lovableStatus.copy(
                    endpointUrl = lvUrl,
                    maskedTokenPreview = lvPreview,
                    authState = if (vault.hasSecret(CredentialProviderKey.LOVABLE_TOKEN) && lvUrl.isNotBlank() && s.lovableStatus.authState == ConnectorAuthState.DISCONNECTED)
                        ConnectorAuthState.CONFIGURED_UNVERIFIED else s.lovableStatus.authState
                ),
                replitStatus = s.replitStatus.copy(
                    endpointUrl = rpUrl,
                    maskedTokenPreview = rpPreview
                )
            )
        }
    }

    fun selectTab(index: Int) = local.update { it.copy(selectedTab = index) }
    fun selectOriginFilter(origin: BuilderPlatformOrigin?) = local.update { it.copy(selectedOriginFilter = origin) }
    fun selectApp(applicationId: String) = local.update {
        it.copy(selectedAppId = applicationId, viewedFilePath = null, viewedFileContent = null, aiUpgradePlan = null)
    }
    fun selectBridgePath(path: BridgeWorkflowPath) = local.update { it.copy(selectedBridgePath = path) }
    fun dismissFileViewer() = local.update { it.copy(viewedFilePath = null, viewedFileContent = null) }
    fun openReplitConnectorSpec() {
        val current = uiState.value
        val replitApps = current.registeredApps.filter {
            it.platformOrigin == BuilderPlatformOrigin.REPLIT.name ||
                it.platformOrigin == BuilderPlatformOrigin.HYBRID_SYNCED.name
        }
        val spec = AppIntelligenceEngine.buildReplitConnectorSpecification(
            replitStatus = current.replitStatus,
            githubStatus = current.githubStatus,
            replitApps = replitApps
        )
        local.update { it.copy(replitConnectorSpecMarkdown = spec) }
    }
    fun dismissReplitConnectorSpec() = local.update { it.copy(replitConnectorSpecMarkdown = null) }
    fun clearMessages() = local.update { it.copy(errorMessage = null, infoMessage = null) }

    fun connectAndVerifyGitHub(tokenInput: String) {
        viewModelScope.launch {
            val tokenToUse = tokenInput.trim().ifBlank { vault.getSecret(CredentialProviderKey.GITHUB_TOKEN).orEmpty() }
            if (tokenToUse.isBlank()) {
                local.update { it.copy(errorMessage = "Enter a GitHub PAT / OAuth token to verify.") }
                return@launch
            }
            vault.storeSecret(CredentialProviderKey.GITHUB_TOKEN, tokenToUse)
            local.update { it.copy(isBusy = true, busyLabel = "Verifying GitHub API v3 token...") }
            val result = githubAdapter.verifyAuth(tokenToUse)
            result.onSuccess { auth ->
                val now = System.currentTimeMillis()
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        githubStatus = s.githubStatus.copy(
                            authState = ConnectorAuthState.AUTHENTICATED,
                            accountIdentity = "@${auth.login}",
                            grantedScopes = auth.scopes,
                            lastVerifiedAtMs = now,
                            maskedTokenPreview = vault.getMaskedPreview(CredentialProviderKey.GITHUB_TOKEN),
                            honestStatusNote = "Authenticated as @${auth.login} (${auth.publicRepos} public, ${auth.privateRepos} private repos).",
                            lastError = null
                        ),
                        infoMessage = "GitHub authenticated as @${auth.login}."
                    )
                }
                repository.recordSignedSyncEvent(
                    applicationId = "CONNECTOR_GITHUB",
                    serviceId = AppBuilderServiceIds.GITHUB_SYNC,
                    platform = "GITHUB",
                    action = "AUTH_VERIFIED",
                    status = "SUCCESS",
                    detail = "Verified GitHub account @${auth.login} (scopes: ${auth.scopes})."
                )
            }.onFailure { err ->
                val msg = AppBuilderSecurityGuard.redactSecrets(err.message ?: "GitHub auth failed")
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        githubStatus = s.githubStatus.copy(
                            authState = ConnectorAuthState.AUTH_ERROR,
                            maskedTokenPreview = vault.getMaskedPreview(CredentialProviderKey.GITHUB_TOKEN),
                            lastError = msg
                        ),
                        errorMessage = msg
                    )
                }
            }
        }
    }

    fun disconnectProvider(platform: String) {
        viewModelScope.launch {
            when (platform.uppercase()) {
                "GITHUB" -> {
                    vault.clear(CredentialProviderKey.GITHUB_TOKEN)
                    local.update { it.copy(githubStatus = defaultGitHubStatus(), infoMessage = "GitHub token removed from vault.") }
                }
                "GITLAB" -> {
                    vault.clear(CredentialProviderKey.GITLAB_TOKEN)
                    local.update { it.copy(gitlabStatus = defaultGitLabStatus(), infoMessage = "GitLab token removed from vault.") }
                }
                "LOVABLE" -> {
                    vault.clear(CredentialProviderKey.LOVABLE_TOKEN)
                    vault.clear(CredentialProviderKey.LOVABLE_ENDPOINT)
                    local.update { it.copy(lovableStatus = defaultLovableStatus(), infoMessage = "Lovable credentials removed from vault.") }
                }
                "REPLIT" -> {
                    vault.clear(CredentialProviderKey.REPLIT_MCP_TOKEN)
                    vault.clear(CredentialProviderKey.REPLIT_MCP_ENDPOINT)
                    local.update { it.copy(replitStatus = defaultReplitStatus(), infoMessage = "Replit MCP token removed; repository workflow retained.") }
                }
            }
            repository.recordSignedSyncEvent(
                applicationId = "CONNECTOR_$platform",
                serviceId = "anika.credential.vault",
                platform = platform,
                action = "CREDENTIAL_CLEARED",
                status = "INFO",
                detail = "Operator revoked locally stored credential for $platform."
            )
        }
    }

    fun connectAndVerifyLovableMcp(endpointUrl: String, tokenInput: String) {
        viewModelScope.launch {
            val savedUrl = vault.storeEndpointUrl(CredentialProviderKey.LOVABLE_ENDPOINT, endpointUrl)
            if (savedUrl.isFailure) {
                local.update { it.copy(errorMessage = savedUrl.exceptionOrNull()?.message) }
                return@launch
            }
            val url = savedUrl.getOrThrow()
            val token = tokenInput.trim().ifBlank { vault.getSecret(CredentialProviderKey.LOVABLE_TOKEN).orEmpty() }
            if (url.isBlank() || token.isBlank()) {
                local.update { it.copy(errorMessage = "Provide both a valid HTTPS Lovable API/MCP URL and Bearer token.") }
                return@launch
            }
            vault.storeSecret(CredentialProviderKey.LOVABLE_TOKEN, token)
            local.update { it.copy(isBusy = true, busyLabel = "Handshaking with Lovable MCP endpoint...") }
            val result = lovableAdapter.verifyMcpConnection(url, token)
            result.onSuccess { hs ->
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        lovableStatus = s.lovableStatus.copy(
                            authState = ConnectorAuthState.AUTHENTICATED,
                            endpointUrl = url,
                            accountIdentity = hs.serverName,
                            availableMcpTools = hs.toolNames,
                            lastVerifiedAtMs = System.currentTimeMillis(),
                            maskedTokenPreview = vault.getMaskedPreview(CredentialProviderKey.LOVABLE_TOKEN),
                            honestStatusNote = "MCP ${hs.protocolVersion} connected (${hs.toolNames.size} tools, ${hs.latencyMs} ms).",
                            lastError = null
                        ),
                        infoMessage = "Lovable MCP verified: ${hs.toolNames.size} tools exposed."
                    )
                }
                repository.recordSignedSyncEvent(
                    applicationId = "CONNECTOR_LOVABLE",
                    serviceId = AppBuilderServiceIds.LOVABLE_ADAPTER,
                    platform = "LOVABLE",
                    action = "MCP_HANDSHAKE_OK",
                    status = "SUCCESS",
                    detail = "Connected to ${hs.serverName}; ${hs.toolNames.size} tools discovered."
                )
            }.onFailure { err ->
                val msg = AppBuilderSecurityGuard.redactSecrets(err.message ?: "Lovable MCP handshake failed")
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        lovableStatus = s.lovableStatus.copy(
                            authState = ConnectorAuthState.AUTH_ERROR,
                            endpointUrl = url,
                            maskedTokenPreview = vault.getMaskedPreview(CredentialProviderKey.LOVABLE_TOKEN),
                            honestStatusNote = "Direct MCP call failed. You can still discover Lovable projects via GitHub sync.",
                            lastError = msg
                        ),
                        errorMessage = msg
                    )
                }
            }
        }
    }

    fun connectAndVerifyReplitMcp(endpointUrl: String, tokenInput: String) {
        viewModelScope.launch {
            val savedUrl = vault.storeEndpointUrl(CredentialProviderKey.REPLIT_MCP_ENDPOINT, endpointUrl)
            if (savedUrl.isFailure) {
                local.update { it.copy(errorMessage = savedUrl.exceptionOrNull()?.message) }
                return@launch
            }
            val url = savedUrl.getOrThrow()
            val token = tokenInput.trim().ifBlank { vault.getSecret(CredentialProviderKey.REPLIT_MCP_TOKEN).orEmpty() }
            if (url.isBlank() || token.isBlank()) {
                local.update { it.copy(errorMessage = "Provide a verified HTTPS Replit MCP endpoint + token, or use the GitHub repository workflow.") }
                return@launch
            }
            vault.storeSecret(CredentialProviderKey.REPLIT_MCP_TOKEN, token)
            local.update { it.copy(isBusy = true, busyLabel = "Checking official Replit MCP endpoint...") }
            val result = replitAdapter.verifyOfficialMcpIfConfigured(url, token)
            result.onSuccess { hs ->
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        replitStatus = s.replitStatus.copy(
                            authState = ConnectorAuthState.AUTHENTICATED,
                            endpointUrl = url,
                            accountIdentity = hs.serverName,
                            availableMcpTools = hs.toolNames,
                            lastVerifiedAtMs = System.currentTimeMillis(),
                            maskedTokenPreview = vault.getMaskedPreview(CredentialProviderKey.REPLIT_MCP_TOKEN),
                            honestStatusNote = "Official MCP ${hs.protocolVersion} verified (${hs.toolNames.size} tools, ${hs.latencyMs} ms).",
                            lastError = null
                        ),
                        infoMessage = "Replit MCP verified (${hs.toolNames.size} tools)."
                    )
                }
            }.onFailure { err ->
                val msg = AppBuilderSecurityGuard.redactSecrets(err.message ?: "Replit MCP check failed")
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        replitStatus = s.replitStatus.copy(
                            authState = ConnectorAuthState.REPO_WORKFLOW_ONLY,
                            endpointUrl = url,
                            maskedTokenPreview = vault.getMaskedPreview(CredentialProviderKey.REPLIT_MCP_TOKEN),
                            honestStatusNote = "Direct MCP unavailable ($msg). Using honest GitHub/GitLab repository workflow.",
                            lastError = msg
                        ),
                        errorMessage = msg
                    )
                }
            }
        }
    }

    fun connectAndVerifyGitLab(baseUrl: String, tokenInput: String) {
        viewModelScope.launch {
            val saved = vault.storeEndpointUrl(
                CredentialProviderKey.GITLAB_BASE_URL,
                baseUrl.ifBlank { GitLabSyncAdapter.DEFAULT_API_BASE }
            )
            if (saved.isFailure) {
                local.update { it.copy(errorMessage = saved.exceptionOrNull()?.message) }
                return@launch
            }
            val token = tokenInput.trim().ifBlank { vault.getSecret(CredentialProviderKey.GITLAB_TOKEN).orEmpty() }
            if (token.isBlank()) {
                local.update { it.copy(errorMessage = "Enter a GitLab Personal Access Token.") }
                return@launch
            }
            vault.storeSecret(CredentialProviderKey.GITLAB_TOKEN, token)
            local.update { it.copy(isBusy = true, busyLabel = "Verifying GitLab API v4...") }
            gitlabAdapter.verifyAuth(saved.getOrThrow(), token).onSuccess { username ->
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        gitlabStatus = s.gitlabStatus.copy(
                            authState = ConnectorAuthState.AUTHENTICATED,
                            endpointUrl = saved.getOrThrow(),
                            accountIdentity = "@$username",
                            lastVerifiedAtMs = System.currentTimeMillis(),
                            maskedTokenPreview = vault.getMaskedPreview(CredentialProviderKey.GITLAB_TOKEN),
                            honestStatusNote = "Authenticated on GitLab as @$username.",
                            lastError = null
                        ),
                        infoMessage = "GitLab connected as @$username."
                    )
                }
            }.onFailure { err ->
                val msg = AppBuilderSecurityGuard.redactSecrets(err.message ?: "GitLab auth failed")
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        gitlabStatus = s.gitlabStatus.copy(authState = ConnectorAuthState.AUTH_ERROR, lastError = msg),
                        errorMessage = msg
                    )
                }
            }
        }
    }

    fun discoverGitHubRepos(publicOwnerOrBlank: String) {
        viewModelScope.launch {
            val token = vault.getSecret(CredentialProviderKey.GITHUB_TOKEN)
            val owner = publicOwnerOrBlank.trim().ifBlank { null }
            local.update { it.copy(isBusy = true, busyLabel = "Discovering GitHub repositories...") }
            githubAdapter.discoverRepositories(token, owner).onSuccess { repos ->
                val lvCount = repos.count { it.platformHint == BuilderPlatformOrigin.LOVABLE || it.platformHint == BuilderPlatformOrigin.HYBRID_SYNCED }
                val rpCount = repos.count { it.platformHint == BuilderPlatformOrigin.REPLIT || it.platformHint == BuilderPlatformOrigin.HYBRID_SYNCED }
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        discoveredRepos = repos,
                        githubStatus = s.githubStatus.copy(discoveredCount = repos.size),
                        lovableStatus = s.lovableStatus.copy(discoveredCount = maxOf(s.lovableStatus.discoveredCount, lvCount)),
                        replitStatus = s.replitStatus.copy(discoveredCount = maxOf(s.replitStatus.discoveredCount, rpCount)),
                        infoMessage = "Discovered ${repos.size} repository(s) ($lvCount Lovable hint, $rpCount Replit hint)."
                    )
                }
                repository.recordSignedSyncEvent(
                    applicationId = "DISCOVERY_GITHUB",
                    serviceId = AppBuilderServiceIds.GITHUB_SYNC,
                    platform = "GITHUB",
                    action = "REPO_DISCOVERY",
                    status = "SUCCESS",
                    detail = "Discovered ${repos.size} GitHub repositories (owner filter: ${owner ?: "authenticated-user"})."
                )
            }.onFailure { err ->
                local.update { it.copy(isBusy = false, errorMessage = AppBuilderSecurityGuard.redactSecrets(err.message ?: "Discovery failed")) }
            }
        }
    }

    fun discoverLovableSyncedRepos(publicOwnerOrBlank: String) {
        viewModelScope.launch {
            val token = vault.getSecret(CredentialProviderKey.GITHUB_TOKEN)
            val owner = publicOwnerOrBlank.trim().ifBlank { null }
            local.update { it.copy(isBusy = true, busyLabel = "Scanning GitHub for Lovable-synced projects...") }
            lovableAdapter.discoverViaGitHubSync(token, owner).onSuccess { repos ->
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        discoveredRepos = repos,
                        lovableStatus = s.lovableStatus.copy(discoveredCount = repos.size),
                        infoMessage = if (repos.isNotEmpty()) {
                            "Found ${repos.size} Lovable-synced repository(s). Tap Import to add to ANIKA NEXUS."
                        } else {
                            "0 repositories matched Lovable metadata hints. Connect Lovable MCP or run a full GitHub scan to inspect repos directly."
                        }
                    )
                }
                repository.recordSignedSyncEvent(
                    applicationId = "DISCOVERY_LOVABLE",
                    serviceId = AppBuilderServiceIds.LOVABLE_ADAPTER,
                    platform = "LOVABLE",
                    action = "LOVABLE_INVENTORY_SCAN",
                    status = "SUCCESS",
                    detail = "Scanned GitHub sync for Lovable projects: ${repos.size} matched."
                )
            }.onFailure { err ->
                local.update { it.copy(isBusy = false, errorMessage = AppBuilderSecurityGuard.redactSecrets(err.message ?: "Lovable inventory scan failed")) }
            }
        }
    }

    fun discoverReplitWorkflowRepos(publicOwnerOrBlank: String) {
        viewModelScope.launch {
            val token = vault.getSecret(CredentialProviderKey.GITHUB_TOKEN)
            val owner = publicOwnerOrBlank.trim().ifBlank { null }
            local.update { it.copy(isBusy = true, busyLabel = "Scanning GitHub for Replit workflow repos...") }
            replitAdapter.discoverViaGitHubWorkflow(token, owner).onSuccess { repos ->
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        discoveredRepos = repos,
                        replitStatus = s.replitStatus.copy(discoveredCount = repos.size),
                        infoMessage = if (repos.isNotEmpty()) {
                            "Found ${repos.size} Replit-origin repository(s). Tap Import to parse .replit & dependencies."
                        } else {
                            "0 repositories matched Replit metadata hints. Paste any repo URL above to inspect .replit / replit.nix directly."
                        }
                    )
                }
                repository.recordSignedSyncEvent(
                    applicationId = "DISCOVERY_REPLIT",
                    serviceId = AppBuilderServiceIds.REPLIT_ADAPTER,
                    platform = "REPLIT",
                    action = "REPLIT_INVENTORY_SCAN",
                    status = "SUCCESS",
                    detail = "Scanned GitHub workflow for Replit projects: ${repos.size} matched."
                )
            }.onFailure { err ->
                local.update { it.copy(isBusy = false, errorMessage = AppBuilderSecurityGuard.redactSecrets(err.message ?: "Replit repo scan failed")) }
            }
        }
    }

    fun invokeLovableMcpTool(toolName: String) {
        viewModelScope.launch {
            val url = vault.getEndpointUrl(CredentialProviderKey.LOVABLE_ENDPOINT)
            val token = vault.getSecret(CredentialProviderKey.LOVABLE_TOKEN).orEmpty()
            if (url.isBlank() || token.isBlank()) {
                local.update { it.copy(errorMessage = "Verify Lovable MCP endpoint and token before invoking tools.") }
                return@launch
            }
            local.update { it.copy(isBusy = true, busyLabel = "Calling Lovable MCP tool: $toolName...") }
            lovableAdapter.invokeMcpTool(url, token, toolName).onSuccess { output ->
                local.update {
                    it.copy(
                        isBusy = false,
                        viewedFilePath = "Lovable MCP · $toolName (redacted)",
                        viewedFileContent = output,
                        infoMessage = "Executed Lovable MCP tool '$toolName'."
                    )
                }
                repository.recordSignedSyncEvent(
                    applicationId = "CONNECTOR_LOVABLE",
                    serviceId = AppBuilderServiceIds.LOVABLE_ADAPTER,
                    platform = "LOVABLE",
                    action = "MCP_TOOL_CALL",
                    status = "SUCCESS",
                    detail = "Invoked Lovable MCP tool '$toolName' (output redacted)."
                )
            }.onFailure { err ->
                local.update { it.copy(isBusy = false, errorMessage = AppBuilderSecurityGuard.redactSecrets(err.message ?: "MCP tool call failed")) }
            }
        }
    }

    fun invokeReplitMcpTool(toolName: String) {
        viewModelScope.launch {
            val url = vault.getEndpointUrl(CredentialProviderKey.REPLIT_MCP_ENDPOINT)
            val token = vault.getSecret(CredentialProviderKey.REPLIT_MCP_TOKEN).orEmpty()
            if (url.isBlank() || token.isBlank()) {
                local.update { it.copy(errorMessage = "Configure an official Replit MCP endpoint and token first.") }
                return@launch
            }
            local.update { it.copy(isBusy = true, busyLabel = "Calling Replit MCP tool: $toolName...") }
            replitAdapter.invokeOfficialMcpTool(url, token, toolName).onSuccess { output ->
                local.update {
                    it.copy(
                        isBusy = false,
                        viewedFilePath = "Replit MCP · $toolName (redacted)",
                        viewedFileContent = output,
                        infoMessage = "Executed Replit MCP tool '$toolName'."
                    )
                }
                repository.recordSignedSyncEvent(
                    applicationId = "CONNECTOR_REPLIT",
                    serviceId = AppBuilderServiceIds.REPLIT_ADAPTER,
                    platform = "REPLIT",
                    action = "MCP_TOOL_CALL",
                    status = "SUCCESS",
                    detail = "Invoked Replit MCP tool '$toolName' (output redacted)."
                )
            }.onFailure { err ->
                local.update { it.copy(isBusy = false, errorMessage = AppBuilderSecurityGuard.redactSecrets(err.message ?: "MCP tool call failed")) }
            }
        }
    }

    fun discoverGitLabProjects() {
        viewModelScope.launch {
            val token = vault.getSecret(CredentialProviderKey.GITLAB_TOKEN).orEmpty()
            val url = vault.getEndpointUrl(CredentialProviderKey.GITLAB_BASE_URL, GitLabSyncAdapter.DEFAULT_API_BASE)
            local.update { it.copy(isBusy = true, busyLabel = "Discovering GitLab projects...") }
            gitlabAdapter.discoverProjects(url, token).onSuccess { projects ->
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        discoveredRepos = (projects + s.discoveredRepos).distinctBy { it.repositoryUrl },
                        gitlabStatus = s.gitlabStatus.copy(discoveredCount = projects.size),
                        infoMessage = "Discovered ${projects.size} GitLab project(s)."
                    )
                }
            }.onFailure { err ->
                local.update { it.copy(isBusy = false, errorMessage = AppBuilderSecurityGuard.redactSecrets(err.message ?: "GitLab discovery failed")) }
            }
        }
    }

    /**
     * Inspects a real GitHub repository (URL or `owner/repo`), runs `anika.application.intelligence`,
     * and registers/updates it in `anika.external.app.registry` without modifying the remote app.
     */
    fun inspectAndRegisterGitHubRepo(rawRepoInput: String, originOverride: BuilderPlatformOrigin? = null) {
        viewModelScope.launch {
            val parsed = GitHubSyncAdapter.parseOwnerAndRepo(rawRepoInput)
            if (parsed == null) {
                local.update { it.copy(errorMessage = "Enter a valid GitHub URL or 'owner/repo' (e.g., leonardggarcia47-cell/Anika-inc).") }
                return@launch
            }
            val (owner, repo) = parsed
            val token = vault.getSecret(CredentialProviderKey.GITHUB_TOKEN)
            local.update { it.copy(isBusy = true, busyLabel = "Inspecting $owner/$repo architecture & tree...") }

            githubAdapter.inspectRepository(owner, repo, token).onSuccess { payload ->
                val report = AppIntelligenceEngine.analyzeRepository(payload)
                val finalOrigin = originOverride ?: report.detectedOrigin
                val appId = "gh_${owner.lowercase()}_${repo.lowercase()}"
                val entity = ExternalAppRegistryEntity(
                    applicationId = appId,
                    applicationName = payload.repoName,
                    platformOrigin = finalOrigin.name,
                    workspaceId = payload.owner,
                    projectId = payload.fullName,
                    repositoryUrl = payload.repositoryUrl,
                    primaryLanguage = report.primaryLanguage,
                    frontendFramework = report.frontendFramework,
                    backendFramework = report.backendFramework,
                    databaseTechnology = report.databaseTechnology,
                    authProvider = report.authProvider,
                    deploymentProvider = report.deploymentProvider,
                    applicationUrl = payload.deploymentUrl,
                    lastSyncedCommit = payload.latestCommitSha,
                    lastInspectionDateMs = payload.inspectedAtMs,
                    buildStatus = payload.buildStatus,
                    testStatus = report.testStatus,
                    securityStatus = report.securityStatus,
                    ownershipPermissions = payload.permissionsSummary,
                    defaultBranch = payload.defaultBranch,
                    healthScore = report.overallHealthScore,
                    backendCompletenessScore = report.backendCompletenessScore,
                    detectionSignals = report.detectionSignals.joinToString(" · "),
                    sourceOfTruthNote = "Original ${finalOrigin.label} / GitHub repo preserved read-only until approved change.",
                    isOriginalPreserved = true,
                    updatedAtMs = System.currentTimeMillis()
                )
                repository.upsertApp(entity)
                repository.recordSignedSyncEvent(
                    applicationId = appId,
                    serviceId = AppBuilderServiceIds.APPLICATION_INTELLIGENCE,
                    platform = finalOrigin.name,
                    action = "INSPECT_AND_REGISTER",
                    status = "SUCCESS",
                    commitSha = payload.latestCommitSha,
                    detail = "Inspected ${payload.filePaths.size} files; detected ${finalOrigin.label} (${report.frontendFramework} / ${report.backendFramework}), health ${report.overallHealthScore}/100."
                )
                local.update { s ->
                    s.copy(
                        isBusy = false,
                        selectedAppId = appId,
                        intelligenceByAppId = s.intelligenceByAppId + (appId to report),
                        sampleFilesByAppId = s.sampleFilesByAppId + (appId to payload.sampleSourceFiles),
                        selectedTab = 1,
                        infoMessage = "Registered ${payload.fullName} as ${finalOrigin.label} (Health ${report.overallHealthScore}/100)."
                    )
                }
            }.onFailure { err ->
                local.update { it.copy(isBusy = false, errorMessage = AppBuilderSecurityGuard.redactSecrets(err.message ?: "Inspection failed")) }
            }
        }
    }

    fun registerManualExternalApp(
        name: String,
        origin: BuilderPlatformOrigin,
        workspaceId: String,
        projectId: String,
        repoUrl: String,
        appUrl: String,
        primaryLanguage: String
    ) {
        viewModelScope.launch {
            if (name.isBlank()) {
                local.update { it.copy(errorMessage = "Application name is required.") }
                return@launch
            }
            if (repoUrl.isNotBlank() && AppBuilderSecurityGuard.validateHttpsUrl(repoUrl).isFailure) {
                local.update { it.copy(errorMessage = "Repository URL must be a valid public HTTPS address.") }
                return@launch
            }
            if (appUrl.isNotBlank() && AppBuilderSecurityGuard.validateHttpsUrl(appUrl).isFailure) {
                local.update { it.copy(errorMessage = "Application URL must be a valid public HTTPS address.") }
                return@launch
            }
            val appId = "${origin.shortCode.lowercase()}_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}_${System.currentTimeMillis() % 10000}"
            val entity = ExternalAppRegistryEntity(
                applicationId = appId,
                applicationName = name.trim(),
                platformOrigin = origin.name,
                workspaceId = workspaceId.trim(),
                projectId = projectId.trim(),
                repositoryUrl = repoUrl.trim(),
                applicationUrl = appUrl.trim(),
                primaryLanguage = primaryLanguage.trim().ifBlank { "TypeScript" },
                deploymentProvider = when (origin) {
                    BuilderPlatformOrigin.LOVABLE -> "Lovable Cloud"
                    BuilderPlatformOrigin.REPLIT -> "Replit Deployments"
                    else -> "Manual Entry"
                },
                buildStatus = "UNVERIFIED",
                testStatus = "UNVERIFIED",
                securityStatus = "UNSCANNED",
                detectionSignals = "Manual registration (awaiting live repository inspection)"
            )
            repository.upsertApp(entity)
            repository.recordSignedSyncEvent(
                applicationId = appId,
                serviceId = AppBuilderServiceIds.UNIFIED_REGISTRY,
                platform = origin.name,
                action = "MANUAL_REGISTER",
                status = "INFO",
                detail = "Registered '${entity.applicationName}' (${origin.label}) awaiting inspection."
            )
            local.update { it.copy(selectedAppId = appId, infoMessage = "Registered '${entity.applicationName}' in Unified App Registry.") }
        }
    }

    fun inspectSourceFile(app: ExternalAppRegistryEntity, filePath: String) {
        viewModelScope.launch {
            val parsed = GitHubSyncAdapter.parseOwnerAndRepo(app.repositoryUrl)
            if (parsed == null) {
                local.update { it.copy(errorMessage = "Live source inspection requires a linked GitHub repository URL.") }
                return@launch
            }
            local.update { it.copy(isBusy = true, busyLabel = "Loading $filePath (secrets auto-redacted)...") }
            githubAdapter.fetchFileContent(parsed.first, parsed.second, filePath, vault.getSecret(CredentialProviderKey.GITHUB_TOKEN))
                .onSuccess { content ->
                    local.update {
                        it.copy(
                            isBusy = false,
                            viewedFilePath = filePath,
                            viewedFileContent = content,
                            hasInspectedSourceFile = true
                        )
                    }
                    repository.recordSignedSyncEvent(
                        applicationId = app.applicationId,
                        serviceId = AppBuilderServiceIds.CROSS_PLATFORM_BRIDGE,
                        platform = app.platformOrigin,
                        action = "SOURCE_INSPECTED",
                        status = "SUCCESS",
                        detail = "Read sanitized source file '$filePath' (${content.length} chars)."
                    )
                }.onFailure { err ->
                    local.update { it.copy(isBusy = false, errorMessage = AppBuilderSecurityGuard.redactSecrets(err.message ?: "Could not load file")) }
                }
        }
    }

    fun probeAppDeployment(app: ExternalAppRegistryEntity) {
        viewModelScope.launch {
            if (app.applicationUrl.isBlank()) {
                local.update { it.copy(errorMessage = "No published HTTPS application URL recorded for ${app.applicationName}.") }
                return@launch
            }
            local.update { it.copy(isBusy = true, busyLabel = "Probing ${app.applicationUrl}...") }
            val probe = AppBuilderHttpFactory.probeDeploymentUrl(app.applicationUrl)
            val statusTag = if (probe.isReachable) "LIVE_HTTP_${probe.httpStatusCode}" else "UNREACHABLE"
            repository.updateDeploymentStatus(app.applicationId, statusTag, probe.url)
            repository.recordSignedSyncEvent(
                applicationId = app.applicationId,
                serviceId = AppBuilderServiceIds.CROSS_PLATFORM_BRIDGE,
                platform = app.platformOrigin,
                action = "DEPLOYMENT_PROBE",
                status = if (probe.isReachable) "SUCCESS" else "WARNING",
                detail = "${probe.url} -> ${probe.detail}"
            )
            local.update {
                it.copy(
                    isBusy = false,
                    lastDeploymentProbe = probe,
                    hasProbedDeployment = true,
                    infoMessage = "Deployment probe: ${probe.detail}"
                )
            }
        }
    }

    fun compareAppBranches(app: ExternalAppRegistryEntity, baseBranch: String, headBranch: String) {
        viewModelScope.launch {
            val parsed = GitHubSyncAdapter.parseOwnerAndRepo(app.repositoryUrl)
            if (parsed == null) {
                local.update { it.copy(errorMessage = "Commit comparison requires a GitHub repository URL.") }
                return@launch
            }
            if (headBranch.isBlank()) {
                local.update { it.copy(errorMessage = "Enter a head branch or commit SHA to compare.") }
                return@launch
            }
            local.update { it.copy(isBusy = true, busyLabel = "Comparing $baseBranch...$headBranch...") }
            githubAdapter.compareCommits(
                parsed.first,
                parsed.second,
                baseBranch.ifBlank { app.defaultBranch },
                headBranch.trim(),
                vault.getSecret(CredentialProviderKey.GITHUB_TOKEN)
            ).onSuccess { cmp ->
                local.update {
                    it.copy(
                        isBusy = false,
                        lastCommitComparison = cmp,
                        hasComparedCommits = true,
                        infoMessage = cmp.summary
                    )
                }
                repository.recordSignedSyncEvent(
                    applicationId = app.applicationId,
                    serviceId = AppBuilderServiceIds.GITHUB_SYNC,
                    platform = app.platformOrigin,
                    action = "COMMIT_COMPARE",
                    status = if (cmp.hasPotentialConflict) "WARNING" else "SUCCESS",
                    detail = "${cmp.baseBranch}...${cmp.headBranch}: ${cmp.summary}"
                )
            }.onFailure { err ->
                local.update { it.copy(isBusy = false, errorMessage = AppBuilderSecurityGuard.redactSecrets(err.message ?: "Compare failed")) }
            }
        }
    }

    fun createIsolatedBranchForApp(app: ExternalAppRegistryEntity, branchSlug: String) {
        viewModelScope.launch {
            val parsed = GitHubSyncAdapter.parseOwnerAndRepo(app.repositoryUrl)
            if (parsed == null) {
                local.update { it.copy(errorMessage = "Requires a linked GitHub repository URL.") }
                return@launch
            }
            val token = vault.getSecret(CredentialProviderKey.GITHUB_TOKEN).orEmpty()
            val candidateName = if (branchSlug.trim().startsWith("muse/")) {
                branchSlug.trim()
            } else {
                AppBuilderSecurityGuard.buildIsolatedBranchName(branchSlug.ifBlank { app.applicationName })
            }
            local.update { it.copy(isBusy = true, busyLabel = "Creating isolated branch $candidateName...") }
            githubAdapter.createIsolatedBranch(parsed.first, parsed.second, app.defaultBranch, candidateName, token)
                .onSuccess { msg ->
                    local.update { s ->
                        s.copy(
                            isBusy = false,
                            lastCreatedBranchByAppId = s.lastCreatedBranchByAppId + (app.applicationId to candidateName),
                            infoMessage = msg
                        )
                    }
                    repository.recordSignedSyncEvent(
                        applicationId = app.applicationId,
                        serviceId = AppBuilderServiceIds.CROSS_PLATFORM_BRIDGE,
                        platform = app.platformOrigin,
                        action = "ISOLATED_BRANCH_CREATED",
                        status = "SUCCESS",
                        detail = msg
                    )
                }.onFailure { err ->
                    local.update { it.copy(isBusy = false, errorMessage = AppBuilderSecurityGuard.redactSecrets(err.message ?: "Branch creation failed")) }
                }
        }
    }

    fun requestHumanApproval(
        app: ExternalAppRegistryEntity,
        actionType: ApprovalActionType,
        targetPlatform: String,
        branchName: String,
        summary: String
    ) {
        viewModelScope.launch {
            if (summary.trim().length < 8) {
                local.update { it.copy(errorMessage = "Provide a brief change summary (min 8 chars).") }
                return@launch
            }
            repository.enqueueApproval(
                applicationId = app.applicationId,
                applicationName = app.applicationName,
                actionType = actionType,
                sourcePlatform = app.platformOrigin,
                targetPlatform = targetPlatform,
                branchName = branchName.ifBlank { local.value.lastCreatedBranchByAppId[app.applicationId].orEmpty() },
                summary = summary
            )
            local.update { it.copy(infoMessage = "Queued '${actionType.label}' for human approval.") }
        }
    }

    fun decideApproval(approvalId: Long, approved: Boolean, approverName: String, rationale: String) {
        viewModelScope.launch {
            repository.decideApproval(approvalId, approved, approverName, rationale).onSuccess {
                local.update { it.copy(infoMessage = "Approval #$approvalId ${if (approved) "APPROVED" else "REJECTED"} with signed audit digest.") }
            }.onFailure { err ->
                local.update { it.copy(errorMessage = err.message ?: "Decision rejected") }
            }
        }
    }

    fun createBacklogTaskFromRecommendation(app: ExternalAppRegistryEntity, title: String, priority: String = "HIGH") {
        viewModelScope.launch {
            repository.addBacklogTask(
                title = "[${app.applicationName}] $title",
                moduleLabel = "App Builder v9.1 (${app.platformOrigin})",
                priority = priority,
                requiresApproval = priority == "CRITICAL",
                note = "Linked repo: ${app.repositoryUrl.ifBlank { app.applicationId }} · Commit ${app.lastSyncedCommit}"
            )
            local.update { it.copy(infoMessage = "Added task to unified Meta Muse v9.1 backlog.") }
        }
    }

    fun removeRegisteredApp(applicationId: String) {
        viewModelScope.launch {
            repository.deleteApp(applicationId)
            local.update { it.copy(infoMessage = "Removed app from local registry (remote project untouched).") }
        }
    }

    /**
     * Generates a strictly secret-redacted implementation plan using Firebase AI Logic Gemini.
     * NEVER includes API keys, tokens, or raw secrets in the prompt.
     */
    fun generateSanitizedAiUpgradePlan(app: ExternalAppRegistryEntity) {
        viewModelScope.launch {
            val report = local.value.intelligenceByAppId[app.applicationId]
            local.update { it.copy(isGeneratingAiPlan = true, aiUpgradePlan = null) }
            val rawPrompt = buildString {
                appendLine("You are the Meta Muse v9.1 App Intelligence Architect for ANIKA INCORPORATED.")
                appendLine("Produce a concise, actionable, 5-bullet development & security upgrade plan for this application.")
                appendLine("Do NOT request secrets or invent undocumented APIs. Preserve the original production app and use isolated branches.")
                appendLine("App: ${app.applicationName} (Origin: ${app.platformOrigin})")
                appendLine("Stack: Language=${app.primaryLanguage}, Frontend=${app.frontendFramework}, Backend=${app.backendFramework}, DB=${app.databaseTechnology}, Auth=${app.authProvider}, Deploy=${app.deploymentProvider}")
                appendLine("Health: ${app.healthScore}/100, Backend completeness: ${app.backendCompletenessScore}/100, Build=${app.buildStatus}, Tests=${app.testStatus}, Security=${app.securityStatus}")
                if (report != null) {
                    appendLine("Detected gaps: ${report.featureGaps.joinToString("; ").ifBlank { "None" }}")
                    appendLine("Security rules triggered: ${report.securityFindings.joinToString("; ") { "${it.severity}:${it.title}" }.ifBlank { "Clean" }}")
                }
            }
            val safePrompt = AppBuilderSecurityGuard.redactSecrets(rawPrompt)
            runCatching {
                val model = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.PRIMARY_MODEL, ThinkingLevel.LOW)
                model.generateContent(safePrompt).text.orEmpty()
            }.recoverCatching {
                val fallback = GeminiFailoverHelper.createTextModel(GeminiFailoverHelper.FALLBACK_MODEL, ThinkingLevel.MINIMAL)
                fallback.generateContent(safePrompt).text.orEmpty()
            }.onSuccess { text ->
                val cleanText = AppBuilderSecurityGuard.redactSecrets(text.ifBlank { "No response returned." })
                local.update { it.copy(isGeneratingAiPlan = false, aiUpgradePlan = cleanText) }
            }.onFailure { err ->
                local.update {
                    it.copy(
                        isGeneratingAiPlan = false,
                        errorMessage = "Gemini plan unavailable: ${AppBuilderSecurityGuard.redactSecrets(err.message ?: "network/auth error")}"
                    )
                }
            }
        }
    }

    fun generateExportMarkdown() {
        val s = uiState.value
        val md = AppIntelligenceEngine.buildExportMarkdown(
            connectors = s.allConnectors,
            apps = s.registeredApps,
            duplicates = s.duplicates,
            pendingApprovals = s.pendingApprovalCount,
            syncEventsCount = s.syncLogs.size,
            acceptance = s.acceptanceMatrix
        )
        local.update { it.copy(exportReportMarkdown = md, infoMessage = "Sanitized v9.1 connectivity report ready.") }
    }
}
