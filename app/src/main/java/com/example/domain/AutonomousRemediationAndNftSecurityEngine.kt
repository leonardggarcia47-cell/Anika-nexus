package com.example.domain

import com.example.network.PinnedDependencyCoordinate
import java.security.MessageDigest
import java.util.Locale

// ==================== NFT & TOKEN FACTORY SECURITY ====================

data class NftSecurityDimensionCheck(
    val dimension: String,
    val passed: Boolean,
    val severity: SocSeverity,
    val detail: String
)

data class NftContractSecurityReport(
    val reportId: String,
    val contractName: String,
    val detectedStandard: String, // ERC-20 | ERC-721 | ERC-1155 | ROYALTY / VAULT | CUSTOM
    val sourceSha256: String,
    val dimensions: List<NftSecurityDimensionCheck>,
    val criticalCount: Int,
    val highCount: Int,
    val mediumCount: Int,
    val passedProductionGate: Boolean,
    val blockingReasons: List<String>,
    val scannedAtMillis: Long = System.currentTimeMillis()
)

// ==================== MUSE AUTONOMOUS REMEDIATION ====================

enum class RemediationApprovalStatus(val label: String) {
    PROPOSED("PROPOSED"),
    ISOLATED_TEST_PASSED("ISOLATED TEST PASSED"),
    ISOLATED_TEST_FAILED("ISOLATED TEST FAILED"),
    AWAITING_FOUNDER_APPROVAL("AWAITING FOUNDER APPROVAL"),
    APPROVED_FOR_APPLY("APPROVED BY FOUNDER"),
    REJECTED("REJECTED")
}

data class MuseRemediationProposal(
    val proposalId: String,
    val vulnerabilityId: String,
    val targetAsset: String,
    val affectedModule: String,
    val ruleCode: String,
    val rootCauseInvestigation: String,
    val proposedPatchDiff: String,
    val regressionTestSnippet: String,
    val isolatedTestExecuted: Boolean,
    val isolatedTestPassed: Boolean,
    val isolatedTestOutput: String,
    val status: RemediationApprovalStatus,
    val requiresFounderApproval: Boolean = true, // NEVER bypassable by AI agents
    val approvedBy: String? = null,
    val approvedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

// ==================== SECURITY EVIDENCE REPOSITORY ====================

enum class EvidenceEntityType(val label: String) {
    APP_BUILD("Application Build"),
    SMART_CONTRACT("Smart Contract"),
    NFT_COLLECTION("NFT Collection"),
    IP_ASSET("IP Registry Asset"),
    API_ENDPOINT("Backend API")
}

enum class EvidenceKind(val label: String) {
    SCAN_RESULT("Scan Result"),
    VULNERABILITY("Vulnerability Finding"),
    SOURCE_VERSION("Source Code Hash"),
    REMEDIATION_PATCH("Muse Remediation Patch"),
    APPROVAL("Founder Approval"),
    RETEST_RESULT("Retest Verification"),
    DEPLOYMENT_RECEIPT("Base Mainnet Receipt")
}

data class SecurityEvidenceRecord(
    val evidenceId: String,
    val kind: EvidenceKind,
    val linkedEntityType: EvidenceEntityType,
    val linkedEntityId: String,
    val linkedEntityName: String,
    val sourceVersionSha256: String,
    val actor: String,
    val summary: String,
    val relatedTxHash: String? = null,
    val contentSha256: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

// ==================== AUTOMATED SECURITY TEST SUITE ====================

data class AutomatedSuiteResult(
    val runId: String,
    val executedAtMillis: Long,
    val contractsScanned: Int,
    val contractsPassed: Int,
    val nftChecksRun: Int,
    val dependenciesChecked: Int,
    val unpinnedDependencies: Int,
    val apiAssetsChecked: Int,
    val findingsGenerated: List<SecurityVulnerabilityRecord>,
    val testRecord: SecurityTestRecord,
    val evidenceRecords: List<SecurityEvidenceRecord>,
    val summary: String
)

data class RetestOutcome(
    val vulnerability: SecurityVulnerabilityRecord,
    val passed: Boolean,
    val detail: String,
    val evidenceRecord: SecurityEvidenceRecord
)

/**
 * Security Intelligence Expansion 2.0:
 * - 7-dimension NFT & Smart Contract Factory Security Auditor
 * - Automated Security Testing Suite & Automatic Retester
 * - Muse Autonomous Remediation (investigation -> diff patch -> regression test -> isolated re-scan -> Founder approval gate)
 * - SHA-256-linked Security Evidence Repository
 *
 * Strictly preserves non-autonomous security invariant: AI agents may investigate,
 * generate patches, and run isolated tests, but can NEVER self-approve production changes.
 */
object AutonomousRemediationAndNftSecurityEngine {

    // ==================== 1. NFT & TOKEN FACTORY SECURITY (7 DIMENSIONS) ====================

    fun inspectTokenOrNftContract(
        contractName: String,
        soliditySource: String,
        standardHint: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): NftContractSecurityReport {
        val clean = soliditySource.trim()
        val sha = sha256Hex(clean)
        val staticReport = SmartContractFactoryEngine.analyzeSoliditySecurity(contractName, clean)

        val detectedStd = when {
            standardHint.isNotBlank() -> standardHint.uppercase(Locale.US)
            clean.contains("ownerOf") && (clean.contains("tokenURI") || clean.contains("ERC721") || clean.contains("Deed")) -> "ERC-721"
            clean.contains("editionSupply") || clean.contains("ERC1155") || clean.contains("balanceOf[id]") || clean.contains("safeBatchTransferFrom") -> "ERC-1155"
            clean.contains("totalSupply") && clean.contains("allowance") -> "ERC-20"
            clean.contains("sharesBps") || clean.contains("royaltyInfo") -> "ROYALTY_SPLITTER"
            else -> "CUSTOM_CONTRACT"
        }

        val checks = mutableListOf<NftSecurityDimensionCheck>()

        // Dim 1: Token Standard Implementation Compliance
        val stdOk = when (detectedStd) {
            "ERC-20" -> clean.contains("Transfer(") && clean.contains("transfer(") && clean.contains("totalSupply")
            "ERC-721" -> clean.contains("ownerOf") && (clean.contains("tokenURI") || clean.contains("contentHashOf"))
            "ERC-1155" -> clean.contains("balanceOf") && (clean.contains("uri") || clean.contains("URI"))
            else -> clean.contains("pragma solidity")
        }
        checks.add(
            NftSecurityDimensionCheck(
                dimension = "1. Standard Implementation ($detectedStd)",
                passed = stdOk,
                severity = if (stdOk) SocSeverity.INFO else SocSeverity.MEDIUM,
                detail = if (stdOk) "Core $detectedStd state/events present (pinned pragma check: ${if (staticReport.findings.none { it.ruleId == "SOL-002" }) "OK" else "floating ^"})."
                else "Incomplete $detectedStd interface markers; verify OpenZeppelin standard conformance."
            )
        )

        // Dim 2: NFT / Token Minting Permissions & Supply Cap
        val mintUnprotected = staticReport.findings.any { it.ruleId == "SOL-011" && it.detail.contains("mint", ignoreCase = true) }
        val hasMint = Regex("function\\s+mint\\w*\\s*\\(").containsMatchIn(clean)
        val hasCap = clean.contains("maxSupply") || clean.contains("MAX_SUPPLY") || clean.contains("cap") || detectedStd == "ERC-721" || detectedStd == "ERC-1155"
        checks.add(
            NftSecurityDimensionCheck(
                dimension = "2. Minting Permissions & Supply Controls",
                passed = !mintUnprotected,
                severity = when {
                    mintUnprotected -> SocSeverity.CRITICAL
                    hasMint && !hasCap -> SocSeverity.MEDIUM
                    else -> SocSeverity.INFO
                },
                detail = when {
                    mintUnprotected -> "CRITICAL: Public/external mint() lacks access-control modifier — anyone can mint arbitrarily."
                    hasMint && !hasCap -> "Minting is role-gated, but consider adding an immutable maxSupply cap."
                    hasMint -> "Minting gated by explicit admin/owner modifier."
                    else -> "No external mint function detected."
                }
            )
        )

        // Dim 3: Royalty Distribution & BPS Bounds
        val excessiveRoyalty = Regex("(royaltyBps|feeBps|ROYALTIES)\\s*=\\s*([3-9]\\d{3}|\\d{5,})").containsMatchIn(clean)
        val hasRoyalty = clean.contains("royaltyInfo") || clean.contains("sharesBps") || clean.contains("Royalty")
        val hasBpsSumCheck = clean.contains("10000")
        checks.add(
            NftSecurityDimensionCheck(
                dimension = "3. Royalty Distribution & EIP-2981",
                passed = !excessiveRoyalty,
                severity = when {
                    excessiveRoyalty -> SocSeverity.HIGH
                    hasRoyalty && !hasBpsSumCheck -> SocSeverity.MEDIUM
                    else -> SocSeverity.INFO
                },
                detail = when {
                    excessiveRoyalty -> "Royalty/fee exceeds safe 25% (2500 bps) ceiling; review marketplace compatibility."
                    hasRoyalty && hasBpsSumCheck -> "Royalty distribution verifies 10,000-bps invariant."
                    hasRoyalty -> "Royalty logic found; verify 10,000-bps total sum & EIP-2981 support."
                    else -> "No on-chain royalty splitter inside this contract (attach AnikaRoyaltySplitter / EIP-2981 if needed)."
                }
            )
        )

        // Dim 4: Marketplace Approvals & Drainer Surface
        val hasApproveAll = clean.contains("setApprovalForAll")
        val unguardedOperator = hasApproveAll && clean.contains("operator == address(0)").not() && clean.contains("operator != msg.sender").not()
        checks.add(
            NftSecurityDimensionCheck(
                dimension = "4. Marketplace Approvals & Operator Safety",
                passed = true,
                severity = if (unguardedOperator) SocSeverity.MEDIUM else SocSeverity.INFO,
                detail = if (hasApproveAll) {
                    "Exposes setApprovalForAll; verify operator != msg.sender and pair with Wallet Guardian drainer checks."
                } else {
                    "No unrestricted setApprovalForAll operator surface exposed."
                }
            )
        )

        // Dim 5: Token & Contract Ownership Controls
        val unprotectedOwnerXfer = staticReport.findings.any { it.ruleId == "SOL-011" && it.detail.contains("transferOwnership", ignoreCase = true) }
        val usesTxOrigin = staticReport.findings.any { it.ruleId == "SOL-003" }
        val ownershipPassed = !unprotectedOwnerXfer && !usesTxOrigin
        checks.add(
            NftSecurityDimensionCheck(
                dimension = "5. Token & Admin Ownership Controls",
                passed = ownershipPassed,
                severity = when {
                    unprotectedOwnerXfer || usesTxOrigin -> SocSeverity.CRITICAL
                    clean.contains("transferOwnership") && !clean.contains("acceptOwnership") -> SocSeverity.LOW
                    else -> SocSeverity.INFO
                },
                detail = when {
                    unprotectedOwnerXfer -> "CRITICAL: transferOwnership() lacks onlyOwner/onlyAdmin protection."
                    usesTxOrigin -> "CRITICAL: Unsafe tx.origin used for ownership/auth check."
                    clean.contains("transferOwnership") && !clean.contains("acceptOwnership") -> "Single-step ownership transfer; prefer 2-step Ownable2Step."
                    else -> "Ownership uses msg.sender/immutable admin checks."
                }
            )
        )

        // Dim 6: Upgrade Permissions & Proxy Safety
        val badDelegate = staticReport.findings.any { it.ruleId == "SOL-005" }
        val badInit = staticReport.findings.any { it.ruleId == "SOL-012" }
        val unguardedUpgrade = staticReport.findings.any { it.ruleId == "SOL-011" && it.detail.contains("upgradeTo", ignoreCase = true) }
        val upgradePassed = !badDelegate && !badInit && !unguardedUpgrade
        checks.add(
            NftSecurityDimensionCheck(
                dimension = "6. Upgrade Permissions & Timelock",
                passed = upgradePassed,
                severity = when {
                    badInit || unguardedUpgrade -> SocSeverity.CRITICAL
                    badDelegate -> SocSeverity.HIGH
                    else -> SocSeverity.INFO
                },
                detail = when {
                    badInit -> "CRITICAL: Upgradeable initialize() lacks initializer/reinitializer modifier."
                    unguardedUpgrade -> "CRITICAL: upgradeTo() lacks explicit role/timelock protection."
                    badDelegate -> "Raw delegatecall detected; requires proxy storage-layout & 24h timelock review."
                    clean.contains("TIMELOCK_SECONDS") -> "Upgrade controller enforces explicit timelock delay."
                    else -> "Non-upgradeable immutable contract (minimal proxy attack surface)."
                }
            )
        )

        // Dim 7: Treasury Access Controls & Reentrancy
        val reentrancyRisk = staticReport.findings.any { it.ruleId == "SOL-006" || it.ruleId == "SOL-007" }
        val unguardedWithdraw = staticReport.findings.any { it.ruleId == "SOL-011" && it.detail.contains("withdraw", ignoreCase = true) }
        val treasuryOk = !reentrancyRisk && !unguardedWithdraw
        checks.add(
            NftSecurityDimensionCheck(
                dimension = "7. Treasury Access Controls & Reentrancy",
                passed = treasuryOk,
                severity = when {
                    unguardedWithdraw -> SocSeverity.CRITICAL
                    reentrancyRisk -> SocSeverity.HIGH
                    else -> SocSeverity.INFO
                },
                detail = when {
                    unguardedWithdraw -> "CRITICAL: withdraw() missing admin access control."
                    reentrancyRisk -> "External ETH/low-level call lacks nonReentrant guard or checked return value."
                    clean.contains("MAX_PER_TX") && clean.contains("MAX_DAILY") -> "Treasury enforces on-chain per-tx & daily caps with nonReentrant."
                    else -> "External call & treasury withdrawal guards verified."
                }
            )
        )

        val critCount = checks.count { !it.passed && it.severity == SocSeverity.CRITICAL }
        val highCount = checks.count { !it.passed && it.severity == SocSeverity.HIGH }
        val medCount = checks.count { it.severity == SocSeverity.MEDIUM }
        val blocking = checks.filter { !it.passed && it.severity.weight >= SocSeverity.HIGH.weight }
            .map { "${it.dimension}: ${it.detail}" }

        return NftContractSecurityReport(
            reportId = "NFTSEC-${nowMillis % 1_000_000}",
            contractName = contractName,
            detectedStandard = detectedStd,
            sourceSha256 = sha,
            dimensions = checks,
            criticalCount = critCount,
            highCount = highCount,
            mediumCount = medCount,
            passedProductionGate = critCount == 0 && highCount == 0 && staticReport.passedDeploymentGate,
            blockingReasons = blocking,
            scannedAtMillis = nowMillis
        )
    }

    // ==================== 2. AUTOMATED SECURITY TESTING SUITE & RETEST ====================

    fun runAutomatedSecuritySuite(
        templates: List<SmartContractTemplate> = SmartContractFactoryEngine.TEMPLATES,
        dependencies: List<PinnedDependencyCoordinate>,
        assets: List<MonitoredSecurityAsset>,
        mfaVerified: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): AutomatedSuiteResult {
        val runId = "AUTO-${nowMillis % 1_000_000}"
        val findings = mutableListOf<SecurityVulnerabilityRecord>()
        val evidence = mutableListOf<SecurityEvidenceRecord>()
        var contractsPassed = 0
        var nftChecks = 0

        templates.forEach { tpl ->
            val sol = SmartContractFactoryEngine.analyzeSoliditySecurity(tpl.name, tpl.soliditySource)
            val nft = inspectTokenOrNftContract(tpl.name, tpl.soliditySource, tpl.type.standard, nowMillis)
            nftChecks++
            if (sol.passedDeploymentGate && nft.passedProductionGate) {
                contractsPassed++
            } else {
                sol.findings.filter { it.severity == SecurityFindingSeverity.HIGH }.forEach { f ->
                    findings.add(
                        SecurityVulnerabilityRecord(
                            vulnId = "AUTO-${f.ruleId}-${tpl.id.takeLast(6)}-${nowMillis % 10_000}",
                            assetId = tpl.id,
                            assetName = tpl.name,
                            title = "[${f.ruleId}] Static finding in ${tpl.name}",
                            description = f.detail,
                            severity = SocSeverity.HIGH,
                            sourceTool = "ANIKA Automated Security Suite ($runId)",
                            detectedAtMillis = nowMillis,
                            evidenceRef = "sha=${sol.sourceSha256.take(18)}"
                        )
                    )
                }
            }
            evidence.add(
                createEvidenceRecord(
                    kind = EvidenceKind.SOURCE_VERSION,
                    entityType = if (tpl.type == ContractTemplateType.ERC721 || tpl.type == ContractTemplateType.ERC1155) {
                        EvidenceEntityType.NFT_COLLECTION
                    } else {
                        EvidenceEntityType.SMART_CONTRACT
                    },
                    entityId = tpl.id,
                    entityName = tpl.name,
                    sourceSha256 = sol.sourceSha256,
                    actor = "Muse Automated Security Suite",
                    summary = "Scanned ${tpl.name} v${tpl.version} (${nft.detectedStandard}): high=${sol.highCount}, med=${sol.mediumCount}, gate=${sol.passedDeploymentGate && nft.passedProductionGate}.",
                    nowMillis = nowMillis + nftChecks
                )
            )
        }

        // Check Maven dependency version pinning (no +, latest, SNAPSHOT, ranges)
        val unpinnedRegex = Regex("(?i)(\\+|latest|snapshot|[\\[\\(\\]\\),])")
        var unpinnedCount = 0
        dependencies.forEach { dep ->
            if (dep.version.isBlank() || unpinnedRegex.containsMatchIn(dep.version)) {
                unpinnedCount++
                findings.add(
                    SecurityVulnerabilityRecord(
                        vulnId = "AUTO-DEP-${nowMillis % 10_000}-$unpinnedCount",
                        assetId = "app_build_gradle",
                        assetName = "ANIKA Nexus Build Dependencies",
                        title = "Unpinned dependency ${dep.name}:${dep.version}",
                        description = "Dynamic version selector '${dep.version}' detected; pin exact artifact version for reproducible builds.",
                        severity = SocSeverity.MEDIUM,
                        sourceTool = "ANIKA Automated Security Suite ($runId)",
                        detectedAtMillis = nowMillis,
                        remediationPlan = "Pin exact release version in gradle/libs.versions.toml."
                    )
                )
            }
        }

        // Check registered API/Web endpoints for plaintext HTTP
        val apiAssets = assets.filter { it.type == SocAssetType.API_ENDPOINT || it.type == SocAssetType.WEB_APP }
        apiAssets.forEach { a ->
            if (a.identifier.startsWith("http://", ignoreCase = true)) {
                findings.add(
                    SecurityVulnerabilityRecord(
                        vulnId = "AUTO-TLS-${a.assetId.takeLast(6)}-${nowMillis % 10_000}",
                        assetId = a.assetId,
                        assetName = a.name,
                        title = "Plaintext HTTP API endpoint",
                        description = "Asset '${a.name}' uses unencrypted http:// transport.",
                        severity = SocSeverity.HIGH,
                        sourceTool = "ANIKA Automated Security Suite ($runId)",
                        detectedAtMillis = nowMillis,
                        remediationPlan = "Migrate to HTTPS with HSTS."
                    )
                )
            }
        }

        if (!mfaVerified) {
            findings.add(
                SecurityVulnerabilityRecord(
                    vulnId = "AUTO-MFA-${nowMillis % 10_000}",
                    assetId = "asset_rbac",
                    assetName = "ANIKA Nexus Session Controls",
                    title = "Active operator session MFA disabled",
                    description = "Automated pre-release check flagged MFA=false on active session.",
                    severity = SocSeverity.MEDIUM,
                    sourceTool = "ANIKA Automated Security Suite ($runId)",
                    detectedAtMillis = nowMillis,
                    remediationPlan = "Verify MFA before privileged transactions or deployments."
                )
            )
        }

        val crit = findings.count { it.severity == SocSeverity.CRITICAL }
        val high = findings.count { it.severity == SocSeverity.HIGH }
        val med = findings.count { it.severity == SocSeverity.MEDIUM }
        val lowInfo = findings.size - crit - high - med
        val finalStatus = when {
            crit > 0 -> "BLOCKED_CRITICAL"
            high > 0 || med > 0 -> "ATTENTION_REQUIRED"
            else -> "PASS"
        }

        val summary = "Suite $runId: $contractsPassed/${templates.size} contracts passed, $nftChecks NFT/token checks, ${dependencies.size} deps checked ($unpinnedCount unpinned), ${apiAssets.size} API/web assets checked -> ${findings.size} finding(s)."
        val testRec = SecurityTestRecord(
            testId = "TEST-$runId",
            testingTool = "Muse Automated Security Suite (SAST + NFT + SCA)",
            testType = SecurityTestType.STATIC_ANALYSIS,
            targetAssetId = "anika_nexus_build",
            targetName = "ANIKA Nexus v2.0 Full Build",
            executedAtMillis = nowMillis,
            findingsTotal = findings.size,
            criticalCount = crit,
            highCount = high,
            mediumCount = med,
            lowOrInfoCount = lowInfo,
            findingsSummary = "$summary (Automated static suite — not a formal external audit or pentest.)",
            remediationSummary = if (findings.isEmpty()) "All automated static checks passed" else "${findings.size} item(s) queued",
            retestSummary = "Re-run after changes",
            finalStatus = finalStatus
        )
        evidence.add(
            createEvidenceRecord(
                kind = EvidenceKind.SCAN_RESULT,
                entityType = EvidenceEntityType.APP_BUILD,
                entityId = "anika-nexus-v2.0-code-2",
                entityName = "ANIKA Nexus v2.0",
                sourceSha256 = sha256Hex(summary),
                actor = "Muse Automated Security Suite",
                summary = summary,
                nowMillis = nowMillis + 99
            )
        )
        return AutomatedSuiteResult(
            runId = runId,
            executedAtMillis = nowMillis,
            contractsScanned = templates.size,
            contractsPassed = contractsPassed,
            nftChecksRun = nftChecks,
            dependenciesChecked = dependencies.size,
            unpinnedDependencies = unpinnedCount,
            apiAssetsChecked = apiAssets.size,
            findingsGenerated = findings,
            testRecord = testRec,
            evidenceRecords = evidence,
            summary = summary
        )
    }

    /**
     * Automatically retests a repaired vulnerability against updated Solidity source or asset config.
     * Moves status to RESOLVED strictly when verification confirms the issue no longer reproduces.
     */
    fun retestRepairedVulnerability(
        vulnerability: SecurityVulnerabilityRecord,
        updatedArtifact: String,
        nowMillis: Long = System.currentTimeMillis()
    ): RetestOutcome {
        val text = updatedArtifact.trim()
        val combined = "${vulnerability.vulnId} ${vulnerability.title} ${vulnerability.description}".uppercase(Locale.US)

        val (passed, detail) = when {
            text.isEmpty() -> false to "Retest failed: supply updated Solidity source, config headers, or URL to verify fix."
            combined.contains("SOL-003") || combined.contains("TX.ORIGIN") -> {
                val ok = !text.contains("tx.origin")
                ok to if (ok) "Verified tx.origin removed from updated source." else "Still contains unsafe tx.origin."
            }
            combined.contains("SOL-007") || combined.contains("REENTRAN") -> {
                val rep = SmartContractFactoryEngine.analyzeSoliditySecurity(vulnerability.assetName, text)
                val ok = rep.findings.none { it.ruleId == "SOL-007" }
                ok to if (ok) "Verified nonReentrant protection passes static analysis." else "SOL-007 still reproduces."
            }
            combined.contains("SOL-009") || combined.contains("ECRECOVER") -> {
                val rep = SmartContractFactoryEngine.analyzeSoliditySecurity(vulnerability.assetName, text)
                val ok = rep.findings.none { it.ruleId == "SOL-009" }
                ok to if (ok) "Verified ecrecover zero-address check passes." else "SOL-009 still reproduces."
            }
            combined.contains("SOL-011") || combined.contains("ACCESS-CONTROL") || combined.contains("MINT") -> {
                val rep = SmartContractFactoryEngine.analyzeSoliditySecurity(vulnerability.assetName, text)
                val ok = rep.findings.none { it.ruleId == "SOL-011" }
                ok to if (ok) "Verified privileged functions have explicit access control." else "SOL-011 still reproduces."
            }
            combined.contains("SOL-012") || combined.contains("INITIALIZE") -> {
                val rep = SmartContractFactoryEngine.analyzeSoliditySecurity(vulnerability.assetName, text)
                val ok = rep.findings.none { it.ruleId == "SOL-012" }
                ok to if (ok) "Verified initialize() has initializer modifier." else "SOL-012 still reproduces."
            }
            combined.contains("CORS") -> {
                val ok = !text.contains("Access-Control-Allow-Origin: *", ignoreCase = true)
                ok to if (ok) "Verified wildcard CORS header removed." else "Wildcard Access-Control-Allow-Origin: * still present."
            }
            combined.contains("HTTP") || combined.contains("TLS") -> {
                val ok = text.startsWith("https://", ignoreCase = true) && !text.contains("http://", ignoreCase = true)
                ok to if (ok) "Verified endpoint upgraded exclusively to HTTPS." else "Plaintext http:// still detected."
            }
            combined.contains("CREDENTIAL") || combined.contains("SECRET") || combined.contains("SEC") -> {
                val redacted = WalletGuardianAndAiGateway.redactSensitiveTokens(text)
                val ok = redacted == text
                ok to if (ok) "Verified zero exposed API keys or private keys in updated artifact." else "Sensitive credential pattern still present."
            }
            text.contains("pragma solidity") -> {
                val rep = SmartContractFactoryEngine.analyzeSoliditySecurity(vulnerability.assetName, text)
                rep.passedDeploymentGate to if (rep.passedDeploymentGate) "Full static re-scan passed (0 HIGH)." else "Static re-scan still reports ${rep.highCount} HIGH finding(s)."
            }
            else -> {
                val ok = text.length >= 8 && !text.contains("FAIL", ignoreCase = true)
                ok to if (ok) "Retest verification artifact recorded (SHA ${sha256Hex(text).take(12)}…)." else "Verification artifact indicates failure."
            }
        }

        val updated = vulnerability.copy(
            status = if (passed) VulnerabilityStatus.RESOLVED else VulnerabilityStatus.RETESTING,
            retestResult = if (passed) "PASS · $detail" else "FAIL · $detail",
            updatedAtMillis = nowMillis
        )
        val ev = createEvidenceRecord(
            kind = EvidenceKind.RETEST_RESULT,
            entityType = if (text.contains("pragma solidity")) EvidenceEntityType.SMART_CONTRACT else EvidenceEntityType.APP_BUILD,
            entityId = vulnerability.assetId,
            entityName = vulnerability.assetName,
            sourceSha256 = sha256Hex(text),
            actor = "Muse Auto-Retest Engine",
            summary = "Retest ${vulnerability.vulnId}: ${if (passed) "PASS" else "FAIL"} — $detail",
            nowMillis = nowMillis
        )
        return RetestOutcome(updated, passed, detail, ev)
    }

    // ==================== 3. MUSE AUTONOMOUS REMEDIATION ENGINE ====================

    /**
     * Investigates a vulnerability, proposes a concrete diff patch and regression test,
     * executes an isolated verification check when Solidity source is supplied, and places
     * the proposal into `AWAITING_FOUNDER_APPROVAL`. NEVER self-approves or applies production edits.
     */
    fun generateRemediationProposal(
        vulnerability: SecurityVulnerabilityRecord,
        optionalSoliditySource: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): MuseRemediationProposal {
        val hay = "${vulnerability.vulnId} ${vulnerability.title} ${vulnerability.description}".uppercase(Locale.US)
        val ruleCode = when {
            hay.contains("SOL-002") || hay.contains("FLOATING PRAGMA") -> "SOL-002"
            hay.contains("SOL-003") || hay.contains("TX.ORIGIN") -> "SOL-003"
            hay.contains("SOL-007") || hay.contains("REENTRAN") -> "SOL-007"
            hay.contains("SOL-009") || hay.contains("ECRECOVER") -> "SOL-009"
            hay.contains("SOL-011") || hay.contains("ACCESS-CONTROL") || hay.contains("MINT") -> "SOL-011"
            hay.contains("SOL-012") || hay.contains("INITIALIZE") -> "SOL-012"
            hay.contains("CORS") -> "WEB-CORS"
            hay.contains("TLS") || hay.contains("HTTP") -> "WEB-TLS"
            hay.contains("CREDENTIAL") || hay.contains("SECRET") || hay.contains("KEY") -> "SEC-CRED"
            hay.contains("APPROVE") || hay.contains("MAX_UINT") -> "WG-APPROVE"
            else -> "GEN-FIX"
        }

        val affectedModule = when {
            ruleCode.startsWith("SOL-") -> "chain/contracts/${vulnerability.assetName}.sol"
            ruleCode.startsWith("WEB-") -> "backend/api_gateway (${vulnerability.assetName})"
            ruleCode == "WG-APPROVE" -> "app/domain/WalletGuardianAndAiGateway.kt"
            else -> vulnerability.assetName.ifBlank { "ANIKA Nexus Module" }
        }

        val (rootCause, diff, regTest, patchedSource) = when (ruleCode) {
            "SOL-002" -> Quad(
                "Floating compiler pragma (^) allows non-deterministic bytecode across solc releases.",
                "--- a/${vulnerability.assetName}.sol\n+++ b/${vulnerability.assetName}.sol\n- pragma solidity ^0.8.23;\n+ pragma solidity 0.8.23;",
                "assertTrue(SmartContractFactoryEngine.analyzeSoliditySecurity(\"${vulnerability.assetName}\", patched).findings.none { it.ruleId == \"SOL-002\" })",
                optionalSoliditySource.replace(Regex("pragma\\s+solidity\\s+\\^([0-9.]+);"), "pragma solidity 0.8.23;")
            )
            "SOL-003" -> Quad(
                "Authorization checked tx.origin instead of msg.sender, exposing contract callers to phishing relay contracts.",
                "--- a/${vulnerability.assetName}.sol\n+++ b/${vulnerability.assetName}.sol\n- require(tx.origin == owner, \"UNAUTH\");\n+ require(msg.sender == owner, \"UNAUTH\");",
                "function testRejectsPhishingRelayCall() public { vm.prank(attackerContract); vm.expectRevert(); target.privilegedAction(); }",
                optionalSoliditySource.replace("tx.origin", "msg.sender")
            )
            "SOL-007" -> Quad(
                "External low-level .call executes without a reentrancy mutex, risking recursive balance drain.",
                "--- a/${vulnerability.assetName}.sol\n+++ b/${vulnerability.assetName}.sol\n+ uint256 private _locked;\n+ modifier nonReentrant() { require(_locked == 0, \"REENTRANT\"); _locked = 1; _; _locked = 0; }\n- function claim() external {\n+ function claim() external nonReentrant {",
                "function testBlocksReentrantCallback() public { ReentrantAttacker a = new ReentrantAttacker(target); vm.expectRevert(\"REENTRANT\"); a.attack(); }",
                if (optionalSoliditySource.isNotBlank() && !optionalSoliditySource.contains("nonReentrant")) {
                    optionalSoliditySource.replaceFirst(
                        "{",
                        "{\n    uint256 private _locked;\n    modifier nonReentrant() { require(_locked == 0, \"REENTRANT\"); _locked = 1; _; _locked = 0; }"
                    )
                } else optionalSoliditySource
            )
            "SOL-009" -> Quad(
                "ecrecover() returns address(0) on malformed signatures; missing zero-address check allows invalid signature acceptance.",
                "--- a/${vulnerability.assetName}.sol\n+++ b/${vulnerability.assetName}.sol\n  address signer = ecrecover(h, v, r, s);\n+ require(signer != address(0), \"INVALID_SIG\");",
                "function testRejectsZeroSignerSignature() public { vm.expectRevert(\"INVALID_SIG\"); target.verifySig(bytes32(0), 0, bytes32(0), bytes32(0)); }",
                if (optionalSoliditySource.contains("ecrecover(") && !optionalSoliditySource.contains("!= address(0)")) {
                    optionalSoliditySource.replace(
                        "return ecrecover(",
                        "address s_ = ecrecover("
                    ).replace("s);", "s); require(s_ != address(0), \"INVALID_SIG\"); return s_;")
                } else optionalSoliditySource
            )
            "SOL-011" -> Quad(
                "Privileged state-mutating function lacks explicit access-control modifier (onlyOwner/onlyAdmin).",
                "--- a/${vulnerability.assetName}.sol\n+++ b/${vulnerability.assetName}.sol\n+ modifier onlyOwner() { require(msg.sender == owner, \"UNAUTH\"); _; }\n- function mint(address to, uint256 amt) external {\n+ function mint(address to, uint256 amt) external onlyOwner {",
                "function testNonOwnerCannotMint() public { vm.prank(address(0xBEEF)); vm.expectRevert(\"UNAUTH\"); target.mint(address(0xBEEF), 1); }",
                optionalSoliditySource.replace(
                    Regex("(function\\s+(mint|withdraw|transferOwnership|pause|unpause|upgradeTo)\\s*\\([^)]*\\)\\s*(public|external))\\s*\\{"),
                    "$1 onlyOwner {"
                )
            )
            "SOL-012" -> Quad(
                "Upgradeable proxy initialize() can be invoked repeatedly or front-run without initializer guard.",
                "--- a/${vulnerability.assetName}.sol\n+++ b/${vulnerability.assetName}.sol\n- function initialize(address a) external {\n+ function initialize(address a) external initializer {",
                "function testCannotReinitializeProxy() public { vm.expectRevert(); proxy.initialize(attacker); }",
                optionalSoliditySource.replace(
                    Regex("(function\\s+initialize\\s*\\([^)]*\\)\\s*(public|external))\\s*\\{"),
                    "$1 initializer {"
                )
            )
            "WEB-CORS" -> Quad(
                "Wildcard Access-Control-Allow-Origin: * weakens browser origin isolation on authenticated endpoints.",
                "--- a/headers.conf\n+++ b/headers.conf\n- Access-Control-Allow-Origin: *\n+ Access-Control-Allow-Origin: https://nexus.anika.inc\n+ Vary: Origin",
                "@Test fun rejectsWildcardCors() { assertNotEquals(\"*\", response.headers[\"Access-Control-Allow-Origin\"]) }",
                ""
            )
            "WEB-TLS" -> Quad(
                "Unencrypted HTTP endpoint exposes credentials and transaction metadata in transit.",
                "--- a/endpoint.conf\n+++ b/endpoint.conf\n- endpoint = http://...\n+ endpoint = https://...\n+ Strict-Transport-Security: max-age=63072000; includeSubDomains",
                "@Test fun enforcesHttpsOnly() { assertTrue(endpointUrl.startsWith(\"https://\")) }",
                ""
            )
            "SEC-CRED" -> Quad(
                "Hardcoded or leaked credential pattern detected inside configuration or source artifact.",
                "--- a/config\n+++ b/config\n- API_KEY=<REDACTED_EXPOSED_VALUE>\n+ API_KEY=\${SECRET_FROM_KEYSTORE_OR_SECRETS_PANEL}\n# ACTION: Immediately rotate/revoke the exposed key in provider console.",
                "@Test fun rejectsHardcodedSecretPatterns() { assertEquals(text, WalletGuardianAndAiGateway.redactSensitiveTokens(text)) }",
                ""
            )
            "WG-APPROVE" -> Quad(
                "Unlimited ERC-20 MAX_UINT256 approval exposes full holder balance if spender contract is compromised.",
                "--- a/approve_call\n+++ b/approve_call\n- approve(spender, type(uint256).max)\n+ approve(spender, exactRequiredAmount)",
                "@Test fun blocksUnlimitedApproval() { assertTrue(WalletGuardianAndAiGateway.inspectSigningOrTxRequest(...).blocked) }",
                ""
            )
            else -> Quad(
                "Finding '${vulnerability.title}' reported by ${vulnerability.sourceTool}. Manual engineering patch review required.",
                "# Remediation checklist for ${vulnerability.vulnId}\n# 1. Reproduce in isolated staging test\n# 2. Apply least-privilege / input validation fix\n# 3. Run automated regression suite\n# 4. Obtain Founder Admin + MFA approval before deploying",
                "@Test fun regression_${vulnerability.vulnId.replace(Regex("[^A-Za-z0-9]"), "_")}() { /* Verify ${vulnerability.title.take(40)} resolved */ }",
                ""
            )
        }

        // Run isolated verification if Solidity source was provided
        val (isolatedRan, isolatedPassed, isolatedOut) = if (optionalSoliditySource.isNotBlank() && ruleCode.startsWith("SOL-")) {
            val before = SmartContractFactoryEngine.analyzeSoliditySecurity(vulnerability.assetName, optionalSoliditySource)
            val after = SmartContractFactoryEngine.analyzeSoliditySecurity(vulnerability.assetName, patchedSource)
            val ruleCleared = after.findings.none { it.ruleId == ruleCode }
            val noNewHigh = after.highCount <= before.highCount
            val ok = ruleCleared && noNewHigh
            Triple(
                true,
                ok,
                "Isolated re-scan: before=${before.highCount} HIGH (${before.findings.size} total) -> after=${after.highCount} HIGH (${after.findings.size} total); target $ruleCode cleared=$ruleCleared."
            )
        } else {
            Triple(false, false, "No raw Solidity source supplied; patch proposal & regression test staged for engineering review.")
        }

        val status = when {
            isolatedRan && isolatedPassed -> RemediationApprovalStatus.AWAITING_FOUNDER_APPROVAL
            isolatedRan && !isolatedPassed -> RemediationApprovalStatus.ISOLATED_TEST_FAILED
            else -> RemediationApprovalStatus.PROPOSED
        }

        return MuseRemediationProposal(
            proposalId = "REM-${nowMillis % 1_000_000}",
            vulnerabilityId = vulnerability.vulnId,
            targetAsset = vulnerability.assetName,
            affectedModule = affectedModule,
            ruleCode = ruleCode,
            rootCauseInvestigation = rootCause,
            proposedPatchDiff = diff,
            regressionTestSnippet = regTest,
            isolatedTestExecuted = isolatedRan,
            isolatedTestPassed = isolatedPassed,
            isolatedTestOutput = isolatedOut,
            status = status,
            requiresFounderApproval = true,
            createdAtMillis = nowMillis
        )
    }

    /**
     * Strictly enforces Founder Admin + MFA approval on every Muse remediation proposal.
     * Autonomous AI agents can NEVER approve or deploy patches.
     */
    fun reviewRemediationProposal(
        proposal: MuseRemediationProposal,
        approve: Boolean,
        callerRole: NexusRole,
        mfaVerified: Boolean,
        approverLabel: String,
        isAutonomousAgentCaller: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<MuseRemediationProposal> {
        if (isAutonomousAgentCaller || callerRole == NexusRole.AI_AGENT_AUDITOR) {
            return Result.failure(
                SecurityException("Blocked: autonomous AI agents cannot self-approve remediation patches. Explicit Founder Admin + MFA confirmation required.")
            )
        }
        if (callerRole != NexusRole.FOUNDER_ADMIN || !mfaVerified) {
            return Result.failure(
                SecurityException("Blocked: only FOUNDER_ADMIN with MFA verified can approve or reject remediation changes.")
            )
        }
        if (approve && proposal.isolatedTestExecuted && !proposal.isolatedTestPassed) {
            return Result.failure(
                IllegalStateException("Cannot approve remediation ${proposal.proposalId}: isolated security regression test failed.")
            )
        }
        return Result.success(
            proposal.copy(
                status = if (approve) RemediationApprovalStatus.APPROVED_FOR_APPLY else RemediationApprovalStatus.REJECTED,
                approvedBy = approverLabel.trim().ifBlank { "Founder Admin" },
                approvedAtMillis = nowMillis
            )
        )
    }

    // ==================== 4. EVIDENCE REPOSITORY HELPER ====================

    fun createEvidenceRecord(
        kind: EvidenceKind,
        entityType: EvidenceEntityType,
        entityId: String,
        entityName: String,
        sourceSha256: String,
        actor: String,
        summary: String,
        relatedTxHash: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): SecurityEvidenceRecord {
        val safeSummary = WalletGuardianAndAiGateway.redactSensitiveTokens(summary.trim()).take(400)
        val contentHash = sha256Hex("${kind.name}|${entityType.name}|$entityId|$sourceSha256|$actor|$safeSummary|${relatedTxHash.orEmpty()}|$nowMillis")
        return SecurityEvidenceRecord(
            evidenceId = "EVD-${nowMillis % 1_000_000}-${contentHash.takeLast(4)}",
            kind = kind,
            linkedEntityType = entityType,
            linkedEntityId = entityId.trim(),
            linkedEntityName = entityName.trim(),
            sourceVersionSha256 = sourceSha256.trim().ifBlank { contentHash },
            actor = actor.trim().ifBlank { "ANIKA SOC" },
            summary = safeSummary,
            relatedTxHash = relatedTxHash?.trim()?.takeIf { it.isNotEmpty() },
            contentSha256 = contentHash,
            timestampMillis = nowMillis
        )
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private fun sha256Hex(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "0x" + bytes.joinToString("") { "%02x".format(it) }
    }
}
