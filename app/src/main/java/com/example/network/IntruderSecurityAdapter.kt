package com.example.network

import com.example.domain.SecurityTestRecord
import com.example.domain.SecurityTestType
import com.example.domain.SecurityVulnerabilityRecord
import com.example.domain.SocSeverity
import com.example.domain.VulnerabilityStatus
import com.example.domain.WalletGuardianAndAiGateway
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Locale
import java.util.concurrent.TimeUnit

data class IntruderTargetSummary(
    val id: String,
    val address: String,
    val targetStatus: String,
    val tags: List<String>
)

data class IntruderScanSummary(
    val scanId: String,
    val status: String,
    val scanType: String,
    val createdTime: String,
    val targetAddresses: List<String>
)

data class IntruderImportBundle(
    val testRecord: SecurityTestRecord,
    val vulnerabilities: List<SecurityVulnerabilityRecord>,
    val skippedRows: Int,
    val notes: String
)

data class IntruderAuthCheckResult(
    val authenticated: Boolean,
    val status: String, // AUTHENTICATED | UNAUTHORIZED | UNCONFIGURED | NETWORK_ERROR
    val httpCode: Int?,
    val licenseCount: Int,
    val detail: String,
    val checkedAtMillis: Long = System.currentTimeMillis()
)

data class IntruderOccurrenceSummary(
    val occurrenceId: String,
    val target: String,
    val port: String,
    val protocol: String,
    val snoozed: Boolean,
    val snoozeReason: String
)

/**
 * External Security Testing Provider Adapter — Intruder (https://www.intruder.io/).
 *
 * Official REST API v1 base: https://api.intruder.io/v1/
 * - Strictly pinned HTTPS host `api.intruder.io` (blocks redirect/SSRF pivot).
 * - Bearer token is NEVER hardcoded, NEVER logged, and supplied transiently per call
 *   from hardware-backed Android Keystore when explicitly configured by the Founder.
 * - Includes pure-JVM manual JSON and CSV report ingestion so teams can track real
 *   vulnerability scans or external penetration test reports even without API access.
 * - NEVER fabricates scan results or claims a penetration test has occurred.
 */
object IntruderSecurityAdapter {

    const val OFFICIAL_BASE_URL = "https://api.intruder.io/v1"
    const val PROVIDER_WEBSITE = "https://www.intruder.io/"
    const val PENTEST_SERVICE_NOTE =
        "External provider service note: Intruder offers automated vulnerability scanning (API v1) and a separate fixed-price web application penetration test (~$3,500 advertised). Registering this adapter is NOT proof of testing; only real API scan responses or imported human pentest reports count as evidence."

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    // ==================== LIVE INTRUDER API v1 OPERATIONS ====================

    fun listTargets(apiToken: String?): Result<List<IntruderTargetSummary>> {
        val token = requireValidToken(apiToken).getOrElse { return Result.failure(it) }
        val req = buildAuthorizedRequest("$OFFICIAL_BASE_URL/targets/", token).get().build()
        return executeJsonMap(req).map { body ->
            asMapList(body["results"]).map { m ->
                IntruderTargetSummary(
                    id = str(m["id"]),
                    address = str(m["address"]),
                    targetStatus = str(m["target_status"]).ifBlank { "unknown" },
                    tags = (m["tags"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                )
            }
        }
    }

    fun registerTarget(apiToken: String?, targetAddress: String, tags: List<String> = listOf("anika-nexus")): Result<IntruderTargetSummary> {
        val token = requireValidToken(apiToken).getOrElse { return Result.failure(it) }
        val cleanAddr = targetAddress.trim()
        if (cleanAddr.isBlank() || cleanAddr.length > 253 || cleanAddr.contains(" ")) {
            return Result.failure(IllegalArgumentException("Enter a valid public domain or IP address owned by ANIKA INC."))
        }
        val payload = mapAdapter.toJson(
            linkedMapOf<String, Any?>(
                "address" to cleanAddr,
                "tags" to tags.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
            )
        )
        val req = buildAuthorizedRequest("$OFFICIAL_BASE_URL/targets/", token)
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()
        return executeJsonMap(req).map { m ->
            IntruderTargetSummary(
                id = str(m["id"]).ifBlank { "registered" },
                address = str(m["address"]).ifBlank { cleanAddr },
                targetStatus = str(m["target_status"]).ifBlank { "live" },
                tags = (m["tags"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
            )
        }
    }

    fun startScan(apiToken: String?, targetAddresses: List<String>, scanName: String = "ANIKA Nexus Scheduled Scan"): Result<IntruderScanSummary> {
        val token = requireValidToken(apiToken).getOrElse { return Result.failure(it) }
        val cleaned = targetAddresses.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Specify at least one approved Intruder target address."))
        }
        val payload = mapAdapter.toJson(
            linkedMapOf<String, Any?>(
                "target_addresses" to cleaned,
                "name" to scanName.trim().take(80),
                "throttled" to true
            )
        )
        val req = buildAuthorizedRequest("$OFFICIAL_BASE_URL/scans/", token)
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()
        return executeJsonMap(req).map { m ->
            IntruderScanSummary(
                scanId = str(m["id"]).ifBlank { "unknown" },
                status = str(m["status"]).ifBlank { "in_progress" },
                scanType = str(m["scan_type"]).ifBlank { "assessment_schedule" },
                createdTime = str(m["created_time"]),
                targetAddresses = cleaned
            )
        }
    }

    fun fetchScanStatus(apiToken: String?, scanId: String): Result<IntruderScanSummary> {
        val token = requireValidToken(apiToken).getOrElse { return Result.failure(it) }
        val safeId = scanId.trim().replace(Regex("[^A-Za-z0-9_-]"), "")
        if (safeId.isBlank()) return Result.failure(IllegalArgumentException("Enter a valid Intruder scan ID."))
        val req = buildAuthorizedRequest("$OFFICIAL_BASE_URL/scans/$safeId/", token).get().build()
        return executeJsonMap(req).map { m ->
            IntruderScanSummary(
                scanId = str(m["id"]).ifBlank { safeId },
                status = str(m["status"]).ifBlank { "unknown" },
                scanType = str(m["scan_type"]),
                createdTime = str(m["created_time"]),
                targetAddresses = (m["target_addresses"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
            )
        }
    }

    fun fetchActiveIssues(
        apiToken: String?,
        targetNameLabel: String = "Intruder Monitored Assets",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<IntruderImportBundle> {
        val token = requireValidToken(apiToken).getOrElse { return Result.failure(it) }
        val req = buildAuthorizedRequest("$OFFICIAL_BASE_URL/issues/?snoozed=false", token).get().build()
        return executeRawJson(req).flatMap { raw ->
            parseManualIntruderReportJson(
                rawJson = raw,
                targetName = targetNameLabel,
                isHumanExternalPentest = false, // API /v1/issues returns automated scan results unless explicitly uploaded as human pentest evidence
                sourceToolLabel = "Intruder REST API v1 (Live Fetch)",
                nowMillis = nowMillis
            )
        }
    }

    /**
     * Validates Bearer token authentication against official `GET /v1/licenses/`.
     * Honestly reports `UNCONFIGURED`, `AUTHENTICATED`, `UNAUTHORIZED`, or `NETWORK_ERROR`.
     */
    fun validateAuthentication(apiToken: String?, nowMillis: Long = System.currentTimeMillis()): IntruderAuthCheckResult {
        val clean = apiToken?.trim().orEmpty()
        if (clean.length < 12) {
            return IntruderAuthCheckResult(
                authenticated = false,
                status = "UNCONFIGURED",
                httpCode = null,
                licenseCount = 0,
                detail = "No Intruder API Bearer token stored in Keystore.",
                checkedAtMillis = nowMillis
            )
        }
        return runCatching {
            val req = buildAuthorizedRequest("$OFFICIAL_BASE_URL/licenses/", clean).get().build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> {
                        val map = runCatching { mapAdapter.fromJson(body) }.getOrNull()
                        val count = (map?.get("count") as? Number)?.toInt()
                            ?: asMapList(map?.get("results")).size
                        IntruderAuthCheckResult(
                            authenticated = true,
                            status = "AUTHENTICATED",
                            httpCode = resp.code,
                            licenseCount = count,
                            detail = "Authenticated against api.intruder.io/v1/licenses/ (HTTP ${resp.code}, $count license record(s)).",
                            checkedAtMillis = nowMillis
                        )
                    }
                    resp.code == 401 || resp.code == 403 -> IntruderAuthCheckResult(
                        authenticated = false,
                        status = "UNAUTHORIZED",
                        httpCode = resp.code,
                        licenseCount = 0,
                        detail = "Token rejected by Intruder API (HTTP ${resp.code}). Verify active plan & API key scopes.",
                        checkedAtMillis = nowMillis
                    )
                    else -> IntruderAuthCheckResult(
                        authenticated = false,
                        status = "NETWORK_ERROR",
                        httpCode = resp.code,
                        licenseCount = 0,
                        detail = "Intruder API returned HTTP ${resp.code}: ${WalletGuardianAndAiGateway.redactSensitiveTokens(body).take(120)}",
                        checkedAtMillis = nowMillis
                    )
                }
            }
        }.getOrElse { err ->
            IntruderAuthCheckResult(
                authenticated = false,
                status = "NETWORK_ERROR",
                httpCode = null,
                licenseCount = 0,
                detail = "Could not reach api.intruder.io: ${WalletGuardianAndAiGateway.redactSensitiveTokens(err.message ?: "offline").take(120)}",
                checkedAtMillis = nowMillis
            )
        }
    }

    fun listScans(apiToken: String?): Result<List<IntruderScanSummary>> {
        val token = requireValidToken(apiToken).getOrElse { return Result.failure(it) }
        val req = buildAuthorizedRequest("$OFFICIAL_BASE_URL/scans/", token).get().build()
        return executeJsonMap(req).map { body ->
            asMapList(body["results"]).map { m ->
                IntruderScanSummary(
                    scanId = str(m["id"]),
                    status = str(m["status"]).ifBlank { "unknown" },
                    scanType = str(m["scan_type"]),
                    createdTime = str(m["created_time"]),
                    targetAddresses = (m["target_addresses"] as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                )
            }
        }
    }

    fun cancelScan(apiToken: String?, scanId: String): Result<String> {
        val token = requireValidToken(apiToken).getOrElse { return Result.failure(it) }
        val safeId = scanId.trim().replace(Regex("[^A-Za-z0-9_-]"), "")
        if (safeId.isBlank()) return Result.failure(IllegalArgumentException("Enter a valid Intruder scan ID to cancel."))
        val req = buildAuthorizedRequest("$OFFICIAL_BASE_URL/scans/$safeId/cancel/", token)
            .post("{}".toRequestBody(JSON_MEDIA))
            .build()
        return executeRawJson(req).map { "Cancelled Intruder scan $safeId." }
    }

    fun fetchIssueOccurrences(apiToken: String?, issueId: String): Result<List<IntruderOccurrenceSummary>> {
        val token = requireValidToken(apiToken).getOrElse { return Result.failure(it) }
        val safeIssue = issueId.trim().removePrefix("INT-").replace(Regex("[^A-Za-z0-9_-]"), "")
        if (safeIssue.isBlank()) return Result.failure(IllegalArgumentException("Valid Intruder issue ID required."))
        val req = buildAuthorizedRequest("$OFFICIAL_BASE_URL/issues/$safeIssue/occurrences/", token).get().build()
        return executeJsonMap(req).map { body ->
            parseOccurrencesMap(body)
        }
    }

    fun snoozeIssueOccurrence(
        apiToken: String?,
        issueId: String,
        occurrenceId: String,
        reason: String = "MITIGATING_CONTROLS"
    ): Result<String> {
        val token = requireValidToken(apiToken).getOrElse { return Result.failure(it) }
        val safeIssue = issueId.trim().removePrefix("INT-").replace(Regex("[^A-Za-z0-9_-]"), "")
        val safeOcc = occurrenceId.trim().replace(Regex("[^A-Za-z0-9_-]"), "")
        if (safeIssue.isBlank() || safeOcc.isBlank()) {
            return Result.failure(IllegalArgumentException("Both issue ID and occurrence ID are required."))
        }
        val safeReason = reason.trim().uppercase(Locale.US).ifBlank { "MITIGATING_CONTROLS" }
        val payload = mapAdapter.toJson(linkedMapOf("reason" to safeReason))
        val req = buildAuthorizedRequest("$OFFICIAL_BASE_URL/issues/$safeIssue/occurrences/$safeOcc/snooze/", token)
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()
        return executeRawJson(req).map { "Snoozed issue $safeIssue occurrence $safeOcc ($safeReason)." }
    }

    fun parseOccurrencesJson(rawJson: String): Result<List<IntruderOccurrenceSummary>> {
        val map = runCatching { mapAdapter.fromJson(rawJson.trim()) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed occurrences JSON."))
        return Result.success(parseOccurrencesMap(map))
    }

    private fun parseOccurrencesMap(body: Map<String, Any?>): List<IntruderOccurrenceSummary> =
        asMapList(body["results"]).map { m ->
            IntruderOccurrenceSummary(
                occurrenceId = str(m["id"]),
                target = str(m["target"]),
                port = str(m["port"]),
                protocol = str(m["protocol"]),
                snoozed = m["snoozed"] as? Boolean ?: false,
                snoozeReason = str(m["snooze_reason"])
            )
        }

    fun supportedOfficialEndpoints(): List<String> = listOf(
        "GET /v1/licenses/ (validate authentication & plan)",
        "GET /v1/targets/ · POST /v1/targets/ (target inventory)",
        "GET /v1/scans/ · POST /v1/scans/ · GET /v1/scans/{id}/ · POST /v1/scans/{id}/cancel/",
        "GET /v1/issues/ · GET /v1/issues/{id}/occurrences/ · POST /v1/issues/{id}/occurrences/{occ}/snooze/"
    )

    // ==================== PURE-JVM MANUAL REPORT INGESTION ====================

    /**
     * Parses exported Intruder `/v1/issues/` JSON or a simplified `{ "issues": [...] }` / `{ "results": [...] }`
     * report into real persisted SOC vulnerability & test records.
     * Strictly separates automated vulnerability scans (`VULN_SCAN`) from external human penetration
     * tests (`PENTEST_EXTERNAL` — only when user imports a genuine human pentest report with reference ID).
     */
    fun parseManualIntruderReportJson(
        rawJson: String,
        targetName: String,
        isHumanExternalPentest: Boolean = false,
        externalReportRef: String = "",
        sourceToolLabel: String = "Intruder (Manual JSON Import)",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<IntruderImportBundle> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Report JSON is empty."))
        }
        if (trimmed.length > 512_000) {
            return Result.failure(IllegalArgumentException("Report JSON exceeds 512 KB safety limit."))
        }
        if (isHumanExternalPentest && externalReportRef.trim().isBlank()) {
            return Result.failure(
                IllegalArgumentException("Recording an external penetration test requires a real provider report ID or reference.")
            )
        }
        val root = runCatching { mapAdapter.fromJson(trimmed) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed JSON: expected an object containing 'results' or 'issues' array."))

        val rows = asMapList(root["results"]).ifEmpty { asMapList(root["issues"]) }
            .ifEmpty { asMapList(root["findings"]) }
        val cleanTarget = targetName.trim().ifBlank { "ANIKA Monitored Asset" }

        var skipped = 0
        val vulns = mutableListOf<SecurityVulnerabilityRecord>()
        rows.forEachIndexed { idx, row ->
            val title = str(row["title"]).ifBlank { str(row["name"]) }
            if (title.isBlank()) {
                skipped++
                return@forEachIndexed
            }
            val severity = parseSeverity(str(row["severity"]))
            val description = WalletGuardianAndAiGateway.redactSensitiveTokens(
                str(row["description"]).ifBlank { str(row["summary"]).ifBlank { "Imported finding from $sourceToolLabel." } }
            ).take(600)
            val remediation = WalletGuardianAndAiGateway.redactSensitiveTokens(
                str(row["remediation"]).ifBlank { str(row["recommendation"]) }
            ).take(400)
            val rawId = str(row["id"]).replace(Regex("[^A-Za-z0-9_-]"), "").take(24)
            val targetHost = str(row["target"]).ifBlank { cleanTarget }
            val snoozed = row["snoozed"] as? Boolean ?: false
            val statusStr = str(row["status"]).uppercase(Locale.US)
            val status = when {
                statusStr == "RESOLVED" || statusStr == "FIXED" || statusStr == "CLOSED" -> VulnerabilityStatus.RESOLVED
                snoozed -> VulnerabilityStatus.IN_REMEDIATION
                else -> VulnerabilityStatus.OPEN
            }
            vulns.add(
                SecurityVulnerabilityRecord(
                    vulnId = if (rawId.isNotEmpty()) "INT-$rawId" else "INT-${nowMillis % 100_000}-${idx + 1}",
                    assetId = "imported_${targetHost.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").take(24)}",
                    assetName = targetHost,
                    title = title.take(160),
                    description = description,
                    severity = severity,
                    status = status,
                    sourceTool = sourceToolLabel,
                    detectedAtMillis = nowMillis,
                    remediationPlan = remediation,
                    evidenceRef = externalReportRef.trim().ifBlank { "intruder-json-import" }
                )
            )
        }

        val testType = if (isHumanExternalPentest) SecurityTestType.PENTEST_EXTERNAL else SecurityTestType.VULN_SCAN
        val crit = vulns.count { it.severity == SocSeverity.CRITICAL && it.status != VulnerabilityStatus.RESOLVED }
        val high = vulns.count { it.severity == SocSeverity.HIGH && it.status != VulnerabilityStatus.RESOLVED }
        val med = vulns.count { it.severity == SocSeverity.MEDIUM && it.status != VulnerabilityStatus.RESOLVED }
        val lowInfo = vulns.count { (it.severity == SocSeverity.LOW || it.severity == SocSeverity.INFO) && it.status != VulnerabilityStatus.RESOLVED }

        val finalStatus = when {
            crit > 0 -> "BLOCKED_CRITICAL"
            high > 0 || med > 0 -> "ATTENTION_REQUIRED"
            isHumanExternalPentest -> "RECORDED_EXTERNAL"
            else -> "PASS"
        }

        val testRecord = SecurityTestRecord(
            testId = "TEST-INT-${nowMillis % 1_000_000}",
            testingTool = sourceToolLabel,
            testType = testType,
            targetAssetId = "imported_scope",
            targetName = cleanTarget,
            executedAtMillis = nowMillis,
            findingsTotal = vulns.size,
            criticalCount = crit,
            highCount = high,
            mediumCount = med,
            lowOrInfoCount = lowInfo,
            findingsSummary = "Imported ${vulns.size} finding(s) for $cleanTarget (ref: ${externalReportRef.ifBlank { "API/JSON" }}). Skipped $skipped incomplete row(s).",
            remediationSummary = if (vulns.none { it.status != VulnerabilityStatus.RESOLVED }) "All imported items resolved" else "${vulns.count { it.status != VulnerabilityStatus.RESOLVED }} open item(s)",
            retestSummary = "Pending retest after fix",
            finalStatus = finalStatus
        )
        return Result.success(
            IntruderImportBundle(
                testRecord = testRecord,
                vulnerabilities = vulns,
                skippedRows = skipped,
                notes = "Classified as ${testType.label}."
            )
        )
    }

    /**
     * Parses CSV lines formatted as: `severity,title,target,remediation` (optional header row).
     */
    fun parseManualFindingsCsv(
        rawCsv: String,
        targetName: String,
        isHumanExternalPentest: Boolean = false,
        externalReportRef: String = "",
        sourceToolLabel: String = "Intruder (Manual CSV Import)",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<IntruderImportBundle> {
        val lines = rawCsv.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("CSV content is empty."))
        if (isHumanExternalPentest && externalReportRef.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("External pentest import requires a real provider report reference ID."))
        }
        val startIndex = if (lines.first().lowercase(Locale.US).startsWith("severity,")) 1 else 0
        val cleanTarget = targetName.trim().ifBlank { "ANIKA Monitored Asset" }
        val vulns = mutableListOf<SecurityVulnerabilityRecord>()
        var skipped = 0

        for (i in startIndex until lines.size) {
            val cols = lines[i].split(",", limit = 4).map { it.trim().trim('"') }
            if (cols.size < 2 || cols[1].isBlank()) {
                skipped++
                continue
            }
            val sev = parseSeverity(cols[0])
            val title = cols[1].take(160)
            val host = cols.getOrNull(2).orEmpty().ifBlank { cleanTarget }
            val rem = WalletGuardianAndAiGateway.redactSensitiveTokens(cols.getOrNull(3).orEmpty()).take(400)
            vulns.add(
                SecurityVulnerabilityRecord(
                    vulnId = "INT-CSV-${nowMillis % 100_000}-${vulns.size + 1}",
                    assetId = "imported_${host.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").take(24)}",
                    assetName = host,
                    title = title,
                    description = "Imported via CSV row ${i + 1} from $sourceToolLabel.",
                    severity = sev,
                    status = VulnerabilityStatus.OPEN,
                    sourceTool = sourceToolLabel,
                    detectedAtMillis = nowMillis,
                    remediationPlan = rem,
                    evidenceRef = externalReportRef.trim().ifBlank { "intruder-csv-import" }
                )
            )
        }
        if (vulns.isEmpty()) {
            return Result.failure(IllegalArgumentException("No valid CSV rows found. Expected format: severity,title,target,remediation"))
        }
        val testType = if (isHumanExternalPentest) SecurityTestType.PENTEST_EXTERNAL else SecurityTestType.VULN_SCAN
        val crit = vulns.count { it.severity == SocSeverity.CRITICAL }
        val high = vulns.count { it.severity == SocSeverity.HIGH }
        val med = vulns.count { it.severity == SocSeverity.MEDIUM }
        val lowInfo = vulns.count { it.severity == SocSeverity.LOW || it.severity == SocSeverity.INFO }
        val record = SecurityTestRecord(
            testId = "TEST-CSV-${nowMillis % 1_000_000}",
            testingTool = sourceToolLabel,
            testType = testType,
            targetAssetId = "imported_scope",
            targetName = cleanTarget,
            executedAtMillis = nowMillis,
            findingsTotal = vulns.size,
            criticalCount = crit,
            highCount = high,
            mediumCount = med,
            lowOrInfoCount = lowInfo,
            findingsSummary = "Imported ${vulns.size} CSV finding(s) for $cleanTarget (skipped $skipped).",
            finalStatus = if (crit > 0) "BLOCKED_CRITICAL" else if (high > 0 || med > 0) "ATTENTION_REQUIRED" else "PASS"
        )
        return Result.success(IntruderImportBundle(record, vulns, skipped, "Classified as ${testType.label}."))
    }

    private fun requireValidToken(apiToken: String?): Result<String> {
        val clean = apiToken?.trim().orEmpty()
        if (clean.length < 12) {
            return Result.failure(
                IllegalStateException("Intruder API key not configured. Store an official Intruder Bearer token in Keystore or use Manual Report Import below.")
            )
        }
        return Result.success(clean)
    }

    private fun buildAuthorizedRequest(url: String, token: String): Request.Builder {
        require(url.startsWith("$OFFICIAL_BASE_URL/")) { "Refusing non-official Intruder API endpoint." }
        return Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .header("User-Agent", "ANIKA-Nexus-SOC/2.0")
    }

    private fun executeRawJson(req: Request): Result<String> = runCatching {
        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val safeMsg = WalletGuardianAndAiGateway.redactSensitiveTokens(body).take(160)
                throw IllegalStateException("Intruder API HTTP ${resp.code}: ${safeMsg.ifBlank { resp.message }}")
            }
            body
        }
    }

    private fun executeJsonMap(req: Request): Result<Map<String, Any?>> =
        executeRawJson(req).mapCatching { raw ->
            mapAdapter.fromJson(raw) ?: throw IllegalStateException("Empty JSON response from Intruder API.")
        }

    private fun <T, R> Result<T>.flatMap(transform: (T) -> Result<R>): Result<R> =
        fold(onSuccess = transform, onFailure = { Result.failure(it) })

    @Suppress("UNCHECKED_CAST")
    private fun asMapList(raw: Any?): List<Map<String, Any?>> =
        (raw as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()

    private fun str(raw: Any?): String = raw?.toString()?.trim().orEmpty()

    private fun parseSeverity(raw: String): SocSeverity = when (raw.trim().lowercase(Locale.US)) {
        "critical", "crit", "p0" -> SocSeverity.CRITICAL
        "high", "p1" -> SocSeverity.HIGH
        "medium", "med", "moderate", "p2" -> SocSeverity.MEDIUM
        "low", "p3" -> SocSeverity.LOW
        else -> SocSeverity.INFO
    }
}
