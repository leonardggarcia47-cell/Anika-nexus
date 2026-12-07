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

data class SseFrame(
    val event: String,
    val dataJson: String
)

data class RemoteToolkitContractSummary(
    val contractVersion: String,
    val toolsCount: Int,
    val schemasCount: Int,
    val rejectedAdHostFound: Boolean,
    val detail: String
)

/**
 * Authenticated Android HTTPS client for the standalone ANIKA AI Application Toolkit
 * backend (`/backend/ai_application_toolkit/server.mjs`).
 *
 * Security controls:
 * - Enforces HTTPS-only base URL.
 * - Blocks loopback, private RFC1918, link-local metadata, and third-party ad-tracker (`trygravity.ai`) hosts.
 * - Disables automatic redirects (`followRedirects(false)`).
 * - Supplies `X-API-Key` transiently from Android Keystore AES-256-GCM; never logged or hardcoded.
 */
object AiToolkitBackendClient {

    private val BLOCKED_HOST_REGEX = Regex(
        "^(localhost|localhost\\.localdomain|metadata\\.google\\.internal|metadata|127\\..*|10\\..*|192\\.168\\..*|169\\.254\\..*|0\\.0\\.0\\.0|172\\.(1[6-9]|2\\d|3[0-1])\\..*|\\[::1\\]|.*\\.local|.*\\.internal|(.*\\.)?trygravity\\.ai)$",
        RegexOption.IGNORE_CASE
    )
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    fun validateBaseUrl(rawUrl: String): Result<String> {
        val clean = rawUrl.trim().trimEnd('/')
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter the deployed HTTPS AI Application Toolkit URL."))
        }
        if (!clean.startsWith("https://", ignoreCase = true)) {
            return Result.failure(SecurityException("Only HTTPS AI Toolkit backend URLs are permitted."))
        }
        val uri = runCatching { URI(clean) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed HTTPS URL."))
        val host = uri.host?.lowercase(Locale.US)?.trimEnd('.').orEmpty()
        if (host.isBlank() || BLOCKED_HOST_REGEX.matches(host)) {
            return Result.failure(
                SecurityException("Blocked host: private, loopback, cloud metadata, and ad-intermediary domains (trygravity.ai) are prohibited.")
            )
        }
        return Result.success(clean)
    }

    fun fetchSharedContract(baseUrl: String, apiKey: String?): Result<RemoteToolkitContractSummary> {
        val cleanBase = validateBaseUrl(baseUrl).getOrElse { return Result.failure(it) }
        val key = requireApiKey(apiKey).getOrElse { return Result.failure(it) }
        val req = Request.Builder()
            .url("$cleanBase/v1/contract")
            .header("X-API-Key", key)
            .header("Accept", "application/json")
            .get()
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Toolkit API HTTP ${resp.code}: ${WalletGuardianAndAiGateway.redactSensitiveTokens(body).take(140)}")
                }
                val map = mapAdapter.fromJson(body) ?: throw IllegalStateException("Empty contract JSON.")
                val version = map["contract_version"]?.toString().orEmpty().ifBlank { "unknown" }
                val toolsCount = (map["tools_count"] as? Number)?.toInt() ?: 0
                val schemas = (map["schemas"] as? List<*>)?.size ?: 0
                val providers = (map["provider_verification"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
                val rejectedAd = providers.any {
                    it["observed_destination_host"]?.toString() == "trygravity.ai" &&
                        it["decision"]?.toString() == "REJECTED_AD_INTERMEDIARY"
                }
                RemoteToolkitContractSummary(
                    contractVersion = version,
                    toolsCount = toolsCount,
                    schemasCount = schemas,
                    rejectedAdHostFound = rejectedAd,
                    detail = "Connected v$version · $toolsCount shared tools · $schemas schemas"
                )
            }
        }
    }

    fun streamRemotePrompt(
        baseUrl: String,
        apiKey: String?,
        prompt: String,
        useRag: Boolean,
        onFrame: (SseFrame) -> Unit
    ): Result<Int> {
        val cleanBase = validateBaseUrl(baseUrl).getOrElse { return Result.failure(it) }
        val key = requireApiKey(apiKey).getOrElse { return Result.failure(it) }
        val payload = mapAdapter.toJson(linkedMapOf("prompt" to prompt, "use_rag" to useRag))
        val req = Request.Builder()
            .url("$cleanBase/v1/ai/stream")
            .header("X-API-Key", key)
            .header("Accept", "text/event-stream")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty()
                    throw IllegalStateException("SSE HTTP ${resp.code}: ${WalletGuardianAndAiGateway.redactSensitiveTokens(err).take(120)}")
                }
                val raw = resp.body?.string().orEmpty()
                val frames = parseSsePayload(raw)
                frames.forEach(onFrame)
                frames.size
            }
        }
    }

    /**
     * Pure-JVM deterministic Server-Sent Events parser (`event:` + `data:` blocks).
     */
    fun parseSsePayload(rawSse: String): List<SseFrame> {
        val out = mutableListOf<SseFrame>()
        var currentEvent = "message"
        val dataBuf = StringBuilder()
        val lines = rawSse.replace("\r\n", "\n").split("\n")
        for (line in lines) {
            when {
                line.isEmpty() -> {
                    if (dataBuf.isNotEmpty()) {
                        out.add(SseFrame(currentEvent, dataBuf.toString().trim()))
                        dataBuf.setLength(0)
                    }
                    currentEvent = "message"
                }
                line.startsWith("event:") -> currentEvent = line.removePrefix("event:").trim().ifBlank { "message" }
                line.startsWith("data:") -> {
                    if (dataBuf.isNotEmpty()) dataBuf.append('\n')
                    dataBuf.append(line.removePrefix("data:").trim())
                }
            }
        }
        if (dataBuf.isNotEmpty()) {
            out.add(SseFrame(currentEvent, dataBuf.toString().trim()))
        }
        return out
    }

    private fun requireApiKey(raw: String?): Result<String> {
        val clean = raw?.trim().orEmpty()
        if (clean.length < 16) {
            return Result.failure(IllegalStateException("AI Toolkit API key not configured. Seal an X-API-Key in Keystore first."))
        }
        return Result.success(clean)
    }
}
