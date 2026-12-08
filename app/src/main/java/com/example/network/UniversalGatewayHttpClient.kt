package com.example.network

import com.example.domain.CoinbaseContractFactoryEngine
import com.example.domain.GatewayProtocol
import com.example.domain.GatewayProviderState
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class GatewayProbeResult(
    val succeeded: Boolean,
    val latencyMs: Long,
    val detail: String
)

/**
 * Live HTTPS health-probe client for the Universal Live Integration Gateway.
 * - Never fabricates responses.
 * - Enforces HTTPS + rejects loopback/private/metadata IP ranges.
 * - Authenticated third-party probes require a sealed Keystore credential and verified Founder MFA.
 */
object UniversalGatewayHttpClient {

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun probeProvider(
        provider: GatewayProviderState,
        sealedCredential: String?,
        founderMfaVerified: Boolean
    ): GatewayProbeResult {
        val started = System.currentTimeMillis()
        if (provider.isBuiltInLocalOrFirebase && (
            provider.endpointUrl.startsWith("local://") ||
            provider.endpointUrl.startsWith("keystore://") ||
            provider.endpointUrl.startsWith("firebase://")
        )) {
            return GatewayProbeResult(
                succeeded = true,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                detail = "Built-in local/Firebase integration active (${provider.endpointUrl})."
            )
        }
        val cleanUrl = CoinbaseContractFactoryEngine.validateHttpsUrl(provider.endpointUrl, provider.displayName)
            .getOrElse { err ->
                return GatewayProbeResult(false, 0L, err.message ?: "Invalid HTTPS URL.")
            }
        if (cleanUrl.isBlank()) {
            return GatewayProbeResult(false, 0L, "Awaiting HTTPS endpoint URL configuration.")
        }

        // Public Base RPC probes run real JSON-RPC eth_blockNumber
        if (GatewayProtocol.BLOCKCHAIN_RPC in provider.protocols && provider.isBuiltInLocalOrFirebase) {
            return runCatching {
                val payload = """{"jsonrpc":"2.0","id":1,"method":"eth_blockNumber","params":[]}"""
                val req = Request.Builder()
                    .url(cleanUrl)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - started
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        GatewayProbeResult(false, elapsed, "RPC HTTP ${resp.code}: ${body.take(140)}")
                    } else {
                        val hexBlock = Regex("\"result\"\\s*:\\s*\"(0x[0-9a-fA-F]+)\"").find(body)?.groupValues?.get(1)
                        val blockDec = hexBlock?.removePrefix("0x")?.toLongOrNull(16)
                        if (blockDec != null) {
                            GatewayProbeResult(true, elapsed, "Live block #$blockDec verified (${elapsed}ms).")
                        } else {
                            GatewayProbeResult(false, elapsed, "Unexpected RPC body: ${body.take(120)}")
                        }
                    }
                }
            }.getOrElse { err ->
                GatewayProbeResult(false, System.currentTimeMillis() - started, err.message ?: "Network error")
            }
        }

        // External authenticated providers require sealed credential + Founder MFA
        if (sealedCredential.isNullOrBlank()) {
            return GatewayProbeResult(false, 0L, "Awaiting authorized credential sealed in Android Keystore.")
        }
        if (!founderMfaVerified) {
            return GatewayProbeResult(false, 0L, "Blocked: Founder Admin + MFA required before probing authenticated external API.")
        }

        return runCatching {
            val reqBuilder = Request.Builder().url(cleanUrl)
            if (provider.providerId == "anthropic_claude") {
                reqBuilder.addHeader("x-api-key", sealedCredential)
            } else {
                reqBuilder.addHeader("Authorization", "Bearer $sealedCredential")
            }
            val req = if (GatewayProtocol.JSON_RPC in provider.protocols) {
                reqBuilder.post("""{"jsonrpc":"2.0","id":1,"method":"eth_supportedEntryPoints","params":[]}""".toRequestBody(JSON_MEDIA)).build()
            } else {
                reqBuilder.head().build()
            }
            client.newCall(req).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - started
                if (resp.isSuccessful) {
                    GatewayProbeResult(true, elapsed, "Live HTTPS HTTP ${resp.code} (${elapsed}ms).")
                } else {
                    GatewayProbeResult(false, elapsed, "Endpoint responded HTTP ${resp.code} (${elapsed}ms).")
                }
            }
        }.getOrElse { err ->
            GatewayProbeResult(false, System.currentTimeMillis() - started, err.message ?: "Probe failed")
        }
    }
}
