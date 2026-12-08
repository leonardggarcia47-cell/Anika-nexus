package com.example.network

import com.example.domain.CdpPaymasterConfig
import com.example.domain.CoinbaseContractFactoryEngine
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Live HTTPS JSON-RPC 2.0 transport for Coinbase Developer Platform (CDP)
 * ERC-4337 Bundler & Paymaster endpoints (Base Mainnet 8453 / Base Sepolia 84532).
 *
 * Strictly gated: refuses execution unless HTTPS endpoint URL, sealed CDP API key,
 * and Founder Admin MFA authorization are present. Never fabricates live receipts.
 */
object CoinbaseCdpClient {

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun probeSupportedEntryPoints(
        config: CdpPaymasterConfig,
        sealedApiKey: String?,
        founderMfaVerified: Boolean
    ): Result<String> {
        if (!config.isLiveConfigured() || sealedApiKey.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException(
                    "${CoinbaseContractFactoryEngine.LIVE_STATUS_AWAITING}. Configure HTTPS Bundler & Paymaster URLs, CDP Project ID, and sealed API key."
                )
            )
        }
        if (!founderMfaVerified) {
            return Result.failure(SecurityException("Founder Admin + MFA required for live CDP RPC probe."))
        }
        val cleanUrl = CoinbaseContractFactoryEngine.validateHttpsUrl(config.bundlerRpcUrl, "Bundler RPC URL")
            .getOrElse { return Result.failure(it) }
        val payload = """{"jsonrpc":"2.0","id":1,"method":"eth_supportedEntryPoints","params":[]}"""
        return runCatching {
            val req = Request.Builder()
                .url(cleanUrl)
                .addHeader("Authorization", "Bearer $sealedApiKey")
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("CDP Bundler HTTP ${resp.code}: ${body.take(240)}")
                }
                body
            }
        }
    }
}
