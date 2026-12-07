package com.example.network

import com.example.domain.WalletGuardianAndAiGateway
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

data class MarketplaceUsageSummary(
    val tenantId: String,
    val planTier: String,
    val totalRequests: Int,
    val totalBillableCents: Long,
    val rateLimitPerMinute: Int,
    val currentWindowRemaining: Int
)

data class MarketplaceAssessmentResponse(
    val jobId: String,
    val assessmentType: String,
    val status: String,
    val highCount: Int,
    val criticalCount: Int,
    val mediumCount: Int,
    val unitCostCents: Long,
    val summary: String
)

/**
 * Authenticated Android HTTPS client for the ANIKA Security API Marketplace backend
 * (`/backend/security_api_marketplace/server.py`).
 *
 * Security controls:
 * - Enforces HTTPS-only base URL and blocks loopback, private network, and cloud metadata hosts.
 * - `followRedirects(false)` prevents cross-host redirection.
 * - API key is read transiently from Android Keystore AES-256-GCM and never logged or hardcoded.
 */
object SecurityMarketplaceClient {

    private val BLOCKED_HOST_REGEX = Regex(
        "^(localhost|127\\..*|10\\..*|192\\.168\\..*|169\\.254\\..*|0\\.0\\.0\\.0|172\\.(1[6-9]|2\\d|3[0-1])\\..*|\\[::1\\])$",
        RegexOption.IGNORE_CASE
    )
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

    fun validateBaseUrl(rawUrl: String): Result<String> {
        val clean = rawUrl.trim().trimEnd('/')
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Enter the deployed HTTPS Security API Marketplace URL."))
        if (!clean.startsWith("https://", ignoreCase = true)) {
            return Result.failure(SecurityException("Only HTTPS Security API Marketplace URLs are permitted."))
        }
        val uri = runCatching { URI(clean) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed HTTPS URL."))
        val host = uri.host?.lowercase(Locale.US).orEmpty()
        if (host.isBlank() || BLOCKED_HOST_REGEX.matches(host)) {
            return Result.failure(SecurityException("Private, loopback, or link-local metadata hosts are blocked."))
        }
        return Result.success(clean)
    }

    fun submitSmartContractAssessment(
        baseUrl: String,
        apiKey: String?,
        contractName: String,
        soliditySource: String
    ): Result<MarketplaceAssessmentResponse> {
        val cleanBase = validateBaseUrl(baseUrl).getOrElse { return Result.failure(it) }
        val key = requireApiKey(apiKey).getOrElse { return Result.failure(it) }
        val payload = mapAdapter.toJson(
            linkedMapOf(
                "contract_name" to contractName.trim().ifBlank { "Contract" },
                "solidity_source" to soliditySource
            )
        )
        val req = Request.Builder()
            .url("$cleanBase/v1/assessments/smart-contract")
            .header("X-API-Key", key)
            .header("Accept", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()
        return executeMap(req).map(::parseAssessmentResponse)
    }

    fun submitNftContractAssessment(
        baseUrl: String,
        apiKey: String?,
        contractName: String,
        standard: String,
        soliditySource: String
    ): Result<MarketplaceAssessmentResponse> {
        val cleanBase = validateBaseUrl(baseUrl).getOrElse { return Result.failure(it) }
        val key = requireApiKey(apiKey).getOrElse { return Result.failure(it) }
        val payload = mapAdapter.toJson(
            linkedMapOf(
                "contract_name" to contractName.trim().ifBlank { "NftContract" },
                "standard" to standard.trim().ifBlank { "ERC-721" },
                "solidity_source" to soliditySource
            )
        )
        val req = Request.Builder()
            .url("$cleanBase/v1/assessments/nft-contract")
            .header("X-API-Key", key)
            .header("Accept", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()
        return executeMap(req).map(::parseAssessmentResponse)
    }

    fun fetchUsage(baseUrl: String, apiKey: String?): Result<MarketplaceUsageSummary> {
        val cleanBase = validateBaseUrl(baseUrl).getOrElse { return Result.failure(it) }
        val key = requireApiKey(apiKey).getOrElse { return Result.failure(it) }
        val req = Request.Builder()
            .url("$cleanBase/v1/usage")
            .header("X-API-Key", key)
            .header("Accept", "application/json")
            .get()
            .build()
        return executeMap(req).map { m ->
            MarketplaceUsageSummary(
                tenantId = m["tenant_id"]?.toString().orEmpty(),
                planTier = m["plan_tier"]?.toString().orEmpty().ifBlank { "starter" },
                totalRequests = (m["total_requests"] as? Number)?.toInt() ?: 0,
                totalBillableCents = (m["total_billable_cents"] as? Number)?.toLong() ?: 0L,
                rateLimitPerMinute = (m["rate_limit_per_minute"] as? Number)?.toInt() ?: 60,
                currentWindowRemaining = (m["window_remaining"] as? Number)?.toInt() ?: 0
            )
        }
    }

    private fun parseAssessmentResponse(m: Map<String, Any?>): MarketplaceAssessmentResponse =
        MarketplaceAssessmentResponse(
            jobId = m["job_id"]?.toString().orEmpty(),
            assessmentType = m["assessment_type"]?.toString().orEmpty(),
            status = m["status"]?.toString().orEmpty(),
            highCount = (m["high_count"] as? Number)?.toInt() ?: 0,
            criticalCount = (m["critical_count"] as? Number)?.toInt() ?: 0,
            mediumCount = (m["medium_count"] as? Number)?.toInt() ?: 0,
            unitCostCents = (m["unit_cost_cents"] as? Number)?.toLong() ?: 0L,
            summary = m["summary"]?.toString().orEmpty()
        )

    private fun requireApiKey(raw: String?): Result<String> {
        val clean = raw?.trim().orEmpty()
        if (clean.length < 16) {
            return Result.failure(IllegalStateException("Marketplace API key not configured. Seal a tenant API key in Keystore first."))
        }
        return Result.success(clean)
    }

    private fun executeMap(req: Request): Result<Map<String, Any?>> = runCatching {
        httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Marketplace API HTTP ${resp.code}: ${WalletGuardianAndAiGateway.redactSensitiveTokens(text).take(140)}")
            }
            mapAdapter.fromJson(text) ?: throw IllegalStateException("Empty Marketplace API JSON response.")
        }
    }
}
