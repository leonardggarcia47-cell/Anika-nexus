package com.example.network

import com.example.domain.AnikaConstants
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.SocSeverity
import com.example.domain.WalletGuardianAndAiGateway
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.util.Locale
import java.util.concurrent.TimeUnit

data class PinnedDependencyCoordinate(
    val ecosystem: String, // e.g., "Maven"
    val name: String,      // e.g., "com.squareup.okhttp3:okhttp"
    val version: String
)

data class ThreatIntelligenceAdvisory(
    val advisoryId: String, // CVE-... or GHSA-...
    val sourceFeed: String, // OSV.dev | CISA KEV
    val affectedPackage: String,
    val affectedVersion: String,
    val severity: SocSeverity,
    val title: String,
    val publishedOrModified: String,
    val knownExploited: Boolean = false,
    val referenceUrl: String = "",
    val ingestedAtMillis: Long = System.currentTimeMillis()
)

data class BaseContractEventAlert(
    val alertId: String,
    val contractAddress: String,
    val eventName: String, // OwnershipTransferred | Approval | ApprovalForAll | RoleGranted | Upgraded | Paused
    val severity: SocSeverity,
    val blockNumber: Long,
    val txHash: String,
    val actorOrFrom: String,
    val targetOrSpender: String,
    val detail: String,
    val observedAtMillis: Long = System.currentTimeMillis()
)

data class FeedSyncSummary(
    val feedName: String,
    val status: String, // CONNECTED_OK | ERROR | UNCHECKED
    val queriedCount: Int,
    val advisoriesFound: Int,
    val syncedAtMillis: Long,
    val detail: String
)

/**
 * Continuous Security Intelligence & Base Mainnet (8453) Event Monitor.
 *
 * Authoritative public feeds (strictly HTTPS-pinned, no redirects):
 * - OSV.dev REST API v1 (`https://api.osv.dev/v1/querybatch` & `/v1/vulns/{id}`)
 * - CISA Known Exploited Vulnerabilities catalog (`https://www.cisa.gov/.../known_exploited_vulnerabilities.json`)
 * - Base Mainnet `eth_getLogs` canonical security-relevant contract event decoding
 *
 * NEVER fabricates CVE advisories or on-chain contract events.
 */
object ThreatIntelligenceAndEventClient {

    const val OSV_QUERYBATCH_URL = "https://api.osv.dev/v1/querybatch"
    const val OSV_VULN_PREFIX = "https://api.osv.dev/v1/vulns/"
    const val CISA_KEV_URL = "https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json"

    // Canonical Keccak-256 event signature topic0 hashes (EVM standard)
    const val TOPIC_OWNERSHIP_TRANSFERRED = "0x8be0079c531659141344cd1fd0a4f28419497f9722a3daafe3b4186f6b6457e0"
    const val TOPIC_ERC20_APPROVAL = "0x8c5be1e5ebec7d5bd14f71427d1e84f3dd0314c0f7b2291e5b200ac8c7c3b925"
    const val TOPIC_APPROVAL_FOR_ALL = "0x17307eab39ab6107e8899845ad3d59bd9653f200f220920489ca2b5937696c31"
    const val TOPIC_ROLE_GRANTED = "0x2f8788117e7eff1d82e926ec794901d17c78024a50270940304540a733656f0d"
    const val TOPIC_UPGRADED = "0xbc7cd75a20ee27fd9adebab32041f755214dbc6bffa90cc0225b39da2e5c2d3b"
    const val TOPIC_PAUSED = "0x62e78cea01bee320cd4e420270b5ea74000d11b0c9f74754ebdbfc544b05a258"

    val WATCHED_SECURITY_TOPICS: List<String> = listOf(
        TOPIC_OWNERSHIP_TRANSFERRED,
        TOPIC_ERC20_APPROVAL,
        TOPIC_APPROVAL_FOR_ALL,
        TOPIC_ROLE_GRANTED,
        TOPIC_UPGRADED,
        TOPIC_PAUSED
    )

    private val UNLIMITED_ALLOWANCE_THRESHOLD: BigInteger = BigInteger.ONE.shiftLeft(200)
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    /**
     * Actual pinned Maven dependencies matching `gradle/libs.versions.toml` in ANIKA Nexus.
     */
    fun anikaNexusDependencyInventory(): List<PinnedDependencyCoordinate> = listOf(
        PinnedDependencyCoordinate("Maven", "com.squareup.okhttp3:okhttp", "4.10.0"),
        PinnedDependencyCoordinate("Maven", "com.squareup.retrofit2:retrofit", "2.12.0"),
        PinnedDependencyCoordinate("Maven", "com.squareup.moshi:moshi-kotlin", "1.15.2"),
        PinnedDependencyCoordinate("Maven", "org.web3j:core", "4.9.8"),
        PinnedDependencyCoordinate("Maven", "androidx.room:room-runtime", "2.7.0"),
        PinnedDependencyCoordinate("Maven", "androidx.navigation:navigation-compose", "2.8.9"),
        PinnedDependencyCoordinate("Maven", "androidx.work:work-runtime-ktx", "2.10.0"),
        PinnedDependencyCoordinate("Maven", "io.coil-kt:coil-compose", "2.7.0"),
        PinnedDependencyCoordinate("Maven", "com.google.zxing:core", "3.5.3"),
        PinnedDependencyCoordinate("Maven", "androidx.credentials:credentials", "1.5.0"),
        PinnedDependencyCoordinate("Maven", "androidx.datastore:datastore-preferences", "1.1.7")
    )

    // ==================== OSV.DEV LIVE BATCH QUERY & PARSER ====================

    fun buildOsvQueryBatchRequestJson(coords: List<PinnedDependencyCoordinate>): String {
        val queries = coords.map { c ->
            linkedMapOf<String, Any?>(
                "version" to c.version.trim(),
                "package" to linkedMapOf(
                    "ecosystem" to c.ecosystem.trim(),
                    "name" to c.name.trim()
                )
            )
        }
        return mapAdapter.toJson(linkedMapOf("queries" to queries))
    }

    fun queryOsvBatchLive(
        coords: List<PinnedDependencyCoordinate> = anikaNexusDependencyInventory(),
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Pair<List<ThreatIntelligenceAdvisory>, FeedSyncSummary>> {
        if (coords.isEmpty()) {
            return Result.failure(IllegalArgumentException("No dependencies provided for OSV.dev check."))
        }
        return runCatching {
            val payload = buildOsvQueryBatchRequestJson(coords)
            val req = Request.Builder()
                .url(OSV_QUERYBATCH_URL)
                .header("Accept", "application/json")
                .header("User-Agent", "ANIKA-Nexus-SOC/2.0")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()
            val body = httpClient.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("OSV.dev HTTP ${resp.code}: ${WalletGuardianAndAiGateway.redactSensitiveTokens(text).take(120)}")
                }
                text
            }
            val parsed = parseOsvQueryBatchResponse(body, coords, nowMillis).getOrThrow()
            val summary = FeedSyncSummary(
                feedName = "OSV.dev v1",
                status = "CONNECTED_OK",
                queriedCount = coords.size,
                advisoriesFound = parsed.size,
                syncedAtMillis = nowMillis,
                detail = "Queried ${coords.size} pinned Maven package(s) on api.osv.dev; ${parsed.size} advisory ID(s) matched."
            )
            parsed to summary
        }
    }

    /**
     * Pure-JVM deterministic parser for OSV.dev `/v1/querybatch` JSON.
     * Ordering of `results` strictly aligns 1:1 with input `coords`.
     */
    fun parseOsvQueryBatchResponse(
        rawJson: String,
        coords: List<PinnedDependencyCoordinate>,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<List<ThreatIntelligenceAdvisory>> {
        val root = runCatching { mapAdapter.fromJson(rawJson.trim()) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed OSV.dev batch response JSON."))
        val results = asMapList(root["results"])
        val out = mutableListOf<ThreatIntelligenceAdvisory>()
        results.forEachIndexed { idx, slot ->
            val coord = coords.getOrNull(idx) ?: return@forEachIndexed
            val vulns = asMapList(slot["vulns"])
            vulns.forEach { v ->
                val id = str(v["id"])
                if (id.isBlank()) return@forEach
                val modified = str(v["modified"]).ifBlank { "unknown" }
                val summary = str(v["summary"]).ifBlank { "Advisory $id reported for ${coord.name}@${coord.version}" }
                val sevStr = str(v["severity"]).ifBlank { extractDbSeverity(v) }
                val sev = mapAdvisorySeverity(sevStr, id)
                out.add(
                    ThreatIntelligenceAdvisory(
                        advisoryId = id,
                        sourceFeed = "OSV.dev",
                        affectedPackage = coord.name,
                        affectedVersion = coord.version,
                        severity = sev,
                        title = summary.take(160),
                        publishedOrModified = modified,
                        knownExploited = false,
                        referenceUrl = "https://osv.dev/vulnerability/$id",
                        ingestedAtMillis = nowMillis
                    )
                )
            }
        }
        return Result.success(out)
    }

    // ==================== CISA KEV LIVE FETCH & PARSER ====================

    fun fetchCisaKevFilteredLive(
        keywords: List<String> = listOf("android", "okhttp", "chromium", "webview", "sqlite", "openssl", "java", "kotlin"),
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Pair<List<ThreatIntelligenceAdvisory>, FeedSyncSummary>> = runCatching {
        val req = Request.Builder()
            .url(CISA_KEV_URL)
            .header("Accept", "application/json")
            .header("User-Agent", "ANIKA-Nexus-SOC/2.0")
            .get()
            .build()
        val body = httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("CISA KEV HTTP ${resp.code}: ${resp.message}")
            }
            text
        }
        val (items, totalCatalog) = parseCisaKevJson(body, keywords, maxItems = 25, nowMillis = nowMillis).getOrThrow()
        val summary = FeedSyncSummary(
            feedName = "CISA KEV",
            status = "CONNECTED_OK",
            queriedCount = totalCatalog,
            advisoriesFound = items.size,
            syncedAtMillis = nowMillis,
            detail = "Scanned $totalCatalog CISA KEV entry(s); ${items.size} recent relevant CVE(s) matched stack keywords."
        )
        items to summary
    }

    /**
     * Pure-JVM deterministic parser for CISA Known Exploited Vulnerabilities JSON catalog.
     */
    fun parseCisaKevJson(
        rawJson: String,
        keywords: List<String> = listOf("android", "chromium", "webview", "java", "sqlite", "okhttp"),
        maxItems: Int = 25,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Pair<List<ThreatIntelligenceAdvisory>, Int>> {
        val root = runCatching { mapAdapter.fromJson(rawJson.trim()) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed CISA KEV JSON catalog."))
        val rows = asMapList(root["vulnerabilities"])
        val lowerKeys = keywords.map { it.trim().lowercase(Locale.US) }.filter { it.isNotEmpty() }
        val matched = rows.asSequence()
            .filter { row ->
                if (lowerKeys.isEmpty()) true else {
                    val hay = "${str(row["vendorProject"])} ${str(row["product"])} ${str(row["vulnerabilityName"])} ${str(row["shortDescription"])}"
                        .lowercase(Locale.US)
                    lowerKeys.any { hay.contains(it) }
                }
            }
            .sortedByDescending { str(it["dateAdded"]) }
            .take(maxItems.coerceIn(1, 100))
            .mapNotNull { row ->
                val cve = str(row["cveID"])
                if (cve.isBlank()) return@mapNotNull null
                val vendor = str(row["vendorProject"])
                val product = str(row["product"])
                val name = str(row["vulnerabilityName"]).ifBlank { str(row["shortDescription"]) }
                val added = str(row["dateAdded"])
                val ransomware = str(row["knownRansomwareCampaignUse"]).equals("Known", ignoreCase = true)
                ThreatIntelligenceAdvisory(
                    advisoryId = cve,
                    sourceFeed = "CISA KEV",
                    affectedPackage = "$vendor / $product".trim(' ', '/'),
                    affectedVersion = "See advisory",
                    severity = if (ransomware) SocSeverity.CRITICAL else SocSeverity.HIGH,
                    title = name.take(160),
                    publishedOrModified = added,
                    knownExploited = true,
                    referenceUrl = "https://nvd.nist.gov/vuln/detail/$cve",
                    ingestedAtMillis = nowMillis
                )
            }
            .toList()
        return Result.success(matched to rows.size)
    }

    // ==================== BASE MAINNET (8453) CONTRACT EVENT MONITOR ====================

    suspend fun pollBaseMainnetContractEvents(
        rpcClient: BaseMainnetRpcClient,
        contractAddress: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
        lookbackBlocks: Long = 2_000L,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Pair<List<BaseContractEventAlert>, FeedSyncSummary>> {
        val cleanAddr = contractAddress.trim()
        if (!cleanAddr.matches(Regex("^0x[0-9a-fA-F]{40}$"))) {
            return Result.failure(IllegalArgumentException("Invalid Base Mainnet contract address."))
        }
        val netSnap = rpcClient.fetchNetworkStatus(BaseNetworkEnvironment.BASE_MAINNET)
            .getOrElse { return Result.failure(it) }
        val toBlock = netSnap.blockNumber
        val fromBlock = (toBlock - lookbackBlocks.coerceIn(10L, 5_000L)).coerceAtLeast(0L)

        val filterObj = JSONObject().apply {
            put("address", cleanAddr)
            put("fromBlock", "0x${fromBlock.toString(16)}")
            put("toBlock", "0x${toBlock.toString(16)}")
            put("topics", JSONArray().put(JSONArray(WATCHED_SECURITY_TOPICS)))
        }
        val call = rpcClient.callNetworkFailover(
            endpoints = BaseNetworkEnvironment.BASE_MAINNET.fallbackRpcUrls,
            method = "eth_getLogs",
            params = JSONArray().put(filterObj)
        )
        if (call.jsonResult == null || call.jsonResult.has("error")) {
            val errMsg = call.jsonResult?.optJSONObject("error")?.optString("message")
                ?: call.missReason ?: "eth_getLogs failed"
            return Result.failure(IllegalStateException("Base 8453 eth_getLogs error: $errMsg"))
        }
        val alerts = parseEthGetLogsResponseJson(call.rawResponse, cleanAddr, nowMillis).getOrElse {
            return Result.failure(it)
        }
        val summary = FeedSyncSummary(
            feedName = "Base 8453 Events",
            status = "CONNECTED_OK",
            queriedCount = (toBlock - fromBlock + 1L).toInt(),
            advisoriesFound = alerts.size,
            syncedAtMillis = nowMillis,
            detail = "Scanned blocks #$fromBlock–#$toBlock on ${cleanAddr.take(10)}… via ${call.endpointUrl}: ${alerts.size} security event(s)."
        )
        return Result.success(alerts to summary)
    }

    /**
     * Pure-JVM deterministic decoder for JSON-RPC `eth_getLogs` response payload.
     * Decodes OwnershipTransferred, Approval (highlighting MAX_UINT256), ApprovalForAll,
     * RoleGranted, Upgraded, and Paused events.
     */
    fun parseEthGetLogsResponseJson(
        rawJson: String,
        fallbackContract: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<List<BaseContractEventAlert>> {
        val root = runCatching { mapAdapter.fromJson(rawJson.trim()) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed eth_getLogs JSON response."))
        val logs = asMapList(root["result"])
        val alerts = mutableListOf<BaseContractEventAlert>()

        logs.forEachIndexed { idx, log ->
            val topics = (log["topics"] as? List<*>)?.mapNotNull { it?.toString()?.lowercase(Locale.US) }.orEmpty()
            val topic0 = topics.firstOrNull() ?: return@forEachIndexed
            val addr = str(log["address"]).ifBlank { fallbackContract }
            val txHash = str(log["transactionHash"])
            val blockHex = str(log["blockNumber"]).removePrefix("0x")
            val blockNum = blockHex.toLongOrNull(16) ?: 0L
            val dataHex = str(log["data"]).removePrefix("0x").lowercase(Locale.US)

            when (topic0) {
                TOPIC_OWNERSHIP_TRANSFERRED -> {
                    val prevOwner = decodeTopicAddress(topics.getOrNull(1))
                    val newOwner = decodeTopicAddress(topics.getOrNull(2))
                    alerts.add(
                        BaseContractEventAlert(
                            alertId = "EVT-OWN-$blockNum-$idx",
                            contractAddress = addr,
                            eventName = "OwnershipTransferred",
                            severity = SocSeverity.CRITICAL,
                            blockNumber = blockNum,
                            txHash = txHash,
                            actorOrFrom = prevOwner,
                            targetOrSpender = newOwner,
                            detail = "Contract ownership changed from ${prevOwner.take(12)}… to ${newOwner.take(12)}… at block #$blockNum.",
                            observedAtMillis = nowMillis
                        )
                    )
                }
                TOPIC_ERC20_APPROVAL -> {
                    val owner = decodeTopicAddress(topics.getOrNull(1))
                    val spender = decodeTopicAddress(topics.getOrNull(2))
                    val amount = runCatching { if (dataHex.length >= 64) BigInteger(dataHex.substring(0, 64), 16) else BigInteger.ZERO }
                        .getOrDefault(BigInteger.ZERO)
                    val isUnlimited = amount >= UNLIMITED_ALLOWANCE_THRESHOLD
                    alerts.add(
                        BaseContractEventAlert(
                            alertId = "EVT-APR-$blockNum-$idx",
                            contractAddress = addr,
                            eventName = if (isUnlimited) "Approval (UNLIMITED)" else "Approval",
                            severity = if (isUnlimited) SocSeverity.CRITICAL else SocSeverity.MEDIUM,
                            blockNumber = blockNum,
                            txHash = txHash,
                            actorOrFrom = owner,
                            targetOrSpender = spender,
                            detail = if (isUnlimited) {
                                "Unlimited MAX_UINT256 ERC-20 allowance granted by ${owner.take(12)}… to spender ${spender.take(12)}…."
                            } else {
                                "Bounded ERC-20 allowance granted to ${spender.take(12)}…."
                            },
                            observedAtMillis = nowMillis
                        )
                    )
                }
                TOPIC_APPROVAL_FOR_ALL -> {
                    val owner = decodeTopicAddress(topics.getOrNull(1))
                    val operator = decodeTopicAddress(topics.getOrNull(2))
                    val approved = runCatching {
                        dataHex.length >= 64 && BigInteger(dataHex.substring(0, 64), 16) != BigInteger.ZERO
                    }.getOrDefault(false)
                    alerts.add(
                        BaseContractEventAlert(
                            alertId = "EVT-NFT-$blockNum-$idx",
                            contractAddress = addr,
                            eventName = if (approved) "ApprovalForAll (GRANTED)" else "ApprovalForAll (REVOKED)",
                            severity = if (approved) SocSeverity.HIGH else SocSeverity.INFO,
                            blockNumber = blockNum,
                            txHash = txHash,
                            actorOrFrom = owner,
                            targetOrSpender = operator,
                            detail = if (approved) {
                                "Full NFT collection operator approval granted to ${operator.take(12)}…."
                            } else {
                                "Operator approval revoked for ${operator.take(12)}…."
                            },
                            observedAtMillis = nowMillis
                        )
                    )
                }
                TOPIC_ROLE_GRANTED -> {
                    val roleHash = topics.getOrNull(1).orEmpty().take(14)
                    val account = decodeTopicAddress(topics.getOrNull(2))
                    val sender = decodeTopicAddress(topics.getOrNull(3))
                    alerts.add(
                        BaseContractEventAlert(
                            alertId = "EVT-ROLE-$blockNum-$idx",
                            contractAddress = addr,
                            eventName = "RoleGranted",
                            severity = SocSeverity.HIGH,
                            blockNumber = blockNum,
                            txHash = txHash,
                            actorOrFrom = sender,
                            targetOrSpender = account,
                            detail = "Access-control role $roleHash… granted to ${account.take(12)}… by ${sender.take(12)}….",
                            observedAtMillis = nowMillis
                        )
                    )
                }
                TOPIC_UPGRADED -> {
                    val impl = decodeTopicAddress(topics.getOrNull(1))
                    alerts.add(
                        BaseContractEventAlert(
                            alertId = "EVT-UPG-$blockNum-$idx",
                            contractAddress = addr,
                            eventName = "Upgraded",
                            severity = SocSeverity.CRITICAL,
                            blockNumber = blockNum,
                            txHash = txHash,
                            actorOrFrom = addr,
                            targetOrSpender = impl,
                            detail = "Proxy implementation upgraded to ${impl.take(12)}… at block #$blockNum.",
                            observedAtMillis = nowMillis
                        )
                    )
                }
                TOPIC_PAUSED -> {
                    val caller = if (dataHex.length >= 64) "0x" + dataHex.substring(24, 64) else "unknown"
                    alerts.add(
                        BaseContractEventAlert(
                            alertId = "EVT-PAUSE-$blockNum-$idx",
                            contractAddress = addr,
                            eventName = "Paused",
                            severity = SocSeverity.HIGH,
                            blockNumber = blockNum,
                            txHash = txHash,
                            actorOrFrom = caller,
                            targetOrSpender = addr,
                            detail = "Contract Paused event emitted by ${caller.take(12)}… at block #$blockNum.",
                            observedAtMillis = nowMillis
                        )
                    )
                }
            }
        }
        return Result.success(alerts)
    }

    private fun decodeTopicAddress(topic: String?): String {
        val hex = topic?.trim()?.removePrefix("0x").orEmpty()
        return if (hex.length >= 40) "0x" + hex.takeLast(40) else "0x0000000000000000000000000000000000000000"
    }

    private fun extractDbSeverity(vulnMap: Map<String, Any?>): String {
        val db = vulnMap["database_specific"] as? Map<*, *> ?: return ""
        return db["severity"]?.toString().orEmpty()
    }

    private fun mapAdvisorySeverity(raw: String, id: String): SocSeverity = when (raw.trim().uppercase(Locale.US)) {
        "CRITICAL" -> SocSeverity.CRITICAL
        "HIGH" -> SocSeverity.HIGH
        "MODERATE", "MEDIUM" -> SocSeverity.MEDIUM
        "LOW" -> SocSeverity.LOW
        else -> if (id.startsWith("CVE-", ignoreCase = true) || id.startsWith("GHSA-", ignoreCase = true)) {
            SocSeverity.HIGH
        } else {
            SocSeverity.MEDIUM
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun asMapList(raw: Any?): List<Map<String, Any?>> =
        (raw as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()

    private fun str(raw: Any?): String = raw?.toString()?.trim().orEmpty()
}
