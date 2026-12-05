package com.example.network

import com.example.domain.BaseAddressLookupResult
import com.example.domain.MarketFeedSnapshot
import com.example.domain.NexusEcosystemCatalog
import com.example.domain.ProbeOutcome
import com.example.domain.ProbeStatus
import com.example.domain.PublishingTargetResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

class NexusEcosystemProbeClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(7, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun probeBaseRpc(
        connectionId: String = "chain_rpc",
        endpointUrl: String = NexusEcosystemCatalog.BASE_MAINNET_RPC,
        networkLabel: String = "Base Mainnet (8453)"
    ): ProbeOutcome = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        runCatching {
            val blockPayload = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", 1)
                put("method", "eth_blockNumber")
                put("params", JSONArray())
            }.toString()

            val blockReq = Request.Builder()
                .url(endpointUrl)
                .post(blockPayload.toRequestBody(jsonMediaType))
                .header("Accept", "application/json")
                .build()

            client.newCall(blockReq).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
                if (!resp.isSuccessful) {
                    return@withContext ProbeOutcome(
                        connectionId = connectionId,
                        status = ProbeStatus.DEGRADED,
                        detail = "$networkLabel returned HTTP ${resp.code} ${resp.message}",
                        httpCode = resp.code,
                        latencyMs = latencyMs
                    )
                }
                val json = JSONObject(bodyStr)
                val blockNum = NexusEcosystemCatalog.parseHexToLong(json.optString("result"))
                val gasGwei = fetchGasPriceGweiQuietly(endpointUrl)
                val gasText = gasGwei?.let { " · ${it.stripTrailingZeros().toPlainString()} Gwei" }.orEmpty()
                if (blockNum != null) {
                    ProbeOutcome(
                        connectionId = connectionId,
                        status = ProbeStatus.LIVE,
                        detail = "$networkLabel block #%,d$gasText (read-only)".format(Locale.US, blockNum),
                        httpCode = resp.code,
                        latencyMs = latencyMs
                    )
                } else {
                    ProbeOutcome(
                        connectionId = connectionId,
                        status = ProbeStatus.DEGRADED,
                        detail = "$networkLabel responded without valid block hex",
                        httpCode = resp.code,
                        latencyMs = latencyMs
                    )
                }
            }
        }.getOrElse { err ->
            val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            ProbeOutcome(
                connectionId = connectionId,
                status = ProbeStatus.UNREACHABLE,
                detail = "$networkLabel unreachable: ${err.message ?: err.javaClass.simpleName}",
                latencyMs = latencyMs
            )
        }
    }

    private fun fetchGasPriceGweiQuietly(endpointUrl: String): java.math.BigDecimal? {
        return runCatching {
            val payload = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", 2)
                put("method", "eth_gasPrice")
                put("params", JSONArray())
            }.toString()
            val req = Request.Builder()
                .url(endpointUrl)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string().orEmpty()
                val hex = JSONObject(raw).optString("result")
                NexusEcosystemCatalog.parseWeiHexToGwei(hex)
            }
        }.getOrNull()
    }

    suspend fun fetchCoinGeckoMarketData(): Pair<ProbeOutcome, MarketFeedSnapshot?> = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        runCatching {
            val req = Request.Builder()
                .url(NexusEcosystemCatalog.COINGECKO_SIMPLE_PRICE_URL)
                .get()
                .header("Accept", "application/json")
                .header("User-Agent", "AnikaNexusAndroid/2.0")
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
                if (!resp.isSuccessful) {
                    val outcome = ProbeOutcome(
                        connectionId = "market_data",
                        status = if (resp.code == 429) ProbeStatus.DEGRADED else ProbeStatus.UNREACHABLE,
                        detail = if (resp.code == 429) {
                            "CoinGecko rate limit (HTTP 429) — retry shortly"
                        } else {
                            "CoinGecko returned HTTP ${resp.code}"
                        },
                        httpCode = resp.code,
                        latencyMs = latencyMs
                    )
                    return@withContext outcome to null
                }
                val parsed = NexusEcosystemCatalog.parseCoinGeckoSimplePriceJson(
                    rawJson = raw,
                    latencyMs = latencyMs,
                    httpCode = resp.code
                )
                if (parsed != null) {
                    val detail = String.format(
                        Locale.US,
                        "BTC $%,.0f (%+.1f%%) · ETH $%,.0f (%+.1f%%)",
                        parsed.btc.usdPrice,
                        parsed.btc.change24hPct,
                        parsed.eth.usdPrice,
                        parsed.eth.change24hPct
                    )
                    ProbeOutcome(
                        connectionId = "market_data",
                        status = ProbeStatus.LIVE,
                        detail = detail,
                        httpCode = resp.code,
                        latencyMs = latencyMs
                    ) to parsed
                } else {
                    ProbeOutcome(
                        connectionId = "market_data",
                        status = ProbeStatus.DEGRADED,
                        detail = "CoinGecko response missing bitcoin/ethereum USD fields",
                        httpCode = resp.code,
                        latencyMs = latencyMs
                    ) to null
                }
            }
        }.getOrElse { err ->
            val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            ProbeOutcome(
                connectionId = "market_data",
                status = ProbeStatus.UNREACHABLE,
                detail = "CoinGecko probe failed: ${err.message ?: err.javaClass.simpleName}",
                latencyMs = latencyMs
            ) to null
        }
    }

    suspend fun probeHttpReachability(
        connectionId: String,
        url: String,
        label: String,
        usePost: Boolean = false
    ): ProbeOutcome = withContext(Dispatchers.IO) {
        if (!NexusEcosystemCatalog.isValidHttpUrl(url)) {
            return@withContext ProbeOutcome(
                connectionId = connectionId,
                status = ProbeStatus.UNREACHABLE,
                detail = "Invalid URL: must begin with https:// or http://"
            )
        }
        val startNs = System.nanoTime()
        runCatching {
            val req = Request.Builder()
                .url(url.trim())
                .apply {
                    if (usePost) {
                        post("".toRequestBody(null))
                    } else {
                        head()
                    }
                }
                .header("User-Agent", "AnikaNexusAndroid/2.0")
                .build()

            client.newCall(req).execute().use { resp ->
                val code = resp.code
                if (code == 405 && !usePost) {
                    // Fallback to lightweight GET if HEAD is disallowed
                    return@withContext executeLightweightGet(connectionId, url.trim(), label, startNs)
                }
                val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
                val live = code in 200..399 || code == 403
                val detail = when {
                    code in 200..399 -> "$label reachable (HTTP $code)"
                    code == 403 -> "$label host reachable (HTTP 403 bot protection)"
                    else -> "$label responded with HTTP $code"
                }
                ProbeOutcome(
                    connectionId = connectionId,
                    status = if (live) ProbeStatus.LIVE else ProbeStatus.DEGRADED,
                    detail = detail,
                    httpCode = code,
                    latencyMs = latencyMs
                )
            }
        }.getOrElse { err ->
            val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            ProbeOutcome(
                connectionId = connectionId,
                status = ProbeStatus.UNREACHABLE,
                detail = "$label unreachable: ${err.message ?: err.javaClass.simpleName}",
                latencyMs = latencyMs
            )
        }
    }

    private fun executeLightweightGet(
        connectionId: String,
        url: String,
        label: String,
        startNs: Long
    ): ProbeOutcome {
        val getReq = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", "AnikaNexusAndroid/2.0")
            .build()
        return client.newCall(getReq).execute().use { resp ->
            val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            val code = resp.code
            val live = code in 200..399
            ProbeOutcome(
                connectionId = connectionId,
                status = if (live) ProbeStatus.LIVE else ProbeStatus.DEGRADED,
                detail = "$label responded HTTP $code",
                httpCode = code,
                latencyMs = latencyMs
            )
        }
    }

    suspend fun probePublishingTarget(target: PublishingTargetResult): PublishingTargetResult {
        val outcome = probeHttpReachability(
            connectionId = target.id,
            url = target.url,
            label = target.name
        )
        return target.copy(
            status = outcome.status,
            httpCode = outcome.httpCode,
            latencyMs = outcome.latencyMs,
            detail = outcome.detail
        )
    }

    suspend fun lookupBaseAddressReadOnly(
        address: String,
        endpointUrl: String = NexusEcosystemCatalog.BASE_MAINNET_RPC
    ): Result<BaseAddressLookupResult> = withContext(Dispatchers.IO) {
        val trimmed = address.trim()
        if (!NexusEcosystemCatalog.isValidEvmAddress(trimmed)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid 42-char EVM address (0x + 40 hex)."))
        }
        val startNs = System.nanoTime()
        runCatching {
            val batch = JSONArray().apply {
                put(JSONObject().apply {
                    put("jsonrpc", "2.0"); put("id", 1); put("method", "eth_getBalance")
                    put("params", JSONArray().put(trimmed).put("latest"))
                })
                put(JSONObject().apply {
                    put("jsonrpc", "2.0"); put("id", 2); put("method", "eth_getTransactionCount")
                    put("params", JSONArray().put(trimmed).put("latest"))
                })
                put(JSONObject().apply {
                    put("jsonrpc", "2.0"); put("id", 3); put("method", "eth_getCode")
                    put("params", JSONArray().put(trimmed).put("latest"))
                })
            }
            val req = Request.Builder()
                .url(endpointUrl)
                .post(batch.toString().toRequestBody(jsonMediaType))
                .header("Accept", "application/json")
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
                if (!resp.isSuccessful) {
                    throw IllegalStateException("RPC HTTP ${resp.code}: ${resp.message}")
                }
                val results = JSONArray(raw)
                val byId = mutableMapOf<Int, String>()
                for (i in 0 until results.length()) {
                    val obj = results.getJSONObject(i)
                    byId[obj.optInt("id")] = obj.optString("result")
                }
                val balanceEth = NexusEcosystemCatalog.parseWeiHexToEth(byId[1])
                    ?: throw IllegalStateException("Unable to decode ETH balance.")
                val nonce = NexusEcosystemCatalog.parseHexToLong(byId[2]) ?: 0L
                val codeHex = byId[3].orEmpty().removePrefix("0x").removePrefix("0X")
                val bytecodeBytes = if (codeHex.isBlank()) 0 else codeHex.length / 2

                BaseAddressLookupResult(
                    address = trimmed,
                    ethBalanceFormatted = "${balanceEth.stripTrailingZeros().toPlainString()} ETH",
                    nonce = nonce,
                    bytecodeBytes = bytecodeBytes,
                    isContract = bytecodeBytes > 0,
                    endpointUsed = endpointUrl,
                    latencyMs = latencyMs,
                    checkedAtMs = System.currentTimeMillis()
                )
            }
        }
    }
}
