package com.example.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.domain.AiGatewayLogEntry
import com.example.domain.AiGatewayVerdict
import com.example.domain.BlueTeamSecurityEvent
import com.example.domain.EvidenceEntityType
import com.example.domain.EvidenceKind
import com.example.domain.IncidentStage
import com.example.domain.IncidentTimelineEntry
import com.example.domain.MonitoredSecurityAsset
import com.example.domain.MuseRemediationProposal
import com.example.domain.RemediationApprovalStatus
import com.example.domain.SecurityEvidenceRecord
import com.example.domain.SecurityExceptionRecord
import com.example.domain.SecurityIncidentRecord
import com.example.domain.SecurityIntelligenceEngine
import com.example.domain.SecurityTestRecord
import com.example.domain.SecurityTestType
import com.example.domain.SecurityVulnerabilityRecord
import com.example.domain.SocAssetType
import com.example.domain.SocSeverity
import com.example.domain.VulnerabilityStatus
import com.example.network.BaseContractEventAlert
import com.example.network.ThreatIntelligenceAdvisory
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class NexusSecurityDatabaseSnapshot(
    val schemaVersion: Int = 2,
    val savedAtMillis: Long = System.currentTimeMillis(),
    val assets: List<MonitoredSecurityAsset> = SecurityIntelligenceEngine.defaultMonitoredAssets(),
    val vulnerabilities: List<SecurityVulnerabilityRecord> = emptyList(),
    val testHistory: List<SecurityTestRecord> = emptyList(),
    val incidents: List<SecurityIncidentRecord> = emptyList(),
    val exceptions: List<SecurityExceptionRecord> = emptyList(),
    val blueTeamEvents: List<BlueTeamSecurityEvent> = emptyList(),
    val aiGatewayLogs: List<AiGatewayLogEntry> = emptyList(),
    val walletGuardianAlertCount: Int = 0,
    val emergencyPauseActive: Boolean = false,
    val approvedEmergencyAutoContainPolicy: Boolean = false,
    // Expansion 2.0 persisted collections (backwards-compatible with schemaVersion 1)
    val threatAdvisories: List<ThreatIntelligenceAdvisory> = emptyList(),
    val chainEventAlerts: List<BaseContractEventAlert> = emptyList(),
    val remediationProposals: List<MuseRemediationProposal> = emptyList(),
    val evidenceRepository: List<SecurityEvidenceRecord> = emptyList(),
    val lastRetestAtMillis: Long? = null,
    val marketplaceBaseUrl: String = ""
)

/**
 * Pure-JVM deterministic Moshi JSON codec (schemaVersion 2, v1 backwards-compatible)
 * with SHA-256 tamper-evident sealing and secret-exclusion checks for the ANIKA Security
 * Intelligence Database & Evidence Repository.
 * Preserves Room DB version = 10 completely untouched (zero risky migrations).
 */
object SecurityDatabaseCodec {

    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val FORBIDDEN_SECRET_PATTERNS = listOf(
        Regex("(?i)\"(privateKey|private_key|seedPhrase|seed_phrase|mnemonic|intruderApiKey|marketplaceApiKey|apiToken|bearerToken)\"\\s*:\\s*\"[^\"]+\""),
        Regex("-----BEGIN (EC |RSA |OPENSSH )?PRIVATE KEY-----"),
        Regex("AIza[0-9A-Za-z\\-_]{35}"),
        Regex("(?i)authorization\\s*:\\s*bearer\\s+[A-Za-z0-9._\\-]{16,}")
    )

    fun encodeSealedJson(snapshot: NexusSecurityDatabaseSnapshot): String {
        val payload = linkedMapOf<String, Any?>(
            "schemaVersion" to snapshot.schemaVersion,
            "savedAtMillis" to snapshot.savedAtMillis,
            "containsPrivateKeysOrTokens" to false,
            "walletGuardianAlertCount" to snapshot.walletGuardianAlertCount,
            "emergencyPauseActive" to snapshot.emergencyPauseActive,
            "approvedEmergencyAutoContainPolicy" to snapshot.approvedEmergencyAutoContainPolicy,
            "lastRetestAtMillis" to snapshot.lastRetestAtMillis,
            "marketplaceBaseUrl" to snapshot.marketplaceBaseUrl,
            "assets" to snapshot.assets.map { a ->
                linkedMapOf(
                    "assetId" to a.assetId,
                    "name" to a.name,
                    "type" to a.type.name,
                    "identifier" to a.identifier,
                    "environment" to a.environment,
                    "ownerTag" to a.ownerTag,
                    "authorizedForRedTeam" to a.authorizedForRedTeam,
                    "registeredAtMillis" to a.registeredAtMillis,
                    "lastScannedAtMillis" to a.lastScannedAtMillis,
                    "intruderTargetId" to a.intruderTargetId
                )
            },
            "vulnerabilities" to snapshot.vulnerabilities.map { v ->
                linkedMapOf(
                    "vulnId" to v.vulnId,
                    "assetId" to v.assetId,
                    "assetName" to v.assetName,
                    "title" to v.title,
                    "description" to v.description,
                    "severity" to v.severity.name,
                    "status" to v.status.name,
                    "sourceTool" to v.sourceTool,
                    "detectedAtMillis" to v.detectedAtMillis,
                    "remediationPlan" to v.remediationPlan,
                    "retestResult" to v.retestResult,
                    "evidenceRef" to v.evidenceRef,
                    "updatedAtMillis" to v.updatedAtMillis
                )
            },
            "testHistory" to snapshot.testHistory.map { t ->
                linkedMapOf(
                    "testId" to t.testId,
                    "testingTool" to t.testingTool,
                    "testType" to t.testType.name,
                    "targetAssetId" to t.targetAssetId,
                    "targetName" to t.targetName,
                    "executedAtMillis" to t.executedAtMillis,
                    "findingsTotal" to t.findingsTotal,
                    "criticalCount" to t.criticalCount,
                    "highCount" to t.highCount,
                    "mediumCount" to t.mediumCount,
                    "lowOrInfoCount" to t.lowOrInfoCount,
                    "findingsSummary" to t.findingsSummary,
                    "remediationSummary" to t.remediationSummary,
                    "retestSummary" to t.retestSummary,
                    "finalStatus" to t.finalStatus
                )
            },
            "exceptions" to snapshot.exceptions.map { e ->
                linkedMapOf(
                    "exceptionId" to e.exceptionId,
                    "vulnerabilityId" to e.vulnerabilityId,
                    "targetName" to e.targetName,
                    "rationale" to e.rationale,
                    "approvedBy" to e.approvedBy,
                    "approvedAtMillis" to e.approvedAtMillis,
                    "expiresAtMillis" to e.expiresAtMillis,
                    "mfaVerified" to e.mfaVerified
                )
            },
            "incidents" to snapshot.incidents.map { inc ->
                linkedMapOf(
                    "incidentId" to inc.incidentId,
                    "title" to inc.title,
                    "severity" to inc.severity.name,
                    "stage" to inc.stage.name,
                    "targetAsset" to inc.targetAsset,
                    "responsibleAgent" to inc.responsibleAgent,
                    "remediationAssignee" to inc.remediationAssignee,
                    "evidenceItems" to inc.evidenceItems,
                    "containmentFounderApproved" to inc.containmentFounderApproved,
                    "resolutionVerified" to inc.resolutionVerified,
                    "retestEvidence" to inc.retestEvidence,
                    "openedAtMillis" to inc.openedAtMillis,
                    "closedAtMillis" to inc.closedAtMillis,
                    "timeline" to inc.timeline.map { tl ->
                        linkedMapOf(
                            "timestampMillis" to tl.timestampMillis,
                            "stage" to tl.stage.name,
                            "actor" to tl.actor,
                            "note" to tl.note,
                            "founderApproved" to tl.founderApproved
                        )
                    }
                )
            },
            "blueTeamEvents" to snapshot.blueTeamEvents.take(200).map { ev ->
                linkedMapOf(
                    "eventId" to ev.eventId,
                    "category" to ev.category,
                    "severity" to ev.severity.name,
                    "source" to ev.source,
                    "summary" to ev.summary,
                    "timestampMillis" to ev.timestampMillis
                )
            },
            "aiGatewayLogs" to snapshot.aiGatewayLogs.take(200).map { lg ->
                linkedMapOf(
                    "logId" to lg.logId,
                    "agentId" to lg.agentId,
                    "requestedTool" to lg.requestedTool,
                    "verdict" to lg.verdict.name,
                    "reasons" to lg.reasons,
                    "sanitizedPreview" to lg.sanitizedPreview,
                    "timestampMillis" to lg.timestampMillis
                )
            },
            "threatAdvisories" to snapshot.threatAdvisories.take(200).map { adv ->
                linkedMapOf(
                    "advisoryId" to adv.advisoryId,
                    "sourceFeed" to adv.sourceFeed,
                    "affectedPackage" to adv.affectedPackage,
                    "affectedVersion" to adv.affectedVersion,
                    "severity" to adv.severity.name,
                    "title" to adv.title,
                    "publishedOrModified" to adv.publishedOrModified,
                    "knownExploited" to adv.knownExploited,
                    "referenceUrl" to adv.referenceUrl,
                    "ingestedAtMillis" to adv.ingestedAtMillis
                )
            },
            "chainEventAlerts" to snapshot.chainEventAlerts.take(200).map { ca ->
                linkedMapOf(
                    "alertId" to ca.alertId,
                    "contractAddress" to ca.contractAddress,
                    "eventName" to ca.eventName,
                    "severity" to ca.severity.name,
                    "blockNumber" to ca.blockNumber,
                    "txHash" to ca.txHash,
                    "actorOrFrom" to ca.actorOrFrom,
                    "targetOrSpender" to ca.targetOrSpender,
                    "detail" to ca.detail,
                    "observedAtMillis" to ca.observedAtMillis
                )
            },
            "remediationProposals" to snapshot.remediationProposals.take(100).map { rp ->
                linkedMapOf(
                    "proposalId" to rp.proposalId,
                    "vulnerabilityId" to rp.vulnerabilityId,
                    "targetAsset" to rp.targetAsset,
                    "affectedModule" to rp.affectedModule,
                    "ruleCode" to rp.ruleCode,
                    "rootCauseInvestigation" to rp.rootCauseInvestigation,
                    "proposedPatchDiff" to rp.proposedPatchDiff,
                    "regressionTestSnippet" to rp.regressionTestSnippet,
                    "isolatedTestExecuted" to rp.isolatedTestExecuted,
                    "isolatedTestPassed" to rp.isolatedTestPassed,
                    "isolatedTestOutput" to rp.isolatedTestOutput,
                    "status" to rp.status.name,
                    "requiresFounderApproval" to true,
                    "approvedBy" to rp.approvedBy,
                    "approvedAtMillis" to rp.approvedAtMillis,
                    "createdAtMillis" to rp.createdAtMillis
                )
            },
            "evidenceRepository" to snapshot.evidenceRepository.take(400).map { er ->
                linkedMapOf(
                    "evidenceId" to er.evidenceId,
                    "kind" to er.kind.name,
                    "linkedEntityType" to er.linkedEntityType.name,
                    "linkedEntityId" to er.linkedEntityId,
                    "linkedEntityName" to er.linkedEntityName,
                    "sourceVersionSha256" to er.sourceVersionSha256,
                    "actor" to er.actor,
                    "summary" to er.summary,
                    "relatedTxHash" to er.relatedTxHash,
                    "contentSha256" to er.contentSha256,
                    "timestampMillis" to er.timestampMillis
                )
            }
        )
        val payloadJson = mapAdapter.toJson(payload)
        val envelope = linkedMapOf<String, Any?>(
            "format" to "anika-security-intel-db-v2",
            "payloadSha256" to sha256Hex(payloadJson),
            "payloadJson" to payloadJson
        )
        return mapAdapter.toJson(envelope)
    }

    fun decodeAndVerifySealedJson(rawJson: String): Result<NexusSecurityDatabaseSnapshot> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Security database payload is empty."))
        if (FORBIDDEN_SECRET_PATTERNS.any { it.containsMatchIn(trimmed) }) {
            return Result.failure(SecurityException("Rejected security database snapshot: forbidden private key, seed phrase, or API token material detected."))
        }
        val env = runCatching { mapAdapter.fromJson(trimmed) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed security database envelope JSON."))
        val expectedSha = str(env["payloadSha256"])
        val payloadJson = env["payloadJson"]?.toString().orEmpty()
        if (expectedSha.isBlank() || payloadJson.isBlank()) {
            return Result.failure(IllegalArgumentException("Security database snapshot missing payload or SHA-256 seal."))
        }
        if (FORBIDDEN_SECRET_PATTERNS.any { it.containsMatchIn(payloadJson) }) {
            return Result.failure(SecurityException("Rejected security database snapshot: forbidden private key, seed phrase, or API token material detected inside payload."))
        }
        if (!sha256Hex(payloadJson).equals(expectedSha, ignoreCase = true)) {
            return Result.failure(SecurityException("Security database integrity failure: SHA-256 tamper seal mismatch."))
        }
        val root = runCatching { mapAdapter.fromJson(payloadJson) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Corrupted inner security database JSON."))

        val assets = asMapList(root["assets"]).mapNotNull { m ->
            val id = str(m["assetId"]).ifBlank { return@mapNotNull null }
            MonitoredSecurityAsset(
                assetId = id,
                name = str(m["name"]),
                type = enumOrDefault(str(m["type"]), SocAssetType.WEB_APP),
                identifier = str(m["identifier"]),
                environment = str(m["environment"]).ifBlank { "APPROVED_TEST" },
                ownerTag = str(m["ownerTag"]).ifBlank { "ANIKA INC" },
                authorizedForRedTeam = m["authorizedForRedTeam"] as? Boolean ?: false,
                registeredAtMillis = lng(m["registeredAtMillis"]),
                lastScannedAtMillis = (m["lastScannedAtMillis"] as? Number)?.toLong(),
                intruderTargetId = m["intruderTargetId"]?.toString()?.takeIf { it.isNotBlank() }
            )
        }.ifEmpty { SecurityIntelligenceEngine.defaultMonitoredAssets() }

        val vulns = asMapList(root["vulnerabilities"]).mapNotNull { m ->
            val id = str(m["vulnId"]).ifBlank { return@mapNotNull null }
            SecurityVulnerabilityRecord(
                vulnId = id,
                assetId = str(m["assetId"]),
                assetName = str(m["assetName"]),
                title = str(m["title"]),
                description = str(m["description"]),
                severity = enumOrDefault(str(m["severity"]), SocSeverity.INFO),
                status = enumOrDefault(str(m["status"]), VulnerabilityStatus.OPEN),
                sourceTool = str(m["sourceTool"]),
                detectedAtMillis = lng(m["detectedAtMillis"]),
                remediationPlan = str(m["remediationPlan"]),
                retestResult = str(m["retestResult"]),
                evidenceRef = str(m["evidenceRef"]),
                updatedAtMillis = lng(m["updatedAtMillis"])
            )
        }

        val tests = asMapList(root["testHistory"]).mapNotNull { m ->
            val id = str(m["testId"]).ifBlank { return@mapNotNull null }
            SecurityTestRecord(
                testId = id,
                testingTool = str(m["testingTool"]),
                testType = enumOrDefault(str(m["testType"]), SecurityTestType.STATIC_ANALYSIS),
                targetAssetId = str(m["targetAssetId"]),
                targetName = str(m["targetName"]),
                executedAtMillis = lng(m["executedAtMillis"]),
                findingsTotal = intVal(m["findingsTotal"]),
                criticalCount = intVal(m["criticalCount"]),
                highCount = intVal(m["highCount"]),
                mediumCount = intVal(m["mediumCount"]),
                lowOrInfoCount = intVal(m["lowOrInfoCount"]),
                findingsSummary = str(m["findingsSummary"]),
                remediationSummary = str(m["remediationSummary"]),
                retestSummary = str(m["retestSummary"]),
                finalStatus = str(m["finalStatus"]).ifBlank { "ATTENTION_REQUIRED" }
            )
        }

        val exceptions = asMapList(root["exceptions"]).mapNotNull { m ->
            val id = str(m["exceptionId"]).ifBlank { return@mapNotNull null }
            SecurityExceptionRecord(
                exceptionId = id,
                vulnerabilityId = str(m["vulnerabilityId"]),
                targetName = str(m["targetName"]),
                rationale = str(m["rationale"]),
                approvedBy = str(m["approvedBy"]),
                approvedAtMillis = lng(m["approvedAtMillis"]),
                expiresAtMillis = lng(m["expiresAtMillis"]),
                mfaVerified = m["mfaVerified"] as? Boolean ?: false
            )
        }

        val incidents = asMapList(root["incidents"]).mapNotNull { m ->
            val id = str(m["incidentId"]).ifBlank { return@mapNotNull null }
            val tl = asMapList(m["timeline"]).map { tm ->
                IncidentTimelineEntry(
                    timestampMillis = lng(tm["timestampMillis"]),
                    stage = enumOrDefault(str(tm["stage"]), IncidentStage.DETECT),
                    actor = str(tm["actor"]),
                    note = str(tm["note"]),
                    founderApproved = tm["founderApproved"] as? Boolean ?: false
                )
            }
            SecurityIncidentRecord(
                incidentId = id,
                title = str(m["title"]),
                severity = enumOrDefault(str(m["severity"]), SocSeverity.MEDIUM),
                stage = enumOrDefault(str(m["stage"]), IncidentStage.DETECT),
                targetAsset = str(m["targetAsset"]),
                responsibleAgent = str(m["responsibleAgent"]),
                remediationAssignee = str(m["remediationAssignee"]).ifBlank { "ANIKA Security Engineering" },
                evidenceItems = strList(m["evidenceItems"]),
                containmentFounderApproved = m["containmentFounderApproved"] as? Boolean ?: false,
                resolutionVerified = m["resolutionVerified"] as? Boolean ?: false,
                retestEvidence = str(m["retestEvidence"]),
                openedAtMillis = lng(m["openedAtMillis"]),
                closedAtMillis = (m["closedAtMillis"] as? Number)?.toLong(),
                timeline = tl
            )
        }

        val events = asMapList(root["blueTeamEvents"]).mapNotNull { m ->
            val id = str(m["eventId"]).ifBlank { return@mapNotNull null }
            BlueTeamSecurityEvent(
                eventId = id,
                category = str(m["category"]),
                severity = enumOrDefault(str(m["severity"]), SocSeverity.INFO),
                source = str(m["source"]),
                summary = str(m["summary"]),
                timestampMillis = lng(m["timestampMillis"])
            )
        }

        val logs = asMapList(root["aiGatewayLogs"]).mapNotNull { m ->
            val id = str(m["logId"]).ifBlank { return@mapNotNull null }
            AiGatewayLogEntry(
                logId = id,
                agentId = str(m["agentId"]),
                requestedTool = str(m["requestedTool"]),
                verdict = enumOrDefault(str(m["verdict"]), AiGatewayVerdict.ALLOW),
                reasons = strList(m["reasons"]),
                sanitizedPreview = str(m["sanitizedPreview"]),
                timestampMillis = lng(m["timestampMillis"])
            )
        }

        val advisories = asMapList(root["threatAdvisories"]).mapNotNull { m ->
            val id = str(m["advisoryId"]).ifBlank { return@mapNotNull null }
            ThreatIntelligenceAdvisory(
                advisoryId = id,
                sourceFeed = str(m["sourceFeed"]),
                affectedPackage = str(m["affectedPackage"]),
                affectedVersion = str(m["affectedVersion"]),
                severity = enumOrDefault(str(m["severity"]), SocSeverity.MEDIUM),
                title = str(m["title"]),
                publishedOrModified = str(m["publishedOrModified"]),
                knownExploited = m["knownExploited"] as? Boolean ?: false,
                referenceUrl = str(m["referenceUrl"]),
                ingestedAtMillis = lng(m["ingestedAtMillis"])
            )
        }

        val chainAlerts = asMapList(root["chainEventAlerts"]).mapNotNull { m ->
            val id = str(m["alertId"]).ifBlank { return@mapNotNull null }
            BaseContractEventAlert(
                alertId = id,
                contractAddress = str(m["contractAddress"]),
                eventName = str(m["eventName"]),
                severity = enumOrDefault(str(m["severity"]), SocSeverity.MEDIUM),
                blockNumber = lng(m["blockNumber"]),
                txHash = str(m["txHash"]),
                actorOrFrom = str(m["actorOrFrom"]),
                targetOrSpender = str(m["targetOrSpender"]),
                detail = str(m["detail"]),
                observedAtMillis = lng(m["observedAtMillis"])
            )
        }

        val proposals = asMapList(root["remediationProposals"]).mapNotNull { m ->
            val id = str(m["proposalId"]).ifBlank { return@mapNotNull null }
            MuseRemediationProposal(
                proposalId = id,
                vulnerabilityId = str(m["vulnerabilityId"]),
                targetAsset = str(m["targetAsset"]),
                affectedModule = str(m["affectedModule"]),
                ruleCode = str(m["ruleCode"]),
                rootCauseInvestigation = str(m["rootCauseInvestigation"]),
                proposedPatchDiff = str(m["proposedPatchDiff"]),
                regressionTestSnippet = str(m["regressionTestSnippet"]),
                isolatedTestExecuted = m["isolatedTestExecuted"] as? Boolean ?: false,
                isolatedTestPassed = m["isolatedTestPassed"] as? Boolean ?: false,
                isolatedTestOutput = str(m["isolatedTestOutput"]),
                status = enumOrDefault(str(m["status"]), RemediationApprovalStatus.PROPOSED),
                requiresFounderApproval = true, // Always enforced on restore
                approvedBy = m["approvedBy"]?.toString()?.takeIf { it.isNotBlank() },
                approvedAtMillis = (m["approvedAtMillis"] as? Number)?.toLong(),
                createdAtMillis = lng(m["createdAtMillis"])
            )
        }

        val evidence = asMapList(root["evidenceRepository"]).mapNotNull { m ->
            val id = str(m["evidenceId"]).ifBlank { return@mapNotNull null }
            SecurityEvidenceRecord(
                evidenceId = id,
                kind = enumOrDefault(str(m["kind"]), EvidenceKind.SCAN_RESULT),
                linkedEntityType = enumOrDefault(str(m["linkedEntityType"]), EvidenceEntityType.APP_BUILD),
                linkedEntityId = str(m["linkedEntityId"]),
                linkedEntityName = str(m["linkedEntityName"]),
                sourceVersionSha256 = str(m["sourceVersionSha256"]),
                actor = str(m["actor"]),
                summary = str(m["summary"]),
                relatedTxHash = m["relatedTxHash"]?.toString()?.takeIf { it.isNotBlank() },
                contentSha256 = str(m["contentSha256"]),
                timestampMillis = lng(m["timestampMillis"])
            )
        }

        return Result.success(
            NexusSecurityDatabaseSnapshot(
                schemaVersion = intVal(root["schemaVersion"]).takeIf { it > 0 } ?: 1,
                savedAtMillis = lng(root["savedAtMillis"]),
                assets = assets,
                vulnerabilities = vulns,
                testHistory = tests,
                incidents = incidents,
                exceptions = exceptions,
                blueTeamEvents = events,
                aiGatewayLogs = logs,
                walletGuardianAlertCount = intVal(root["walletGuardianAlertCount"]),
                emergencyPauseActive = root["emergencyPauseActive"] as? Boolean ?: false,
                approvedEmergencyAutoContainPolicy = root["approvedEmergencyAutoContainPolicy"] as? Boolean ?: false,
                threatAdvisories = advisories,
                chainEventAlerts = chainAlerts,
                remediationProposals = proposals,
                evidenceRepository = evidence,
                lastRetestAtMillis = (root["lastRetestAtMillis"] as? Number)?.toLong(),
                marketplaceBaseUrl = str(root["marketplaceBaseUrl"])
            )
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun asMapList(raw: Any?): List<Map<String, Any?>> =
        (raw as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()

    private fun strList(raw: Any?): List<String> =
        (raw as? List<*>)?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }.orEmpty()

    private fun str(raw: Any?): String = raw?.toString()?.trim().orEmpty()
    private fun lng(raw: Any?): Long = (raw as? Number)?.toLong() ?: 0L
    private fun intVal(raw: Any?): Int = (raw as? Number)?.toInt() ?: 0

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback

    private fun sha256Hex(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "0x" + bytes.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Hardware-backed Android Keystore AES-256-GCM persistent store for the ANIKA Security
 * Intelligence Database & Evidence Repository, PLUS separately isolated encrypted storage
 * for the optional Intruder API Bearer token and Security API Marketplace tenant key.
 *
 * API tokens are NEVER included in exported snapshots, UI state, or logs.
 */
class NexusSecurityDatabaseStore(private val context: Context) {

    private val secDir: File
        get() = File(context.filesDir, "anika_security_intel").apply { if (!exists()) mkdirs() }
    private val dbFile: File
        get() = File(secDir, "security_intel_db.enc")
    private val intruderTokenFile: File
        get() = File(secDir, "intruder_api_token.enc")
    private val marketplaceKeyFile: File
        get() = File(secDir, "marketplace_api_key.enc")

    fun save(snapshot: NexusSecurityDatabaseSnapshot): Result<Unit> = runCatching {
        val sealedJson = SecurityDatabaseCodec.encodeSealedJson(snapshot)
        writeEncryptedAtomic(dbFile, sealedJson, DB_KEY_ALIAS)
    }

    fun load(): Result<NexusSecurityDatabaseSnapshot?> {
        if (!dbFile.exists()) return Result.success(null)
        return runCatching {
            val json = readDecrypted(dbFile, DB_KEY_ALIAS)
            SecurityDatabaseCodec.decodeAndVerifySealedJson(json).getOrThrow()
        }
    }

    fun saveIntruderApiKey(rawToken: String): Result<Unit> = runCatching {
        val clean = rawToken.trim()
        require(clean.length >= 12) { "Intruder API token appears too short (minimum 12 characters)." }
        writeEncryptedAtomic(intruderTokenFile, clean, TOKEN_KEY_ALIAS)
    }

    fun readIntruderApiKeyInternal(): String? {
        if (!intruderTokenFile.exists()) return null
        return runCatching { readDecrypted(intruderTokenFile, TOKEN_KEY_ALIAS).trim() }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
    }

    fun hasIntruderApiKey(): Boolean = intruderTokenFile.exists() && intruderTokenFile.length() > 16L

    fun clearIntruderApiKey() {
        if (intruderTokenFile.exists()) intruderTokenFile.delete()
    }

    fun saveMarketplaceApiKey(rawKey: String): Result<Unit> = runCatching {
        val clean = rawKey.trim()
        require(clean.length >= 16) { "Marketplace API key appears too short (minimum 16 characters)." }
        writeEncryptedAtomic(marketplaceKeyFile, clean, MARKETPLACE_KEY_ALIAS)
    }

    fun readMarketplaceApiKeyInternal(): String? {
        if (!marketplaceKeyFile.exists()) return null
        return runCatching { readDecrypted(marketplaceKeyFile, MARKETPLACE_KEY_ALIAS).trim() }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
    }

    fun hasMarketplaceApiKey(): Boolean = marketplaceKeyFile.exists() && marketplaceKeyFile.length() > 16L

    fun clearMarketplaceApiKey() {
        if (marketplaceKeyFile.exists()) marketplaceKeyFile.delete()
    }

    private fun writeEncryptedAtomic(target: File, plaintext: String, alias: String) {
        val key = getOrCreateKey(alias)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText("$iv:$ct", Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText("$iv:$ct", Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun readDecrypted(source: File, alias: String): String {
        val raw = source.readText(Charsets.UTF_8).trim()
        val parts = raw.split(":", limit = 2)
        require(parts.size == 2) { "Corrupted encrypted security file envelope." }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ct = Base64.decode(parts[1], Base64.NO_WRAP)
        val key = getOrCreateKey(alias)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private fun getOrCreateKey(alias: String): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (ks.containsAlias(alias)) {
            return (ks.getEntry(alias, null) as KeyStore.SecretKeyEntry).secretKey
        }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DB_KEY_ALIAS = "anika_security_intel_db_aes_gcm_v1"
        private const val TOKEN_KEY_ALIAS = "anika_intruder_api_token_aes_gcm_v1"
        private const val MARKETPLACE_KEY_ALIAS = "anika_marketplace_api_key_aes_gcm_v1"
    }
}
