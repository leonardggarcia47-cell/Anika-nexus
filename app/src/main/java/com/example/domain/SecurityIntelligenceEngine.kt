package com.example.domain

import java.net.URI
import java.security.MessageDigest
import java.util.Locale

enum class SocAssetType(val label: String) {
    WEB_APP("Web App"),
    API_ENDPOINT("API Endpoint"),
    WEB3_BROWSER("Web3 Browser"),
    WALLET_INTEGRATION("Wallet Integration"),
    SMART_CONTRACT("Smart Contract"),
    NFT_COLLECTION("NFT Collection"),
    DATABASE("Database / Store"),
    AI_AGENT("AI Agent")
}

enum class SocSeverity(val label: String, val weight: Int) {
    CRITICAL("CRITICAL", 5),
    HIGH("HIGH", 4),
    MEDIUM("MEDIUM", 3),
    LOW("LOW", 2),
    INFO("INFO", 1)
}

enum class VulnerabilityStatus(val label: String) {
    OPEN("OPEN"),
    IN_REMEDIATION("IN REMEDIATION"),
    RETESTING("RETESTING"),
    RESOLVED("RESOLVED"),
    ACCEPTED_EXCEPTION("EXCEPTION APPROVED")
}

enum class SecurityTestType(val label: String, val isFormalAuditOrPentest: Boolean) {
    STATIC_ANALYSIS("Static Analysis (Not a Formal Audit)", false),
    VULN_SCAN("Automated Vulnerability Scan (Not a Pentest)", false),
    RED_TEAM_SIM("Authorized Red Team Check (Scoped Non-Destructive)", false),
    PENTEST_EXTERNAL("External Human Penetration Test (Provider Evidence Required)", true)
}

enum class IncidentStage(val stepNumber: Int, val label: String) {
    DETECT(1, "DETECT"),
    CLASSIFY(2, "CLASSIFY"),
    INVESTIGATE(3, "INVESTIGATE"),
    CONTAIN(4, "CONTAIN"),
    REMEDIATE(5, "REMEDIATE"),
    RETEST(6, "RETEST"),
    CLOSE(7, "CLOSE")
}

enum class BlueTeamActionType(val label: String, val isDisruptive: Boolean) {
    LOG_AND_ALERT("Log & Alert Operator", false),
    CORRELATE_INCIDENT("Open Draft Incident", false),
    REQUIRE_EXTRA_REVIEW("Flag for Extra Review", false),
    SUSPEND_ACCOUNT("Suspend User / Role Session", true),
    PAUSE_CONTRACT_OPS("Emergency Pause Contract / Tx Ops", true),
    SHUTDOWN_INFRASTRUCTURE("Disable External Integration / Service", true)
}

data class MonitoredSecurityAsset(
    val assetId: String,
    val name: String,
    val type: SocAssetType,
    val identifier: String, // e.g., HTTPS URL, 0x contract address, or internal module id
    val environment: String = "APPROVED_TEST", // APPROVED_TEST | STAGING | PRODUCTION
    val ownerTag: String = "ANIKA INC",
    val authorizedForRedTeam: Boolean = false,
    val registeredAtMillis: Long = System.currentTimeMillis(),
    val lastScannedAtMillis: Long? = null,
    val intruderTargetId: String? = null
)

data class SecurityVulnerabilityRecord(
    val vulnId: String,
    val assetId: String,
    val assetName: String,
    val title: String,
    val description: String,
    val severity: SocSeverity,
    val status: VulnerabilityStatus = VulnerabilityStatus.OPEN,
    val sourceTool: String,
    val detectedAtMillis: Long = System.currentTimeMillis(),
    val remediationPlan: String = "",
    val retestResult: String = "",
    val evidenceRef: String = "",
    val updatedAtMillis: Long = detectedAtMillis
)

data class SecurityTestRecord(
    val testId: String,
    val testingTool: String,
    val testType: SecurityTestType,
    val targetAssetId: String,
    val targetName: String,
    val executedAtMillis: Long = System.currentTimeMillis(),
    val findingsTotal: Int,
    val criticalCount: Int,
    val highCount: Int,
    val mediumCount: Int,
    val lowOrInfoCount: Int,
    val findingsSummary: String,
    val remediationSummary: String = "Pending review",
    val retestSummary: String = "Not retested",
    val finalStatus: String // PASS | ATTENTION_REQUIRED | BLOCKED_CRITICAL | RECORDED_EXTERNAL
)

data class SecurityExceptionRecord(
    val exceptionId: String,
    val vulnerabilityId: String,
    val targetName: String,
    val rationale: String,
    val approvedBy: String,
    val approvedAtMillis: Long,
    val expiresAtMillis: Long,
    val mfaVerified: Boolean
) {
    fun isActiveAt(nowMillis: Long): Boolean =
        mfaVerified && approvedBy.isNotBlank() && expiresAtMillis > nowMillis && expiresAtMillis > approvedAtMillis
}

data class BlueTeamSecurityEvent(
    val eventId: String,
    val category: String, // AUTH, API, WALLET, DAPP_BRIDGE, ADMIN, AI_GATEWAY, CONTRACT
    val severity: SocSeverity,
    val source: String,
    val summary: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class BlueTeamCorrelationAlert(
    val alertId: String,
    val title: String,
    val severity: SocSeverity,
    val matchedEventIds: List<String>,
    val recommendedRemediation: String,
    val suggestedAction: BlueTeamActionType,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class DisruptiveActionDecision(
    val allowed: Boolean,
    val action: BlueTeamActionType,
    val requiresHumanAuthorization: Boolean,
    val reason: String
)

data class IncidentTimelineEntry(
    val timestampMillis: Long,
    val stage: IncidentStage,
    val actor: String,
    val note: String,
    val founderApproved: Boolean = false
)

data class SecurityIncidentRecord(
    val incidentId: String,
    val title: String,
    val severity: SocSeverity,
    val stage: IncidentStage = IncidentStage.DETECT,
    val targetAsset: String,
    val responsibleAgent: String,
    val remediationAssignee: String = "ANIKA Security Engineering",
    val evidenceItems: List<String> = emptyList(),
    val containmentFounderApproved: Boolean = false,
    val resolutionVerified: Boolean = false,
    val retestEvidence: String = "",
    val openedAtMillis: Long = System.currentTimeMillis(),
    val closedAtMillis: Long? = null,
    val timeline: List<IncidentTimelineEntry> = emptyList()
)

data class GateCheckItem(
    val stepNumber: Int,
    val label: String,
    val passed: Boolean,
    val detail: String
)

data class DeploymentGateVerdict(
    val gateName: String,
    val targetName: String,
    val allowed: Boolean,
    val checks: List<GateCheckItem>,
    val blockingCriticalIds: List<String>,
    val appliedExceptionIds: List<String>,
    val summary: String
)

data class SecurityDashboardMetrics(
    val monitoredAssetsTotal: Int,
    val redTeamAuthorizedAssets: Int,
    val criticalOpen: Int,
    val highOpen: Int,
    val mediumOpen: Int,
    val lowOrInfoOpen: Int,
    val totalOpenVulnerabilities: Int,
    val resolvedVulnerabilities: Int,
    val activeExceptions: Int,
    val expiredExceptions: Int,
    val totalScansRecorded: Int,
    val lastScanTimestampMillis: Long?,
    val lastScanTool: String?,
    val externalPentestsRecorded: Int,
    val activeIncidents: Int,
    val closedIncidents: Int,
    val walletGuardianAlerts: Int,
    val aiGatewayBlocks: Int,
    val blueTeamEventsTotal: Int,
    val emergencyPauseActive: Boolean,
    val deploymentReadinessStatus: String // READY_FOR_GATE_REVIEW | BLOCKED_CRITICAL | PAUSED | NO_SCANS_YET
)

data class RedTeamAssessmentResult(
    val testRecord: SecurityTestRecord,
    val findings: List<SecurityVulnerabilityRecord>,
    val checksExecuted: List<String>,
    val reportHashSha256: String
)

data class ContractGateEvidence(
    val contractName: String,
    val compiledVerified: Boolean,
    val unitTestsPassed: Boolean,
    val staticAnalysisReport: SoliditySecurityReport?,
    val securityChecksReviewed: Boolean,
    val permissionsReviewed: Boolean,
    val simulatedOnBaseMainnet: Boolean,
    val ownerAuthorized: Boolean,
    val emergencyPauseActive: Boolean
)

data class AppReleaseGateEvidence(
    val appVersionLabel: String,
    val buildAndCompilePassed: Boolean,
    val automatedTestsPassed: Boolean,
    val secretsHygieneVerified: Boolean,
    val dependencyAuditReviewed: Boolean,
    val manifestPermissionsVerified: Boolean,
    val httpsAndTlsEnforced: Boolean,
    val rbacAndMfaEnforced: Boolean,
    val walletGuardianActive: Boolean,
    val aiGatewayActive: Boolean,
    val securityTestingRecorded: Boolean,
    val founderReleaseApproved: Boolean,
    val emergencyPauseActive: Boolean
)

/**
 * Unified ANIKA Nexus Security Operations Center (SOC) domain engine.
 *
 * Covers:
 * - Authorized-scope Autonomous Red Team (strictly allowlisted ANIKA-owned assets only)
 * - Blue Team Defense Engine (event ingestion, correlation, human-gated disruptive actions)
 * - Enforced 7-stage Incident Response state machine (DETECT -> CLOSE)
 * - Documented security exceptions with explicit Founder approval & expiration checks
 * - 8-step Smart Contract / NFT Deployment Gate & 11-step App Production Release Gate
 * - Strictly factual Security Performance Dashboard metrics (never fabricated scores)
 */
object SecurityIntelligenceEngine {

    private val APPROVED_ANIKA_HOSTS = setOf(
        "anika.inc",
        "www.anika.inc",
        "api.anika.inc",
        "staging.anika.inc",
        "nexus.anika.inc",
        "garciasounds.com",
        "www.garciasounds.com"
    )

    private val BLOCKED_PRIVATE_HOST_REGEX = Regex(
        "^(localhost|127\\..*|10\\..*|192\\.168\\..*|169\\.254\\..*|0\\.0\\.0\\.0|172\\.(1[6-9]|2\\d|3[0-1])\\..*|\\[::1\\])$",
        RegexOption.IGNORE_CASE
    )

    private val SECRET_EXPOSURE_PATTERNS = listOf(
        "Google API key pattern" to Regex("AIza[0-9A-Za-z\\-_]{35}"),
        "OpenAI/generic secret key prefix" to Regex("sk-[A-Za-z0-9]{20,}"),
        "GitHub token prefix" to Regex("gh[pousr]_[A-Za-z0-9]{20,}"),
        "PEM private key block" to Regex("-----BEGIN (EC |RSA |OPENSSH )?PRIVATE KEY-----"),
        "Raw 64-hex private key assignment" to Regex("(?i)(private[_-]?key|privkey)\\s*[:=]\\s*['\"]?(0x)?[0-9a-f]{64}['\"]?")
    )

    fun defaultMonitoredAssets(): List<MonitoredSecurityAsset> = listOf(
        MonitoredSecurityAsset(
            assetId = "asset_web3_browser",
            name = "ANIKA Nexus Web3 Browser",
            type = SocAssetType.WEB3_BROWSER,
            identifier = "internal://anika.nexus/web3-browser",
            environment = "APPROVED_TEST",
            ownerTag = "ANIKA INC",
            authorizedForRedTeam = true
        ),
        MonitoredSecurityAsset(
            assetId = "asset_base_wallet",
            name = "Base Mainnet Wallet (Chain 8453)",
            type = SocAssetType.WALLET_INTEGRATION,
            identifier = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            environment = "PRODUCTION",
            ownerTag = "ANIKA INC",
            authorizedForRedTeam = false // Production wallet requires explicit opt-in
        ),
        MonitoredSecurityAsset(
            assetId = "asset_ip_catalog",
            name = "AnikaIPCatalog (Garcia Contract)",
            type = SocAssetType.SMART_CONTRACT,
            identifier = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            environment = "APPROVED_TEST",
            ownerTag = "ANIKA INC",
            authorizedForRedTeam = true
        ),
        MonitoredSecurityAsset(
            assetId = "asset_liquidator_sol",
            name = "AnikaIPLiquidatorConnector",
            type = SocAssetType.SMART_CONTRACT,
            identifier = "internal://chain/AnikaIPLiquidatorConnector.sol",
            environment = "APPROVED_TEST",
            ownerTag = "ANIKA INC",
            authorizedForRedTeam = true
        ),
        MonitoredSecurityAsset(
            assetId = "asset_nexus_drive",
            name = "Nexus Encrypted Drive (AES-256-GCM)",
            type = SocAssetType.DATABASE,
            identifier = "internal://anika.nexus/encrypted-drive",
            environment = "APPROVED_TEST",
            ownerTag = "ANIKA INC",
            authorizedForRedTeam = true
        ),
        MonitoredSecurityAsset(
            assetId = "asset_ai_agents",
            name = "Meta Muse & AI Agent Gateway",
            type = SocAssetType.AI_AGENT,
            identifier = "internal://anika.nexus/ai-gateway",
            environment = "APPROVED_TEST",
            ownerTag = "ANIKA INC",
            authorizedForRedTeam = true
        )
    )

    fun registerAsset(
        name: String,
        type: SocAssetType,
        identifier: String,
        environment: String,
        ownerTag: String,
        authorizedForRedTeam: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<MonitoredSecurityAsset> {
        val cleanName = name.trim()
        val cleanId = identifier.trim()
        val cleanOwner = ownerTag.trim().ifBlank { "ANIKA INC" }
        val cleanEnv = environment.trim().uppercase(Locale.US).ifBlank { "APPROVED_TEST" }
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Asset name is required."))
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Asset URL, address, or identifier is required."))

        if (cleanId.startsWith("http://", ignoreCase = true) || cleanId.startsWith("https://", ignoreCase = true)) {
            val host = extractHost(cleanId)
                ?: return Result.failure(IllegalArgumentException("Malformed asset URL."))
            if (BLOCKED_PRIVATE_HOST_REGEX.matches(host)) {
                return Result.failure(SecurityException("Private, loopback, or metadata hosts cannot be registered for remote testing."))
            }
        }
        val slug = cleanName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').take(24)
        return Result.success(
            MonitoredSecurityAsset(
                assetId = "asset_${slug}_${nowMillis % 10_000}",
                name = cleanName,
                type = type,
                identifier = cleanId,
                environment = cleanEnv,
                ownerTag = cleanOwner,
                authorizedForRedTeam = authorizedForRedTeam,
                registeredAtMillis = nowMillis
            )
        )
    }

    /**
     * Strictly validates that an asset is explicitly authorized & ANIKA-owned before
     * allowing any automated Red Team security check. Blocks all unauthorized external hosts.
     */
    fun validateRedTeamScope(asset: MonitoredSecurityAsset): Result<Unit> {
        if (!asset.authorizedForRedTeam) {
            return Result.failure(
                SecurityException("Red Team blocked: '${asset.name}' is not marked authorizedForRedTeam. Explicit scope approval is required.")
            )
        }
        if (!asset.ownerTag.contains("ANIKA", ignoreCase = true) && !asset.ownerTag.contains("GARCIA", ignoreCase = true)) {
            return Result.failure(
                SecurityException("Red Team blocked: owner '${asset.ownerTag}' is outside authorized ANIKA INC ownership scope.")
            )
        }
        val id = asset.identifier.trim()
        if (id.startsWith("internal://", ignoreCase = true)) {
            return Result.success(Unit)
        }
        if (AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(id)) {
            return Result.success(Unit)
        }
        val host = extractHost(id)
            ?: return Result.failure(SecurityException("Red Team blocked: unrecognized target identifier '$id'."))
        if (BLOCKED_PRIVATE_HOST_REGEX.matches(host)) {
            return Result.failure(SecurityException("Red Team blocked: loopback, private network, or metadata host '$host' is prohibited."))
        }
        val isApprovedHost = APPROVED_ANIKA_HOSTS.any { approved ->
            host.equals(approved, ignoreCase = true) || host.endsWith(".$approved", ignoreCase = true)
        }
        if (!isApprovedHost) {
            return Result.failure(
                SecurityException("Red Team blocked: external host '$host' is NOT in the approved ANIKA-owned host allowlist. Never scan third-party systems without written authorization.")
            )
        }
        return Result.success(Unit)
    }

    /**
     * Autonomous Red Team Agent — executes safe, deterministic, non-destructive security checks
     * strictly on authorized ANIKA assets and produces reproducible findings.
     * NEVER performs uncontrolled production exploitation or unauthorized external scanning.
     */
    fun runAuthorizedRedTeamAssessment(
        asset: MonitoredSecurityAsset,
        sampleConfigOrHeaders: String = "",
        requiresAuthHeader: Boolean = true,
        mfaEnforced: Boolean = true,
        rbacDefaultLeastPrivilege: Boolean = true,
        dependencyLockPinned: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<RedTeamAssessmentResult> {
        validateRedTeamScope(asset).onFailure { return Result.failure(it) }

        val checks = mutableListOf<String>()
        val findings = mutableListOf<SecurityVulnerabilityRecord>()

        fun addFinding(code: String, severity: SocSeverity, title: String, detail: String, remediation: String) {
            findings.add(
                SecurityVulnerabilityRecord(
                    vulnId = "RT-$code-${nowMillis % 100_000}-${findings.size + 1}",
                    assetId = asset.assetId,
                    assetName = asset.name,
                    title = title,
                    description = detail,
                    severity = severity,
                    status = VulnerabilityStatus.OPEN,
                    sourceTool = "ANIKA Autonomous Red Team (Scoped Non-Destructive)",
                    detectedAtMillis = nowMillis,
                    remediationPlan = remediation,
                    evidenceRef = "scope=${asset.environment} target=${asset.identifier.take(64)}"
                )
            )
        }

        // Check 1: Transport security (HTTPS only)
        checks.add("Transport Security (HTTPS/TLS policy)")
        if (asset.identifier.startsWith("http://", ignoreCase = true)) {
            addFinding(
                code = "TLS",
                severity = SocSeverity.HIGH,
                title = "Plaintext HTTP endpoint registered",
                detail = "Asset '${asset.name}' uses unencrypted http:// transport (${asset.identifier}).",
                remediation = "Switch endpoint exclusively to https:// with HSTS enabled."
            )
        }

        // Check 2: Production environment safety guardrail
        checks.add("Environment Isolation Check (${asset.environment})")
        if (asset.environment.equals("PRODUCTION", ignoreCase = true)) {
            addFinding(
                code = "ENV",
                severity = SocSeverity.INFO,
                title = "Production asset inspected in passive non-destructive mode",
                detail = "Active intrusive testing is strictly disabled against PRODUCTION assets. Clone to APPROVED_TEST/STAGING for intrusive validation.",
                remediation = "Run intrusive assessments only in isolated staging environments or via authorized external pentest provider."
            )
        }

        // Check 3: Authentication & MFA enforcement
        checks.add("Authentication & Session Control Check")
        if (!requiresAuthHeader) {
            addFinding(
                code = "AUTH",
                severity = SocSeverity.HIGH,
                title = "Missing mandatory authentication header enforcement",
                detail = "Target '${asset.name}' was assessed with requiresAuthHeader=false.",
                remediation = "Enforce verified Bearer/OAuth/Firebase authentication on all non-public endpoints."
            )
        }
        if (!mfaEnforced) {
            addFinding(
                code = "MFA",
                severity = SocSeverity.MEDIUM,
                title = "Multi-factor verification disabled for privileged session",
                detail = "Privileged actions on '${asset.name}' should require active MFA confirmation.",
                remediation = "Require MFA before privileged signing, deployment, or exception approval."
            )
        }

        // Check 4: Access control / least privilege
        checks.add("RBAC Least-Privilege Matrix Check")
        if (!rbacDefaultLeastPrivilege) {
            addFinding(
                code = "RBAC",
                severity = SocSeverity.HIGH,
                title = "Overly permissive default access control",
                detail = "Target '${asset.name}' reported non-least-privilege role defaults.",
                remediation = "Restrict default callers to read-only auditor roles and gate admin mutations behind FOUNDER_ADMIN + MFA."
            )
        }

        // Check 5: Secret / credential exposure scan on supplied config snippet
        checks.add("Credential & Secret Exposure Regex Scan")
        if (sampleConfigOrHeaders.isNotBlank()) {
            SECRET_EXPOSURE_PATTERNS.forEachIndexed { idx, (label, regex) ->
                if (regex.containsMatchIn(sampleConfigOrHeaders)) {
                    addFinding(
                        code = "SEC${idx + 1}",
                        severity = SocSeverity.CRITICAL,
                        title = "Exposed credential detected ($label)",
                        detail = "Sensitive credential pattern ($label) matched in inspected artifact for '${asset.name}'. Raw secret value redacted.",
                        remediation = "Immediately revoke/rotate the exposed credential, remove it from config/code, and store secrets only in hardware-backed Keystore or AI Studio Secrets."
                    )
                }
            }
            if (sampleConfigOrHeaders.contains("Access-Control-Allow-Origin: *", ignoreCase = true)) {
                addFinding(
                    code = "CORS",
                    severity = SocSeverity.MEDIUM,
                    title = "Wildcard CORS header detected",
                    detail = "Header 'Access-Control-Allow-Origin: *' was present in supplied API headers.",
                    remediation = "Restrict CORS origins to explicit trusted ANIKA domains on authenticated endpoints."
                )
            }
        }

        // Check 6: Dependency pinning check
        checks.add("Supply-Chain Dependency Pinning Audit")
        if (!dependencyLockPinned) {
            addFinding(
                code = "DEP",
                severity = SocSeverity.MEDIUM,
                title = "Unpinned or dynamic dependency version detected",
                detail = "Floating dependency ranges increase supply-chain drift risk.",
                remediation = "Pin exact versions in gradle/libs.versions.toml and verify checksums before release."
            )
        }

        val crit = findings.count { it.severity == SocSeverity.CRITICAL }
        val high = findings.count { it.severity == SocSeverity.HIGH }
        val med = findings.count { it.severity == SocSeverity.MEDIUM }
        val lowInfo = findings.count { it.severity == SocSeverity.LOW || it.severity == SocSeverity.INFO }

        val finalStatus = when {
            crit > 0 -> "BLOCKED_CRITICAL"
            high > 0 || med > 0 -> "ATTENTION_REQUIRED"
            else -> "PASS"
        }

        val summary = "Executed ${checks.size} scoped non-destructive checks on ${asset.name}: " +
            "$crit critical, $high high, $med medium, $lowInfo low/info. (Not a substitute for a formal external penetration test.)"

        val record = SecurityTestRecord(
            testId = "TEST-RT-${nowMillis % 1_000_000}",
            testingTool = "ANIKA Autonomous Red Team (Scoped Non-Destructive)",
            testType = SecurityTestType.RED_TEAM_SIM,
            targetAssetId = asset.assetId,
            targetName = asset.name,
            executedAtMillis = nowMillis,
            findingsTotal = findings.size,
            criticalCount = crit,
            highCount = high,
            mediumCount = med,
            lowOrInfoCount = lowInfo,
            findingsSummary = summary,
            remediationSummary = if (findings.isEmpty()) "No open issues from scoped check" else "${findings.size} finding(s) queued in Vulnerability Tracker",
            retestSummary = "Pending remediation",
            finalStatus = finalStatus
        )
        val hash = sha256Hex("${record.testId}|${asset.assetId}|${record.executedAtMillis}|$summary|${findings.size}")
        return Result.success(RedTeamAssessmentResult(record, findings, checks, hash))
    }

    /**
     * Blue Team Defense Engine — correlates recent security events into actionable anomaly alerts.
     */
    fun correlateBlueTeamEvents(
        events: List<BlueTeamSecurityEvent>,
        windowMillis: Long = 15 * 60_000L,
        nowMillis: Long = System.currentTimeMillis()
    ): List<BlueTeamCorrelationAlert> {
        val recent = events.filter { nowMillis - it.timestampMillis <= windowMillis }
        if (recent.isEmpty()) return emptyList()
        val alerts = mutableListOf<BlueTeamCorrelationAlert>()

        // Rule 1: Any CRITICAL event immediately generates a high-priority correlation alert
        val criticals = recent.filter { it.severity == SocSeverity.CRITICAL }
        if (criticals.isNotEmpty()) {
            alerts.add(
                BlueTeamCorrelationAlert(
                    alertId = "BT-CRIT-${nowMillis % 100_000}",
                    title = "${criticals.size} critical security event(s) in last 15m",
                    severity = SocSeverity.CRITICAL,
                    matchedEventIds = criticals.map { it.eventId },
                    recommendedRemediation = "Open an incident, inspect affected wallet/contract, and consider Founder-approved Emergency Pause.",
                    suggestedAction = BlueTeamActionType.PAUSE_CONTRACT_OPS,
                    createdAtMillis = nowMillis
                )
            )
        }

        // Rule 2: Burst of >= 3 high/medium events from the same category
        recent.groupBy { it.category }.forEach { (cat, list) ->
            val elevated = list.filter { it.severity.weight >= SocSeverity.MEDIUM.weight }
            if (elevated.size >= 3) {
                val suggested = when (cat.uppercase(Locale.US)) {
                    "AUTH", "ADMIN" -> BlueTeamActionType.SUSPEND_ACCOUNT
                    "WALLET", "DAPP_BRIDGE", "CONTRACT" -> BlueTeamActionType.PAUSE_CONTRACT_OPS
                    else -> BlueTeamActionType.CORRELATE_INCIDENT
                }
                alerts.add(
                    BlueTeamCorrelationAlert(
                        alertId = "BT-${cat.take(4).uppercase(Locale.US)}-${nowMillis % 100_000}",
                        title = "Elevated $cat anomaly burst (${elevated.size} events / 15m)",
                        severity = if (elevated.any { it.severity.weight >= SocSeverity.HIGH.weight }) SocSeverity.HIGH else SocSeverity.MEDIUM,
                        matchedEventIds = elevated.map { it.eventId },
                        recommendedRemediation = "Verify source legitimacy, tighten rate limits/origin permissions, and escalate to Incident Response if unauthorized.",
                        suggestedAction = suggested,
                        createdAtMillis = nowMillis
                    )
                )
            }
        }
        return alerts
    }

    /**
     * Enforces human authorization policy on disruptive Blue Team defensive actions.
     * Disruptive actions (account suspension, contract pause, infra shutdown) MUST NOT run
     * autonomously without explicit Founder Admin + MFA approval unless an approved emergency
     * containment policy is explicitly enabled.
     */
    fun authorizeBlueTeamAction(
        action: BlueTeamActionType,
        callerRole: NexusRole,
        mfaVerified: Boolean,
        explicitFounderApproval: Boolean,
        approvedEmergencyPolicyActive: Boolean = false
    ): DisruptiveActionDecision {
        if (!action.isDisruptive) {
            return DisruptiveActionDecision(
                allowed = true,
                action = action,
                requiresHumanAuthorization = false,
                reason = "Non-disruptive defensive action '${action.label}' permitted automatically."
            )
        }
        val founderOk = callerRole == NexusRole.FOUNDER_ADMIN && mfaVerified && explicitFounderApproval
        if (founderOk) {
            return DisruptiveActionDecision(
                allowed = true,
                action = action,
                requiresHumanAuthorization = true,
                reason = "Approved by Founder Admin with MFA verified."
            )
        }
        if (approvedEmergencyPolicyActive) {
            return DisruptiveActionDecision(
                allowed = true,
                action = action,
                requiresHumanAuthorization = false,
                reason = "Permitted under explicitly enabled pre-approved Emergency Containment Policy (Founder notified for review)."
            )
        }
        return DisruptiveActionDecision(
            allowed = false,
            action = action,
            requiresHumanAuthorization = true,
            reason = "Blocked: '${action.label}' is a disruptive action requiring explicit Founder Admin + MFA authorization (no autonomous shutdown without approved emergency policy)."
        )
    }

    /**
     * Creates a documented, time-bounded security exception for a specific vulnerability.
     * Strictly requires Founder Admin + MFA + positive expiration window.
     */
    fun approveSecurityException(
        vulnerability: SecurityVulnerabilityRecord,
        rationale: String,
        approverLabel: String,
        callerRole: NexusRole,
        mfaVerified: Boolean,
        durationDays: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<SecurityExceptionRecord> {
        if (callerRole != NexusRole.FOUNDER_ADMIN || !mfaVerified) {
            return Result.failure(SecurityException("Only FOUNDER_ADMIN with MFA verified can approve a documented security exception."))
        }
        val cleanRationale = rationale.trim()
        if (cleanRationale.length < 10) {
            return Result.failure(IllegalArgumentException("Provide a written risk rationale (minimum 10 characters)."))
        }
        if (durationDays !in 1..90) {
            return Result.failure(IllegalArgumentException("Security exception duration must be between 1 and 90 days."))
        }
        val expiresAt = nowMillis + durationDays.toLong() * 24L * 60L * 60L * 1000L
        return Result.success(
            SecurityExceptionRecord(
                exceptionId = "EXC-${nowMillis % 1_000_000}",
                vulnerabilityId = vulnerability.vulnId,
                targetName = vulnerability.assetName,
                rationale = cleanRationale,
                approvedBy = approverLabel.trim().ifBlank { "Founder Admin" },
                approvedAtMillis = nowMillis,
                expiresAtMillis = expiresAt,
                mfaVerified = true
            )
        )
    }

    // ==================== INCIDENT RESPONSE STATE MACHINE ====================

    fun createIncident(
        title: String,
        severity: SocSeverity,
        targetAsset: String,
        responsibleAgent: String,
        initialEvidence: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<SecurityIncidentRecord> {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Incident title is required."))
        val evidenceList = listOfNotNull(initialEvidence.trim().takeIf { it.isNotEmpty() })
        val entry = IncidentTimelineEntry(
            timestampMillis = nowMillis,
            stage = IncidentStage.DETECT,
            actor = responsibleAgent.ifBlank { "Blue Team Defense Engine" },
            note = "Incident detected & opened for ${targetAsset.ifBlank { "ANIKA Nexus" }} (${severity.label})."
        )
        return Result.success(
            SecurityIncidentRecord(
                incidentId = "INC-${nowMillis % 1_000_000}",
                title = cleanTitle,
                severity = severity,
                stage = IncidentStage.DETECT,
                targetAsset = targetAsset.trim().ifBlank { "ANIKA Nexus" },
                responsibleAgent = responsibleAgent.trim().ifBlank { "Blue Team Defense Engine" },
                evidenceItems = evidenceList,
                openedAtMillis = nowMillis,
                timeline = listOf(entry)
            )
        )
    }

    /**
     * Enforces strict sequential Incident Response progression:
     * DETECT -> CLASSIFY -> INVESTIGATE -> CONTAIN -> REMEDIATE -> RETEST -> CLOSE.
     * - Skipping stages is forbidden.
     * - Entering CONTAIN for HIGH/CRITICAL incidents requires Founder authorization.
     * - Entering CLOSE requires verified retest/resolution evidence (`resolutionVerified == true`).
     */
    fun advanceIncidentStage(
        incident: SecurityIncidentRecord,
        nextStage: IncidentStage,
        actor: String,
        note: String,
        newEvidence: String = "",
        founderApproved: Boolean = false,
        resolutionVerified: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<SecurityIncidentRecord> {
        if (incident.stage == IncidentStage.CLOSE) {
            return Result.failure(IllegalStateException("Incident ${incident.incidentId} is already CLOSED."))
        }
        val expectedStep = incident.stage.stepNumber + 1
        if (nextStage.stepNumber != expectedStep) {
            val expected = IncidentStage.entries.first { it.stepNumber == expectedStep }
            return Result.failure(
                IllegalStateException("Invalid transition ${incident.stage.label} -> ${nextStage.label}. Required next stage: ${expected.label}.")
            )
        }
        if (nextStage == IncidentStage.CONTAIN && incident.severity.weight >= SocSeverity.HIGH.weight && !founderApproved) {
            return Result.failure(
                SecurityException("Founder authorization is required before entering CONTAIN on a ${incident.severity.label} incident.")
            )
        }
        val verifiedNow = incident.resolutionVerified || resolutionVerified
        val cleanEvidence = newEvidence.trim()
        val updatedRetest = if (nextStage == IncidentStage.RETEST && cleanEvidence.isNotEmpty()) {
            cleanEvidence
        } else {
            incident.retestEvidence
        }
        if (nextStage == IncidentStage.CLOSE && (!verifiedNow || updatedRetest.isBlank())) {
            return Result.failure(
                IllegalStateException("Cannot CLOSE incident without verified resolution and recorded retest evidence.")
            )
        }
        val cleanNote = note.trim().ifBlank { "Advanced to ${nextStage.label}" }
        val timelineEntry = IncidentTimelineEntry(
            timestampMillis = nowMillis,
            stage = nextStage,
            actor = actor.trim().ifBlank { incident.responsibleAgent },
            note = cleanNote,
            founderApproved = founderApproved
        )
        val mergedEvidence = if (cleanEvidence.isNotEmpty()) incident.evidenceItems + cleanEvidence else incident.evidenceItems
        return Result.success(
            incident.copy(
                stage = nextStage,
                evidenceItems = mergedEvidence,
                containmentFounderApproved = incident.containmentFounderApproved || (nextStage == IncidentStage.CONTAIN && founderApproved),
                resolutionVerified = verifiedNow,
                retestEvidence = updatedRetest,
                closedAtMillis = if (nextStage == IncidentStage.CLOSE) nowMillis else null,
                timeline = incident.timeline + timelineEntry
            )
        )
    }

    // ==================== PRODUCTION SECURITY & DEPLOYMENT GATES ====================

    /**
     * 8-Step Smart Contract / NFT Deployment Gate.
     * Any open unresolved CRITICAL vulnerability targeting the contract (or global smart-contract scope)
     * MUST block deployment unless covered by an active, non-expired Founder-approved exception.
     */
    fun evaluateContractDeploymentGate(
        evidence: ContractGateEvidence,
        vulnerabilities: List<SecurityVulnerabilityRecord>,
        exceptions: List<SecurityExceptionRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): DeploymentGateVerdict {
        val relevantCriticals = vulnerabilities.filter { v ->
            v.severity == SocSeverity.CRITICAL &&
                v.status != VulnerabilityStatus.RESOLVED &&
                (v.assetName.equals(evidence.contractName, ignoreCase = true) ||
                    v.assetName.contains(evidence.contractName, ignoreCase = true) ||
                    v.assetId.equals("global_contracts", ignoreCase = true))
        }
        val appliedExceptions = mutableListOf<String>()
        val unmitigatedCriticals = mutableListOf<String>()
        relevantCriticals.forEach { vuln ->
            val activeExc = exceptions.firstOrNull {
                it.vulnerabilityId == vuln.vulnId && it.isActiveAt(nowMillis)
            }
            if (activeExc != null) {
                appliedExceptions.add(activeExc.exceptionId)
            } else {
                unmitigatedCriticals.add(vuln.vulnId)
            }
        }

        val staticPassed = evidence.staticAnalysisReport?.passedDeploymentGate == true
        val noCriticalOpen = unmitigatedCriticals.isEmpty() && !evidence.emergencyPauseActive

        val checks = listOf(
            GateCheckItem(1, "Compile Verified (Solidity 0.8.23)", evidence.compiledVerified, if (evidence.compiledVerified) "Source compiled cleanly" else "Pending Foundry/solc compilation"),
            GateCheckItem(2, "Unit Tests Passed", evidence.unitTestsPassed, if (evidence.unitTestsPassed) "Test suite passed" else "Run forge test before deploying"),
            GateCheckItem(3, "Static Analysis Passed", staticPassed, evidence.staticAnalysisReport?.let { "${it.highCount} HIGH, ${it.mediumCount} MED (not a formal audit)" } ?: "Static scan not run yet"),
            GateCheckItem(4, "Zero Unresolved CRITICAL Findings", noCriticalOpen, when {
                evidence.emergencyPauseActive -> "BLOCKED: Emergency Pause active"
                unmitigatedCriticals.isNotEmpty() -> "BLOCKED by ${unmitigatedCriticals.joinToString(", ")}"
                appliedExceptions.isNotEmpty() -> "Covered by active exception(s): ${appliedExceptions.joinToString(", ")}"
                else -> "No open CRITICAL findings"
            }),
            GateCheckItem(5, "Permission & Role Review", evidence.permissionsReviewed, if (evidence.permissionsReviewed) "Access modifiers & timelock verified" else "Confirm owner/admin/role scopes"),
            GateCheckItem(6, "Base Mainnet (8453) Simulation", evidence.simulatedOnBaseMainnet, if (evidence.simulatedOnBaseMainnet) "Simulated against Chain 8453" else "Run dry-run simulation"),
            GateCheckItem(7, "Explicit Owner Wallet Authorization", evidence.ownerAuthorized, if (evidence.ownerAuthorized) "Founder explicitly authorized" else "Requires explicit wallet confirmation"),
            GateCheckItem(8, "Deploy & BaseScan Source Verification Ready", evidence.securityChecksReviewed, if (evidence.securityChecksReviewed) "Checklist confirmed — verify source post-deploy" else "Confirm post-deploy verification plan")
        )

        val allowed = checks.all { it.passed }
        val summary = when {
            evidence.emergencyPauseActive -> "BLOCKED: Emergency Pause is active. Founder with MFA must resume operations."
            unmitigatedCriticals.isNotEmpty() -> "BLOCKED: ${unmitigatedCriticals.size} unresolved CRITICAL vulnerability(s) without an active security exception."
            !allowed -> "HOLD: ${checks.count { !it.passed }} of 8 gate step(s) incomplete."
            appliedExceptions.isNotEmpty() -> "CLEARED WITH EXCEPTION (${appliedExceptions.joinToString(", ")}) — formal external audit still recommended before high-value mainnet launch."
            else -> "CLEARED FOR STAGING — static & gate checks passed (static analysis is not a formal external audit)."
        }

        return DeploymentGateVerdict(
            gateName = "8-Step Smart Contract / NFT Deployment Gate",
            targetName = evidence.contractName,
            allowed = allowed,
            checks = checks,
            blockingCriticalIds = unmitigatedCriticals,
            appliedExceptionIds = appliedExceptions,
            summary = summary
        )
    }

    /**
     * 11-Step Application Production Release Gate.
     */
    fun evaluateAppReleaseGate(
        evidence: AppReleaseGateEvidence,
        vulnerabilities: List<SecurityVulnerabilityRecord>,
        exceptions: List<SecurityExceptionRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): DeploymentGateVerdict {
        val openCriticals = vulnerabilities.filter {
            it.severity == SocSeverity.CRITICAL && it.status != VulnerabilityStatus.RESOLVED
        }
        val appliedExceptions = mutableListOf<String>()
        val unmitigatedCriticals = mutableListOf<String>()
        openCriticals.forEach { vuln ->
            val activeExc = exceptions.firstOrNull {
                it.vulnerabilityId == vuln.vulnId && it.isActiveAt(nowMillis)
            }
            if (activeExc != null) appliedExceptions.add(activeExc.exceptionId)
            else unmitigatedCriticals.add(vuln.vulnId)
        }

        val checks = listOf(
            GateCheckItem(1, "Clean Release Build & Compile", evidence.buildAndCompilePassed, if (evidence.buildAndCompilePassed) "Compiled" else "Build required"),
            GateCheckItem(2, "Automated Unit & Acceptance Tests", evidence.automatedTestsPassed, if (evidence.automatedTestsPassed) "Tests passed" else "Tests incomplete"),
            GateCheckItem(3, "Secrets Hygiene (Zero Hardcoded Keys)", evidence.secretsHygieneVerified, if (evidence.secretsHygieneVerified) "Verified" else "Run verifyAnikaSecretsHygiene"),
            GateCheckItem(4, "Dependency & Supply-Chain Review", evidence.dependencyAuditReviewed, if (evidence.dependencyAuditReviewed) "Pinned & reviewed" else "Audit dependencies"),
            GateCheckItem(5, "Manifest & Least-Privilege Permissions", evidence.manifestPermissionsVerified, if (evidence.manifestPermissionsVerified) "Policy verified" else "Run verifyAnikaManifestPolicy"),
            GateCheckItem(6, "HTTPS-Only & Transport Security", evidence.httpsAndTlsEnforced, if (evidence.httpsAndTlsEnforced) "HTTPS enforced" else "Verify TLS"),
            GateCheckItem(7, "RBAC & MFA Enforcement", evidence.rbacAndMfaEnforced, if (evidence.rbacAndMfaEnforced) "Enforced" else "Enable MFA/RBAC"),
            GateCheckItem(8, "Wallet Guardian & 0.05/0.10 ETH Policy", evidence.walletGuardianActive, if (evidence.walletGuardianActive) "Active" else "Verify guardian"),
            GateCheckItem(9, "AI Agent Security Gateway", evidence.aiGatewayActive, if (evidence.aiGatewayActive) "Active" else "Verify gateway"),
            GateCheckItem(10, "Security Test Evidence & Zero Unresolved Criticals", evidence.securityTestingRecorded && unmitigatedCriticals.isEmpty() && !evidence.emergencyPauseActive, when {
                evidence.emergencyPauseActive -> "BLOCKED: Emergency Pause active"
                unmitigatedCriticals.isNotEmpty() -> "BLOCKED by CRITICAL: ${unmitigatedCriticals.joinToString(", ")}"
                !evidence.securityTestingRecorded -> "No security test/scan record logged yet"
                else -> "Recorded (${appliedExceptions.size} active exception(s))"
            }),
            GateCheckItem(11, "Explicit Founder Release Sign-Off", evidence.founderReleaseApproved, if (evidence.founderReleaseApproved) "Signed off" else "Awaiting Founder sign-off")
        )

        val allowed = checks.all { it.passed }
        val summary = when {
            evidence.emergencyPauseActive -> "BLOCKED: Emergency Pause active."
            unmitigatedCriticals.isNotEmpty() -> "BLOCKED: ${unmitigatedCriticals.size} open CRITICAL issue(s) must be resolved or have an active approved exception."
            !allowed -> "HOLD: ${checks.count { !it.passed }} of 11 release gate checks incomplete."
            else -> "RELEASE GATE PASSED (${evidence.appVersionLabel})."
        }
        return DeploymentGateVerdict(
            gateName = "11-Step Application Production Release Gate",
            targetName = evidence.appVersionLabel,
            allowed = allowed,
            checks = checks,
            blockingCriticalIds = unmitigatedCriticals,
            appliedExceptionIds = appliedExceptions,
            summary = summary
        )
    }

    /**
     * Computes strictly factual Security Performance Dashboard metrics directly from persisted records.
     * NEVER fabricates percentage scores or simulated live-monitoring counts.
     */
    fun computeSecurityDashboardMetrics(
        assets: List<MonitoredSecurityAsset>,
        vulnerabilities: List<SecurityVulnerabilityRecord>,
        testHistory: List<SecurityTestRecord>,
        incidents: List<SecurityIncidentRecord>,
        exceptions: List<SecurityExceptionRecord>,
        blueTeamEvents: List<BlueTeamSecurityEvent>,
        walletGuardianAlertCount: Int,
        aiGatewayBlockedCount: Int,
        emergencyPauseActive: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): SecurityDashboardMetrics {
        val openVulns = vulnerabilities.filter { it.status != VulnerabilityStatus.RESOLVED }
        val resolvedVulns = vulnerabilities.count { it.status == VulnerabilityStatus.RESOLVED }
        val critOpen = openVulns.count { it.severity == SocSeverity.CRITICAL }
        val highOpen = openVulns.count { it.severity == SocSeverity.HIGH }
        val medOpen = openVulns.count { it.severity == SocSeverity.MEDIUM }
        val lowInfoOpen = openVulns.count { it.severity == SocSeverity.LOW || it.severity == SocSeverity.INFO }

        val activeExc = exceptions.count { it.isActiveAt(nowMillis) }
        val expiredExc = exceptions.size - activeExc
        val unmitigatedCrit = openVulns.count { v ->
            v.severity == SocSeverity.CRITICAL && exceptions.none { it.vulnerabilityId == v.vulnId && it.isActiveAt(nowMillis) }
        }
        val latestTest = testHistory.maxByOrNull { it.executedAtMillis }
        val readiness = when {
            emergencyPauseActive -> "PAUSED"
            unmitigatedCrit > 0 -> "BLOCKED_CRITICAL"
            testHistory.isEmpty() -> "NO_SCANS_YET"
            else -> "READY_FOR_GATE_REVIEW"
        }
        return SecurityDashboardMetrics(
            monitoredAssetsTotal = assets.size,
            redTeamAuthorizedAssets = assets.count { it.authorizedForRedTeam },
            criticalOpen = critOpen,
            highOpen = highOpen,
            mediumOpen = medOpen,
            lowOrInfoOpen = lowInfoOpen,
            totalOpenVulnerabilities = openVulns.size,
            resolvedVulnerabilities = resolvedVulns,
            activeExceptions = activeExc,
            expiredExceptions = expiredExc,
            totalScansRecorded = testHistory.size,
            lastScanTimestampMillis = latestTest?.executedAtMillis,
            lastScanTool = latestTest?.testingTool,
            externalPentestsRecorded = testHistory.count { it.testType == SecurityTestType.PENTEST_EXTERNAL },
            activeIncidents = incidents.count { it.stage != IncidentStage.CLOSE },
            closedIncidents = incidents.count { it.stage == IncidentStage.CLOSE },
            walletGuardianAlerts = walletGuardianAlertCount,
            aiGatewayBlocks = aiGatewayBlockedCount,
            blueTeamEventsTotal = blueTeamEvents.size,
            emergencyPauseActive = emergencyPauseActive,
            deploymentReadinessStatus = readiness
        )
    }

    /**
     * Exports factual Markdown compliance & security audit evidence for Nexus Drive storage.
     * Clearly distinguishes static analysis / automated scans from formal audits & pentests.
     */
    fun exportComplianceEvidenceMarkdown(
        metrics: SecurityDashboardMetrics,
        assets: List<MonitoredSecurityAsset>,
        vulnerabilities: List<SecurityVulnerabilityRecord>,
        testHistory: List<SecurityTestRecord>,
        incidents: List<SecurityIncidentRecord>,
        exceptions: List<SecurityExceptionRecord>,
        intruderConfigured: Boolean
    ): String = buildString {
        appendLine("# ANIKA NEXUS — SECURITY INTELLIGENCE & COMPLIANCE EVIDENCE")
        appendLine()
        appendLine("> **Honest Reporting Notice:** Automated static analysis, scoped Red Team checks, and vulnerability scans are NOT equivalent to a formal third-party smart contract audit or full human penetration test.")
        appendLine()
        appendLine("## 1. Live Posture Summary (Factual Counts Only)")
        appendLine("- Deployment Readiness: **${metrics.deploymentReadinessStatus}**")
        appendLine("- Emergency Pause Active: **${metrics.emergencyPauseActive}**")
        appendLine("- Intruder API Integration: **${if (intruderConfigured) "Configured (Keystore-sealed Bearer token)" else "Not Configured (manual report import enabled)"}**")
        appendLine("- Monitored Assets: **${metrics.monitoredAssetsTotal}** (${metrics.redTeamAuthorizedAssets} authorized for Red Team)")
        appendLine("- Open Vulnerabilities: **${metrics.totalOpenVulnerabilities}** (Critical: ${metrics.criticalOpen}, High: ${metrics.highOpen}, Medium: ${metrics.mediumOpen}, Low/Info: ${metrics.lowOrInfoOpen})")
        appendLine("- Resolved Vulnerabilities: **${metrics.resolvedVulnerabilities}**")
        appendLine("- Security Tests Recorded: **${metrics.totalScansRecorded}** (External Pentests: ${metrics.externalPentestsRecorded})")
        appendLine("- Incidents: **${metrics.activeIncidents} active**, **${metrics.closedIncidents} closed**")
        appendLine("- Documented Exceptions: **${metrics.activeExceptions} active**, **${metrics.expiredExceptions} expired**")
        appendLine("- Wallet Guardian Alerts: **${metrics.walletGuardianAlerts}** | AI Gateway Blocks: **${metrics.aiGatewayBlocks}**")
        appendLine()
        appendLine("## 2. Monitored Assets (${assets.size})")
        assets.forEach { a ->
            appendLine("- `${a.assetId}` | ${a.name} (${a.type.label}) | Env: ${a.environment} | RedTeamAuthorized: ${a.authorizedForRedTeam} | Target: `${a.identifier}`")
        }
        appendLine()
        appendLine("## 3. Security Test History (${testHistory.size})")
        if (testHistory.isEmpty()) {
            appendLine("_No security tests or external penetration test reports have been recorded yet._")
        } else {
            testHistory.forEach { t ->
                appendLine("- **${t.testId}** | Tool: ${t.testingTool} | Type: ${t.testType.label} | Target: ${t.targetName} | Status: ${t.finalStatus} | Findings: ${t.findingsTotal} (C:${t.criticalCount}/H:${t.highCount}/M:${t.mediumCount}/L:${t.lowOrInfoCount})")
                appendLine("  - Remediation: ${t.remediationSummary} | Retest: ${t.retestSummary}")
            }
        }
        appendLine()
        appendLine("## 4. Vulnerability Register (${vulnerabilities.size})")
        if (vulnerabilities.isEmpty()) {
            appendLine("_No vulnerability records logged._")
        } else {
            vulnerabilities.forEach { v ->
                appendLine("- [${v.severity.label}] **${v.vulnId}** (${v.status.label}) — ${v.title} on ${v.assetName} | Tool: ${v.sourceTool}")
                if (v.remediationPlan.isNotBlank()) appendLine("  - Remediation: ${v.remediationPlan}")
                if (v.retestResult.isNotBlank()) appendLine("  - Retest: ${v.retestResult}")
            }
        }
        appendLine()
        appendLine("## 5. Documented Security Exceptions (${exceptions.size})")
        if (exceptions.isEmpty()) {
            appendLine("_None._")
        } else {
            exceptions.forEach { e ->
                appendLine("- **${e.exceptionId}** for `${e.vulnerabilityId}` (${e.targetName}) | Approved by: ${e.approvedBy} (MFA=${e.mfaVerified}) | Rationale: ${e.rationale}")
            }
        }
        appendLine()
        appendLine("## 6. Incident Response Records (${incidents.size})")
        if (incidents.isEmpty()) {
            appendLine("_None._")
        } else {
            incidents.forEach { inc ->
                appendLine("- **${inc.incidentId}** [${inc.severity.label}] Stage: ${inc.stage.label} — ${inc.title} (Target: ${inc.targetAsset}, Timeline entries: ${inc.timeline.size})")
            }
        }
    }

    private fun extractHost(rawUrl: String): String? = runCatching {
        URI(rawUrl.trim()).host?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun sha256Hex(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "0x" + bytes.joinToString("") { "%02x".format(it) }
    }
}
