package com.example.network

import android.util.Log
import com.example.data.local.RpcHealthMetricDao
import com.example.data.local.RpcHealthMetricEntity
import com.example.domain.AbiCalldataTool
import com.example.domain.AnikaConstants
import com.example.domain.AnikaOperationalToolsEngine
import com.example.domain.BaseBlockSummary
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.BatchAddressAuditItem
import com.example.domain.BytecodeAnalysisReport
import com.example.domain.Erc20InspectionSnapshot
import com.example.domain.TxHashValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.util.concurrent.TimeUnit

data class RpcCallResult(
    val endpointUrl: String,
    val rawResponse: String,
    val jsonResult: JSONObject?,
    val latencyMs: Long,
    val httpCode: Int?,
    val missReason: String?
)

data class WalletChainSnapshot(
    val address: String,
    val ethBalance: BigDecimal,
    val weiBalance: BigInteger,
    val transactionCount: Long,
    val latestBlockNumber: Long,
    val endpointUsed: String,
    val chainId: Long = AnikaConstants.BASE_CHAIN_ID
)

data class ContractInspectionResult(
    val label: String,
    val address: String,
    val bytecodeBytes: Int,
    val isDeployed: Boolean,
    val ethBalance: BigDecimal,
    val nonce: Long,
    val endpointUsed: String
)

data class FactoryDeployPreflight(
    val estimatedGas: Long,
    val gasPriceGwei: BigDecimal,
    val estimatedFeeEth: BigDecimal,
    val bytecodeBytes: Int,
    val endpointUsed: String,
    val isReady: Boolean,
    val errorMessage: String? = null
)

data class TxReceiptSnapshot(
    val txHash: String,
    val statusHex: String?, // 0x1 or 0x0
    val blockNumber: Long?,
    val endpointUsed: String,
    val rawResponse: String
)

data class NetworkStatusSnapshot(
    val expectedChainId: Long,
    val reportedChainId: Long?,
    val blockNumber: Long,
    val gasPriceGwei: BigDecimal,
    val endpointUsed: String,
    val latencyMs: Long
)

open class BaseMainnetRpcClient(
    private val rpcHealthMetricDao: RpcHealthMetricDao? = null
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val loggingInterceptor = HttpLoggingInterceptor { message ->
        Log.d("BaseRpcNetwork", message)
    }.apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val metricsInterceptor = Interceptor { chain ->
        val request = chain.request()
        val url = request.url.toString()
        val rpcMethod = request.header("X-Rpc-Method") ?: "json_rpc"
        val startNs = System.nanoTime()
        try {
            val response: Response = chain.proceed(request)
            val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            val code = response.code
            if (code == 502 || code == 504) {
                Log.w("BaseRpcNetwork", "Gateway timeout HTTP $code from $url for $rpcMethod (${latencyMs}ms)")
            }
            BaseRpcMetricsStore.record(
                endpointUrl = url,
                method = rpcMethod,
                httpCode = code,
                latencyMs = latencyMs,
                errorMessage = if (!response.isSuccessful) "HTTP $code ${response.message}" else null
            )
            response
        } catch (e: Exception) {
            val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            Log.e("BaseRpcNetwork", "RPC exception from $url for $rpcMethod: ${e.message}")
            BaseRpcMetricsStore.record(
                endpointUrl = url,
                method = rpcMethod,
                httpCode = null,
                latencyMs = latencyMs,
                errorMessage = e.message ?: e::class.java.simpleName
            )
            throw e
        }
    }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .addInterceptor(metricsInterceptor)
        .addInterceptor(loggingInterceptor)
        .build()

    open suspend fun callSingleEndpoint(
        endpointUrl: String,
        method: String,
        params: JSONArray = JSONArray()
    ): RpcCallResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", 1)
            put("method", method)
            put("params", params)
        }.toString()

        val request = Request.Builder()
            .url(endpointUrl)
            .header("X-Rpc-Method", method)
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        val startNs = System.nanoTime()
        try {
            httpClient.newCall(request).execute().use { response ->
                val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val miss = if (response.code == 502 || response.code == 504) {
                        "Gateway timeout HTTP ${response.code}"
                    } else {
                        "HTTP ${response.code}"
                    }
                    return@withContext RpcCallResult(
                        endpointUrl = endpointUrl,
                        rawResponse = body.ifBlank { "{\"error\":\"$miss\"}" },
                        jsonResult = null,
                        latencyMs = latencyMs,
                        httpCode = response.code,
                        missReason = miss
                    )
                }
                val parsed = runCatching { JSONObject(body) }.getOrNull()
                val rpcError = extractRpcErrorMessage(parsed)
                RpcCallResult(
                    endpointUrl = endpointUrl,
                    rawResponse = body,
                    jsonResult = parsed,
                    latencyMs = latencyMs,
                    httpCode = response.code,
                    missReason = rpcError?.takeIf { it.isNotBlank() }
                )
            }
        } catch (e: Exception) {
            val latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            val errMsg = e.message ?: "Network failure"
            RpcCallResult(
                endpointUrl = endpointUrl,
                rawResponse = "{\"error\":\"$errMsg\"}",
                jsonResult = null,
                latencyMs = latencyMs,
                httpCode = null,
                missReason = errMsg
            )
        }
    }

    suspend fun callWithFailover(
        method: String,
        params: JSONArray = JSONArray()
    ): RpcCallResult {
        var lastResult: RpcCallResult? = null
        for (descriptor in BaseRpcMetricsStore.endpoints) {
            val res = callSingleEndpoint(descriptor.url, method, params)
            lastResult = res
            val blockSuccess = res.jsonResult != null && res.missReason == null
            if (blockSuccess) {
                return res
            }
        }
        return lastResult ?: RpcCallResult(
            endpointUrl = BaseRpcMetricsStore.endpoints.first().url,
            rawResponse = "{\"error\":\"All Base RPC endpoints failed\"}",
            jsonResult = null,
            latencyMs = 0L,
            httpCode = null,
            missReason = "All Base RPC endpoints failed"
        )
    }

    suspend fun pingAllEndpointsAndPersist(): List<RpcHealthMetricEntity> {
        val results = mutableListOf<RpcHealthMetricEntity>()
        for (endpoint in BaseRpcMetricsStore.endpoints) {
            val res = callSingleEndpoint(endpoint.url, "eth_blockNumber", JSONArray())
            val existing = rpcHealthMetricDao?.getByUrl(endpoint.url)
            val blockHex = res.jsonResult?.optString("result")?.takeIf { it.startsWith("0x") }
            val blockNumber = blockHex?.removePrefix("0x")?.toLongOrNull(16)
            val isSuccess = blockNumber != null
            val isTimeout = res.httpCode == 502 || res.httpCode == 504
            val now = System.currentTimeMillis()
            val updated = RpcHealthMetricEntity(
                endpointUrl = endpoint.url,
                endpointName = endpoint.name,
                lastSuccessfulPingAt = if (isSuccess) now else existing?.lastSuccessfulPingAt,
                lastLatencyMs = res.latencyMs,
                consecutiveFailures = if (isSuccess) 0 else (existing?.consecutiveFailures ?: 0) + 1,
                gatewayTimeoutCount = (existing?.gatewayTimeoutCount ?: 0) + if (isTimeout) 1 else 0,
                lastHttpStatus = res.httpCode,
                lastBlockNumber = blockNumber ?: existing?.lastBlockNumber,
                updatedAt = now
            )
            rpcHealthMetricDao?.upsert(updated)
            results.add(updated)
        }
        return results
    }

    private fun extractRpcErrorMessage(parsed: JSONObject?): String? {
        if (parsed == null || !parsed.has("error") || parsed.isNull("error")) return null
        val errObj = parsed.optJSONObject("error")
        if (errObj != null) {
            val msg = errObj.optString("message").trim()
            val code = if (errObj.has("code")) errObj.optInt("code") else null
            return when {
                msg.isNotEmpty() -> msg
                code != null -> "JSON-RPC error code $code"
                else -> errObj.toString()
            }
        }
        return parsed.optString("error").trim().takeIf { it.isNotEmpty() && it != "null" }
    }

    private suspend fun callPinnedOrFailover(
        preferredEndpointUrl: String,
        method: String,
        params: JSONArray
    ): RpcCallResult {
        val pinned = callSingleEndpoint(preferredEndpointUrl, method, params)
        if (pinned.jsonResult != null && pinned.missReason == null) {
            return pinned
        }
        return callWithFailover(method, params)
    }

    open suspend fun fetchWalletSnapshot(address: String): Result<WalletChainSnapshot> {
        val cleanAddress = address.trim()
        val checksumAddress = runCatching {
            if (!cleanAddress.matches(Regex("^0[xX][0-9a-fA-F]{40}$"))) {
                return Result.failure(
                    IllegalArgumentException("Invalid EVM wallet address '$cleanAddress'. Expected 0x followed by 40 hex chars.")
                )
            }
            org.web3j.crypto.Keys.toChecksumAddress(cleanAddress.lowercase())
        }.getOrElse { return Result.failure(it) }

        val balanceCall = callWithFailover("eth_getBalance", JSONArray().put(checksumAddress).put("latest"))
        val balanceHex = balanceCall.jsonResult?.optString("result")
        if (balanceCall.missReason != null || balanceHex.isNullOrBlank() || !balanceHex.startsWith("0x")) {
            return Result.failure(
                IllegalStateException(balanceCall.missReason ?: "Failed to fetch Base ETH balance")
            )
        }
        val wei = balanceHex.removePrefix("0x").ifEmpty { "0" }.toBigIntegerOrNull(16)
            ?: return Result.failure(IllegalStateException("Malformed eth_getBalance hex '$balanceHex'"))
        val eth = BigDecimal(wei).divide(BigDecimal.TEN.pow(18), 9, RoundingMode.HALF_UP)

        // Pin nonce & block queries to the same healthy endpoint that served eth_getBalance
        // so balance, nonce, and block height remain consistent; fall back only if it errors.
        val healthyEndpoint = balanceCall.endpointUrl
        val nonceCall = callPinnedOrFailover(
            healthyEndpoint,
            "eth_getTransactionCount",
            JSONArray().put(checksumAddress).put("latest")
        )
        val nonceHex = nonceCall.jsonResult?.optString("result").orEmpty()
        val nonce = nonceHex.removePrefix("0x").toLongOrNull(16) ?: 0L

        val blockCall = callPinnedOrFailover(healthyEndpoint, "eth_blockNumber", JSONArray())
        val blockHex = blockCall.jsonResult?.optString("result").orEmpty()
        val blockNumber = blockHex.removePrefix("0x").toLongOrNull(16) ?: 0L

        return Result.success(
            WalletChainSnapshot(
                address = checksumAddress,
                ethBalance = eth,
                weiBalance = wei,
                transactionCount = nonce,
                latestBlockNumber = blockNumber,
                endpointUsed = healthyEndpoint,
                chainId = AnikaConstants.BASE_CHAIN_ID
            )
        )
    }

    suspend fun inspectContractCode(label: String, address: String): Result<ContractInspectionResult> {
        val codeCall = callWithFailover("eth_getCode", JSONArray().put(address).put("latest"))
        val codeHex = codeCall.jsonResult?.optString("result")
            ?: return Result.failure(IllegalStateException(codeCall.missReason ?: "eth_getCode failed"))
        val bytesCount = (codeHex.removePrefix("0x").length) / 2

        val balCall = callWithFailover("eth_getBalance", JSONArray().put(address).put("latest"))
        val wei = balCall.jsonResult?.optString("result").orEmpty()
            .removePrefix("0x").ifEmpty { "0" }.toBigIntegerOrNull(16) ?: BigInteger.ZERO
        val eth = BigDecimal(wei).divide(BigDecimal.TEN.pow(18), 9, RoundingMode.HALF_UP)

        val nonceCall = callWithFailover("eth_getTransactionCount", JSONArray().put(address).put("latest"))
        val nonce = nonceCall.jsonResult?.optString("result").orEmpty()
            .removePrefix("0x").toLongOrNull(16) ?: 0L

        return Result.success(
            ContractInspectionResult(
                label = label,
                address = address,
                bytecodeBytes = bytesCount,
                isDeployed = bytesCount > 0,
                ethBalance = eth,
                nonce = nonce,
                endpointUsed = codeCall.endpointUrl
            )
        )
    }

    suspend fun estimateFactoryDeployment(fromAddress: String): FactoryDeployPreflight {
        val initcodeBytes = AnikaConstants.FACTORY_INITCODE_BYTECODE.removePrefix("0x").length / 2
        val txObject = JSONObject().apply {
            put("from", fromAddress)
            put("data", AnikaConstants.FACTORY_INITCODE_BYTECODE)
        }
        var gasCall = callWithFailover("eth_estimateGas", JSONArray().put(txObject))
        var gasHex = gasCall.jsonResult?.optString("result").orEmpty()
        var estimatedGas = gasHex.removePrefix("0x").toLongOrNull(16)
        if (estimatedGas == null) {
            val dataOnlyObj = JSONObject().apply {
                put("data", AnikaConstants.FACTORY_INITCODE_BYTECODE)
            }
            gasCall = callWithFailover("eth_estimateGas", JSONArray().put(dataOnlyObj))
            gasHex = gasCall.jsonResult?.optString("result").orEmpty()
            estimatedGas = gasHex.removePrefix("0x").toLongOrNull(16)
        }

        val priceCall = callWithFailover("eth_gasPrice", JSONArray())
        val priceHex = priceCall.jsonResult?.optString("result").orEmpty()
        val gasPriceWei = priceHex.removePrefix("0x").toBigIntegerOrNull(16) ?: BigInteger.ZERO
        val gasPriceGwei = BigDecimal(gasPriceWei).divide(BigDecimal.TEN.pow(9), 6, RoundingMode.HALF_UP)

        if (estimatedGas == null) {
            return FactoryDeployPreflight(
                estimatedGas = 0L,
                gasPriceGwei = gasPriceGwei,
                estimatedFeeEth = BigDecimal.ZERO,
                bytecodeBytes = initcodeBytes,
                endpointUsed = gasCall.endpointUrl,
                isReady = false,
                errorMessage = gasCall.missReason ?: "eth_estimateGas failed"
            )
        }

        val totalWei = BigDecimal(gasPriceWei).multiply(BigDecimal.valueOf(estimatedGas))
        val feeEth = totalWei.divide(BigDecimal.TEN.pow(18), 9, RoundingMode.HALF_UP)
        return FactoryDeployPreflight(
            estimatedGas = estimatedGas,
            gasPriceGwei = gasPriceGwei,
            estimatedFeeEth = feeEth,
            bytecodeBytes = initcodeBytes,
            endpointUsed = gasCall.endpointUrl,
            isReady = true
        )
    }

    open suspend fun fetchTransactionReceipt(txHash: String): RpcCallResult {
        return callWithFailover("eth_getTransactionReceipt", JSONArray().put(txHash))
    }

    suspend fun fetchTransactionByHash(txHash: String): RpcCallResult {
        return callWithFailover("eth_getTransactionByHash", JSONArray().put(txHash))
    }

    fun parseReceipt(txHash: String, call: RpcCallResult): TxReceiptSnapshot? {
        val resultObj = call.jsonResult?.optJSONObject("result") ?: return null
        val statusHex = resultObj.optString("status").takeIf { it.startsWith("0x") }
        val blockHex = resultObj.optString("blockNumber").takeIf { it.startsWith("0x") }
        val blockNumber = blockHex?.removePrefix("0x")?.toLongOrNull(16)
        return TxReceiptSnapshot(
            txHash = txHash,
            statusHex = statusHex,
            blockNumber = blockNumber,
            endpointUsed = call.endpointUrl,
            rawResponse = call.rawResponse
        )
    }

    suspend fun executeEthCall(
        toAddress: String,
        dataHex: String,
        fromAddress: String? = null
    ): Result<Pair<String, String>> {
        val txObj = JSONObject().apply {
            put("to", toAddress.trim())
            put("data", dataHex.trim())
            fromAddress?.trim()?.takeIf { it.startsWith("0x") && it.length == 42 }?.let {
                put("from", it)
            }
        }
        val call = callWithFailover("eth_call", JSONArray().put(txObj).put("latest"))
        val resultHex = call.jsonResult?.optString("result")
        if (resultHex.isNullOrBlank() || !resultHex.startsWith("0x") || call.missReason != null) {
            return Result.failure(
                IllegalStateException(call.missReason ?: "eth_call failed on Base Mainnet")
            )
        }
        return Result.success(resultHex to call.endpointUrl)
    }

    suspend fun estimateCallGas(
        toAddress: String,
        dataHex: String,
        fromAddress: String? = null
    ): Result<Long> {
        val txObj = JSONObject().apply {
            put("to", toAddress.trim())
            put("data", dataHex.trim())
            fromAddress?.trim()?.takeIf { it.startsWith("0x") && it.length == 42 }?.let {
                put("from", it)
            }
        }
        val call = callWithFailover("eth_estimateGas", JSONArray().put(txObj))
        val gasHex = call.jsonResult?.optString("result").orEmpty()
        val gasUnits = gasHex.removePrefix("0x").toLongOrNull(16)
            ?: return Result.failure(IllegalStateException(call.missReason ?: "eth_estimateGas failed"))
        return Result.success(gasUnits)
    }

    suspend fun inspectErc20Token(
        contractAddress: String,
        holderAddress: String
    ): Result<Erc20InspectionSnapshot> {
        val cleanContract = contractAddress.trim()
        val cleanHolder = holderAddress.trim()
        val codeRes = callWithFailover("eth_getCode", JSONArray().put(cleanContract).put("latest"))
        val codeHex = codeRes.jsonResult?.optString("result").orEmpty()
        if (codeHex == "0x" || codeHex.isBlank()) {
            return Result.failure(IllegalStateException("No contract bytecode deployed at $cleanContract on Base 8453."))
        }

        val nameRes = executeEthCall(cleanContract, AbiCalldataTool.encodeNoArgCall("name"))
        val symbolRes = executeEthCall(cleanContract, AbiCalldataTool.encodeNoArgCall("symbol"))
        val decimalsRes = executeEthCall(cleanContract, AbiCalldataTool.encodeNoArgCall("decimals"))
        val supplyRes = executeEthCall(cleanContract, AbiCalldataTool.encodeNoArgCall("totalSupply"))
        val balanceRes = executeEthCall(cleanContract, AbiCalldataTool.encodeBalanceOfCall(cleanHolder))

        val decimals = decimalsRes.getOrNull()?.first?.let { AbiCalldataTool.decodeUint8Result(it) } ?: 18
        val rawSupply = supplyRes.getOrNull()?.first?.let { AbiCalldataTool.decodeUint256Result(it) } ?: BigInteger.ZERO
        val rawBalance = balanceRes.getOrNull()?.first?.let { AbiCalldataTool.decodeUint256Result(it) } ?: BigInteger.ZERO
        val tokenName = nameRes.getOrNull()?.first?.let { AbiCalldataTool.decodeStringResult(it) }?.ifBlank { "Unknown Token" }
            ?: "Unknown Token"
        val tokenSymbol = symbolRes.getOrNull()?.first?.let { AbiCalldataTool.decodeStringResult(it) }?.ifBlank { "ERC20" }
            ?: "ERC20"

        return Result.success(
            Erc20InspectionSnapshot(
                contractAddress = cleanContract,
                holderAddress = cleanHolder,
                name = tokenName,
                symbol = tokenSymbol,
                decimals = decimals,
                rawTotalSupply = rawSupply,
                formattedTotalSupply = AbiCalldataTool.formatTokenAmount(rawSupply, decimals),
                rawHolderBalance = rawBalance,
                formattedHolderBalance = AbiCalldataTool.formatTokenAmount(rawBalance, decimals),
                endpointUsed = balanceRes.getOrNull()?.second ?: codeRes.endpointUrl
            )
        )
    }

    suspend fun fetchLatestBaseBlockSummary(): Result<BaseBlockSummary> {
        val blockCall = callWithFailover("eth_getBlockByNumber", JSONArray().put("latest").put(false))
        val blockObj = blockCall.jsonResult?.optJSONObject("result")
            ?: return Result.failure(IllegalStateException(blockCall.missReason ?: "Failed to fetch latest Base block"))

        val blockNumber = blockObj.optString("number").removePrefix("0x").toLongOrNull(16) ?: 0L
        val blockHash = blockObj.optString("hash")
        val timestampSec = blockObj.optString("timestamp").removePrefix("0x").toLongOrNull(16) ?: 0L
        val gasUsed = blockObj.optString("gasUsed").removePrefix("0x").toLongOrNull(16) ?: 0L
        val gasLimit = blockObj.optString("gasLimit").removePrefix("0x").toLongOrNull(16) ?: 0L
        val txCount = blockObj.optJSONArray("transactions")?.length() ?: 0
        val baseFeeWei = blockObj.optString("baseFeePerGas")
            .takeIf { it.startsWith("0x") }
            ?.removePrefix("0x")
            ?.toBigIntegerOrNull(16)
        val baseFeeGwei = baseFeeWei?.let {
            BigDecimal(it).divide(BigDecimal.TEN.pow(9), 6, RoundingMode.HALF_UP)
        }

        val priceCall = callWithFailover("eth_gasPrice", JSONArray())
        val priceWei = priceCall.jsonResult?.optString("result")
            ?.removePrefix("0x")
            ?.toBigIntegerOrNull(16) ?: BigInteger.ZERO
        val liveGasPriceGwei = BigDecimal(priceWei).divide(BigDecimal.TEN.pow(9), 6, RoundingMode.HALF_UP)

        return Result.success(
            BaseBlockSummary(
                blockNumber = blockNumber,
                blockHash = blockHash,
                timestampSeconds = timestampSec,
                transactionCount = txCount,
                gasUsed = gasUsed,
                gasLimit = gasLimit,
                baseFeeGwei = baseFeeGwei,
                liveGasPriceGwei = liveGasPriceGwei,
                endpointUsed = blockCall.endpointUrl
            )
        )
    }

    suspend fun fetchRawContractBytecode(address: String): Result<BytecodeAnalysisReport> {
        val clean = address.trim()
        val call = callWithFailover("eth_getCode", JSONArray().put(clean).put("latest"))
        val codeHex = call.jsonResult?.optString("result")
        if (codeHex.isNullOrBlank() || call.missReason != null) {
            return Result.failure(
                IllegalStateException(call.missReason ?: "Failed to fetch contract bytecode for $clean")
            )
        }
        return Result.success(AnikaOperationalToolsEngine.analyzeEvmBytecode(clean, codeHex))
    }

    suspend fun auditBatchAddressesAndTxHashes(inputs: List<String>): List<BatchAddressAuditItem> {
        val results = mutableListOf<BatchAddressAuditItem>()
        for (raw in inputs) {
            val clean = raw.trim()
            if (clean.isEmpty()) continue
            when {
                TxHashValidator.isValidBaseTxHash(clean) -> {
                    val receiptCall = fetchTransactionReceipt(clean)
                    val receipt = parseReceipt(clean, receiptCall)
                    val statusText = when {
                        receipt != null && receipt.statusHex == "0x1" ->
                            "Confirmed (Block #${receipt.blockNumber ?: "?"}) via ${receipt.endpointUsed}"
                        receipt != null && receipt.statusHex == "0x0" ->
                            "Reverted (Block #${receipt.blockNumber ?: "?"})"
                        receiptCall.missReason != null ->
                            "RPC miss: ${receiptCall.missReason}"
                        else -> "Pending / Not yet indexed on Base 8453"
                    }
                    results.add(
                        BatchAddressAuditItem(
                            input = clean,
                            kind = "BASE TX HASH",
                            normalizedId = clean.lowercase(),
                            isValidFormat = true,
                            statusDetail = statusText
                        )
                    )
                }
                clean.startsWith("0x") && clean.length == 42 &&
                    clean.drop(2).all { it.isDigit() || it.lowercaseChar() in 'a'..'f' } -> {
                    val checksum = org.web3j.crypto.Keys.toChecksumAddress(clean)
                    val snapRes = fetchWalletSnapshot(checksum)
                    val codeCall = callWithFailover("eth_getCode", JSONArray().put(checksum).put("latest"))
                    val isContract = (codeCall.jsonResult?.optString("result")?.removePrefix("0x")?.length ?: 0) > 0
                    val detail = snapRes.fold(
                        onSuccess = { snap ->
                            "${if (isContract) "Contract" else "EOA"} · ${snap.ethBalance.toPlainString()} ETH · Nonce ${snap.transactionCount}"
                        },
                        onFailure = { err ->
                            "${if (isContract) "Contract" else "EOA"} · RPC error: ${err.message}"
                        }
                    )
                    results.add(
                        BatchAddressAuditItem(
                            input = clean,
                            kind = if (isContract) "CONTRACT" else "EVM WALLET",
                            normalizedId = checksum,
                            isValidFormat = true,
                            statusDetail = detail
                        )
                    )
                }
                else -> {
                    results.add(
                        BatchAddressAuditItem(
                            input = clean,
                            kind = "INVALID",
                            normalizedId = clean,
                            isValidFormat = false,
                            statusDetail = "Must be a 42-char 0x address or 66-char 0x transaction hash"
                        )
                    )
                }
            }
        }
        return results
    }

    suspend fun callNetworkFailover(
        endpoints: List<String>,
        method: String,
        params: JSONArray = JSONArray()
    ): RpcCallResult {
        val list = endpoints.ifEmpty { listOf(BaseNetworkEnvironment.BASE_SEPOLIA.primaryRpcUrl) }
        var lastResult: RpcCallResult? = null
        for (url in list) {
            val res = callSingleEndpoint(url, method, params)
            lastResult = res
            if (res.jsonResult != null && res.missReason == null) {
                return res
            }
        }
        return lastResult ?: RpcCallResult(
            endpointUrl = list.first(),
            rawResponse = "{\"error\":\"All network RPC endpoints failed\"}",
            jsonResult = null,
            latencyMs = 0L,
            httpCode = null,
            missReason = "All network RPC endpoints failed"
        )
    }

    suspend fun fetchNetworkStatus(network: BaseNetworkEnvironment): Result<NetworkStatusSnapshot> {
        val chainCall = callNetworkFailover(network.fallbackRpcUrls, "eth_chainId", JSONArray())
        val chainHex = chainCall.jsonResult?.optString("result")
        if (chainHex.isNullOrBlank() || !chainHex.startsWith("0x")) {
            return Result.failure(
                IllegalStateException(chainCall.missReason ?: "Failed to query ${network.networkName} RPC")
            )
        }
        val reportedChain = chainHex.removePrefix("0x").toLongOrNull(16)

        val blockCall = callNetworkFailover(network.fallbackRpcUrls, "eth_blockNumber", JSONArray())
        val blockNumber = blockCall.jsonResult?.optString("result")
            ?.removePrefix("0x")?.toLongOrNull(16) ?: 0L

        val gasCall = callNetworkFailover(network.fallbackRpcUrls, "eth_gasPrice", JSONArray())
        val gasWei = gasCall.jsonResult?.optString("result")
            ?.removePrefix("0x")?.toBigIntegerOrNull(16) ?: BigInteger.ZERO
        val gasGwei = BigDecimal(gasWei).divide(BigDecimal.TEN.pow(9), 6, RoundingMode.HALF_UP)

        return Result.success(
            NetworkStatusSnapshot(
                expectedChainId = network.chainId,
                reportedChainId = reportedChain,
                blockNumber = blockNumber,
                gasPriceGwei = gasGwei,
                endpointUsed = chainCall.endpointUrl,
                latencyMs = chainCall.latencyMs
            )
        )
    }

    suspend fun inspectContractOnNetwork(
        network: BaseNetworkEnvironment,
        address: String
    ): Result<ContractInspectionResult> {
        val clean = address.trim()
        val codeCall = callNetworkFailover(network.fallbackRpcUrls, "eth_getCode", JSONArray().put(clean).put("latest"))
        val codeHex = codeCall.jsonResult?.optString("result")
            ?: return Result.failure(IllegalStateException(codeCall.missReason ?: "eth_getCode failed"))
        val bytesCount = codeHex.removePrefix("0x").length / 2

        val balCall = callNetworkFailover(network.fallbackRpcUrls, "eth_getBalance", JSONArray().put(clean).put("latest"))
        val wei = balCall.jsonResult?.optString("result").orEmpty()
            .removePrefix("0x").ifEmpty { "0" }.toBigIntegerOrNull(16) ?: BigInteger.ZERO
        val eth = BigDecimal(wei).divide(BigDecimal.TEN.pow(18), 9, RoundingMode.HALF_UP)

        val nonceCall = callNetworkFailover(network.fallbackRpcUrls, "eth_getTransactionCount", JSONArray().put(clean).put("latest"))
        val nonce = nonceCall.jsonResult?.optString("result").orEmpty()
            .removePrefix("0x").toLongOrNull(16) ?: 0L

        return Result.success(
            ContractInspectionResult(
                label = "${network.shortLabel} Contract",
                address = clean,
                bytecodeBytes = bytesCount,
                isDeployed = bytesCount > 0,
                ethBalance = eth,
                nonce = nonce,
                endpointUsed = codeCall.endpointUrl
            )
        )
    }

    suspend fun executeEthCallOnNetwork(
        network: BaseNetworkEnvironment,
        toAddress: String,
        dataHex: String,
        fromAddress: String? = null
    ): Result<Pair<String, String>> {
        val txObj = JSONObject().apply {
            put("to", toAddress.trim())
            put("data", dataHex.trim())
            fromAddress?.trim()?.takeIf { it.startsWith("0x") && it.length == 42 }?.let {
                put("from", it)
            }
        }
        val call = callNetworkFailover(network.fallbackRpcUrls, "eth_call", JSONArray().put(txObj).put("latest"))
        val resultHex = call.jsonResult?.optString("result")
        if (resultHex.isNullOrBlank() || !resultHex.startsWith("0x") || call.missReason != null) {
            return Result.failure(
                IllegalStateException(call.missReason ?: "eth_call failed on ${network.networkName}")
            )
        }
        return Result.success(resultHex to call.endpointUrl)
    }

    suspend fun estimateDeployGasOnNetwork(
        network: BaseNetworkEnvironment,
        bytecodeHex: String,
        fromAddress: String? = null
    ): Result<Pair<Long, BigDecimal>> {
        val txObj = JSONObject().apply {
            put("data", bytecodeHex.trim())
            fromAddress?.trim()?.takeIf { it.startsWith("0x") && it.length == 42 }?.let {
                put("from", it)
            }
        }
        val gasCall = callNetworkFailover(network.fallbackRpcUrls, "eth_estimateGas", JSONArray().put(txObj))
        val estGas = gasCall.jsonResult?.optString("result").orEmpty()
            .removePrefix("0x").toLongOrNull(16)
            ?: return Result.failure(IllegalStateException(gasCall.missReason ?: "eth_estimateGas failed on ${network.shortLabel}"))

        val priceCall = callNetworkFailover(network.fallbackRpcUrls, "eth_gasPrice", JSONArray())
        val gasPriceWei = priceCall.jsonResult?.optString("result").orEmpty()
            .removePrefix("0x").toBigIntegerOrNull(16) ?: BigInteger.ZERO
        val gasGwei = BigDecimal(gasPriceWei).divide(BigDecimal.TEN.pow(9), 6, RoundingMode.HALF_UP)
        return Result.success(estGas to gasGwei)
    }

    suspend fun fetchChainIdOnNetwork(network: BaseNetworkEnvironment): Result<Pair<Long, String>> {
        val call = callNetworkFailover(network.fallbackRpcUrls, "eth_chainId", JSONArray())
        val hex = call.jsonResult?.optString("result").orEmpty()
        val chainId = hex.removePrefix("0x").toLongOrNull(16)
            ?: return Result.failure(IllegalStateException(call.missReason ?: "eth_chainId unavailable"))
        return Result.success(chainId to call.endpointUrl)
    }

    suspend fun fetchNonceOnNetwork(
        network: BaseNetworkEnvironment,
        address: String,
        blockTag: String = "pending"
    ): Result<BigInteger> {
        val clean = address.trim()
        val call = callNetworkFailover(
            network.fallbackRpcUrls,
            "eth_getTransactionCount",
            JSONArray().put(clean).put(blockTag)
        )
        val hex = call.jsonResult?.optString("result").orEmpty()
        val nonce = hex.removePrefix("0x").toBigIntegerOrNull(16)
            ?: return Result.failure(IllegalStateException(call.missReason ?: "eth_getTransactionCount unavailable"))
        return Result.success(nonce)
    }

    /**
     * Simulates a transaction live against Base Mainnet using eth_chainId, eth_call,
     * eth_estimateGas, and eth_gasPrice. Never modifies on-chain state.
     */
    suspend fun simulateTransactionOnNetwork(
        network: BaseNetworkEnvironment,
        fromAddress: String?,
        toAddress: String,
        valueWei: BigInteger,
        dataHex: String
    ): Result<MainnetTxSimulationSnapshot> {
        val chainCall = fetchChainIdOnNetwork(network)
        val observedChainId = chainCall.getOrNull()?.first
        val chainEndpoint = chainCall.getOrNull()?.second
        if (observedChainId != null && observedChainId != network.chainId) {
            return Result.failure(
                IllegalStateException("RPC chain mismatch: expected ${network.chainId}, got $observedChainId ($chainEndpoint)")
            )
        }
        val txObj = JSONObject().apply {
            fromAddress?.trim()?.takeIf { it.startsWith("0x") && it.length == 42 }?.let { put("from", it) }
            put("to", toAddress.trim())
            if (valueWei > BigInteger.ZERO) {
                put("value", "0x${valueWei.toString(16)}")
            }
            val cleanData = dataHex.trim()
            if (cleanData.isNotEmpty() && cleanData != "0x") {
                put("data", if (cleanData.startsWith("0x")) cleanData else "0x$cleanData")
            }
        }
        val ethCall = callNetworkFailover(network.fallbackRpcUrls, "eth_call", JSONArray().put(txObj).put("latest"))
        val callError = ethCall.jsonResult?.optJSONObject("error")?.optString("message")
            ?: ethCall.missReason
        val callResultHex = ethCall.jsonResult?.optString("result").orEmpty()

        val gasCall = callNetworkFailover(network.fallbackRpcUrls, "eth_estimateGas", JSONArray().put(txObj))
        val gasError = gasCall.jsonResult?.optJSONObject("error")?.optString("message")
            ?: gasCall.missReason
        val estimatedGas = gasCall.jsonResult?.optString("result").orEmpty()
            .removePrefix("0x").toLongOrNull(16)

        val priceCall = callNetworkFailover(network.fallbackRpcUrls, "eth_gasPrice", JSONArray())
        val gasPriceWei = priceCall.jsonResult?.optString("result").orEmpty()
            .removePrefix("0x").toBigIntegerOrNull(16) ?: BigInteger.valueOf(10_000_000L)

        val succeeded = callError.isNullOrBlank() && gasError.isNullOrBlank() && estimatedGas != null
        val feeWei = if (estimatedGas != null) BigInteger.valueOf(estimatedGas).multiply(gasPriceWei) else BigInteger.ZERO
        val feeEth = BigDecimal(feeWei).divide(BigDecimal.TEN.pow(18), 9, RoundingMode.HALF_UP)

        return Result.success(
            MainnetTxSimulationSnapshot(
                succeeded = succeeded,
                chainId = observedChainId ?: network.chainId,
                endpointUsed = ethCall.endpointUrl.ifBlank { chainEndpoint.orEmpty() },
                returnDataHex = callResultHex.ifBlank { "0x" },
                estimatedGasUnits = estimatedGas ?: 0L,
                gasPriceWei = gasPriceWei,
                estimatedFeeEth = feeEth,
                failureReason = listOfNotNull(callError?.takeIf { it.isNotBlank() }, gasError?.takeIf { it.isNotBlank() })
                    .distinct()
                    .joinToString(" | ")
                    .ifBlank { null }
            )
        )
    }

    /**
     * Broadcasts an already-signed EIP-155 raw transaction hex via eth_sendRawTransaction.
     */
    suspend fun broadcastRawTransactionOnNetwork(
        network: BaseNetworkEnvironment,
        signedRawTxHex: String
    ): Result<Pair<String, String>> {
        val clean = signedRawTxHex.trim()
        if (!clean.startsWith("0x") || clean.length < 20) {
            return Result.failure(IllegalArgumentException("Signed raw transaction must be valid 0x-prefixed RLP hex."))
        }
        val call = callNetworkFailover(network.fallbackRpcUrls, "eth_sendRawTransaction", JSONArray().put(clean))
        val rpcErr = call.jsonResult?.optJSONObject("error")?.optString("message")
        val txHash = call.jsonResult?.optString("result").orEmpty()
        if (!rpcErr.isNullOrBlank() || !txHash.startsWith("0x") || txHash.length != 66) {
            return Result.failure(
                IllegalStateException(rpcErr ?: call.missReason ?: "eth_sendRawTransaction rejected by ${network.networkName}")
            )
        }
        return Result.success(txHash to call.endpointUrl)
    }
}

data class MainnetTxSimulationSnapshot(
    val succeeded: Boolean,
    val chainId: Long,
    val endpointUsed: String,
    val returnDataHex: String,
    val estimatedGasUnits: Long,
    val gasPriceWei: BigInteger,
    val estimatedFeeEth: BigDecimal,
    val failureReason: String? = null
)
