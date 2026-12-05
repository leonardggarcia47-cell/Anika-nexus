package com.example.domain

import com.example.data.local.TrackedTransactionEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class BaseExecuteLedgerEntry(
    val requestId: String,
    val timestamp: String,
    val chainId: Long = AnikaConstants.BASE_CHAIN_ID,
    val walletAddress: String,
    val actionType: String,
    val toAddress: String,
    val valueWei: String = "0",
    val txHash: String? = null,
    val status: String = "submitted"
) {
    fun toOrderedMap(): Map<String, Any?> = linkedMapOf(
        "requestId" to requestId,
        "timestamp" to timestamp,
        "chainId" to chainId,
        "walletAddress" to walletAddress,
        "actionType" to actionType,
        "toAddress" to toAddress,
        "valueWei" to valueWei,
        "txHash" to txHash,
        "status" to status
    )
}

data class BaseExecuteToolResponse(
    val ok: Boolean,
    val ledgerEntry: BaseExecuteLedgerEntry,
    val ledgerModuleJs: String,
    val responseJson: String
)

/**
 * Single-pass normalizer and module formatter for `base_execute_to_ledger`
 * matching `chain/ledger-handler.js` on Base (chainId: 8453).
 * Uses zero spend caps and zero timer/polling loops.
 */
object BaseExecuteToLedgerHandler {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val mapType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        Any::class.java
    )

    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType).serializeNulls()
    private val prettyMapAdapter = moshi.adapter<Map<String, Any?>>(mapType).serializeNulls().indent("  ")

    private fun currentIsoTimestamp(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }

    private fun readNonBlankString(map: Map<String, Any?>, key: String): String? {
        val raw = map[key] ?: return null
        val str = raw.toString().trim()
        return str.ifEmpty { null }
    }

    fun normalizeExecutionResult(rawMap: Map<String, Any?>): BaseExecuteLedgerEntry {
        val requestId = readNonBlankString(rawMap, "requestId")
        val walletAddress = readNonBlankString(rawMap, "walletAddress")
        val actionType = readNonBlankString(rawMap, "actionType")
        val toAddress = readNonBlankString(rawMap, "toAddress")

        if (requestId == null || walletAddress == null || toAddress == null || actionType == null) {
            throw IllegalArgumentException(
                "Missing required fields in base_execute_to_ledger output (requestId, walletAddress, toAddress, actionType)."
            )
        }

        val timestamp = readNonBlankString(rawMap, "timestamp") ?: currentIsoTimestamp()
        val chainId = when (val c = rawMap["chainId"]) {
            is Number -> c.toLong()
            is String -> c.trim().toLongOrNull() ?: AnikaConstants.BASE_CHAIN_ID
            else -> AnikaConstants.BASE_CHAIN_ID
        }
        val valueWei = readNonBlankString(rawMap, "valueWei") ?: "0"
        val txHash = readNonBlankString(rawMap, "txHash")
        val status = readNonBlankString(rawMap, "status") ?: "submitted"

        return BaseExecuteLedgerEntry(
            requestId = requestId,
            timestamp = timestamp,
            chainId = chainId,
            walletAddress = walletAddress,
            actionType = actionType,
            toAddress = toAddress,
            valueWei = valueWei,
            txHash = txHash,
            status = status
        )
    }

    fun handleBaseExecuteToolResponse(
        toolOutputJson: String,
        existingEntries: List<BaseExecuteLedgerEntry> = emptyList()
    ): Result<BaseExecuteToolResponse> {
        return runCatching {
            val trimmed = toolOutputJson.trim()
            if (trimmed.isEmpty()) {
                throw IllegalArgumentException("Invalid base_execute_to_ledger output: expected a JSON object.")
            }
            val parsed = mapAdapter.fromJson(trimmed)
                ?: throw IllegalArgumentException("Invalid base_execute_to_ledger output: expected an object.")
            val entry = normalizeExecutionResult(parsed)
            val updatedEntries = listOf(entry) + existingEntries
            val moduleJs = renderChainLedgerJs(updatedEntries)
            val responseJson = prettyMapAdapter.toJson(
                linkedMapOf(
                    "ok" to true,
                    "ledgerEntry" to entry.toOrderedMap()
                )
            )

            BaseExecuteToolResponse(
                ok = true,
                ledgerEntry = entry,
                ledgerModuleJs = moduleJs,
                responseJson = responseJson
            )
        }
    }

    fun renderChainLedgerJs(entries: List<BaseExecuteLedgerEntry>): String {
        val sb = StringBuilder()
        sb.append("// Auto-appended execution ledger for Base (chainId 8453)\n")
        sb.append("export const ledgerEntries = [\n")
        for (entry in entries) {
            sb.append("  ").append(mapAdapter.toJson(entry.toOrderedMap())).append(",\n")
        }
        sb.append("];\n")
        return sb.toString()
    }

    fun toTrackedTransactionEntity(entry: BaseExecuteLedgerEntry): TrackedTransactionEntity {
        val normalizedTxHash = entry.txHash?.takeIf { TxHashValidator.isValidBaseTxHash(it) }
            ?: entry.txHash
            ?: AnikaConstants.HASH_MISSING_SENTINEL
        val normalizedStatus = when (entry.status.lowercase(Locale.US)) {
            "confirmed", "success" -> "CONFIRMED"
            "reverted", "failed" -> "REVERTED"
            else -> entry.status.uppercase(Locale.US)
        }
        return TrackedTransactionEntity(
            txHash = normalizedTxHash,
            coinbaseTxId = entry.requestId,
            chainId = entry.chainId,
            targetAddress = entry.toAddress,
            assetId = null,
            note = "[${entry.actionType}] wallet=${entry.walletAddress} valueWei=${entry.valueWei} (single-pass)",
            status = normalizedStatus,
            receiptBlock = null
        )
    }

    fun sampleToolOutputJson(walletAddress: String = AnikaConstants.FOUNDER_WALLET_ADDRESS): String {
        return prettyMapAdapter.toJson(
            linkedMapOf(
                "requestId" to "req-base-${System.currentTimeMillis() % 100000}",
                "chainId" to AnikaConstants.BASE_CHAIN_ID,
                "walletAddress" to walletAddress,
                "actionType" to "PROTOCOL_BROADCAST",
                "toAddress" to AnikaConstants.GARCIA_CONTRACT_ADDRESS,
                "valueWei" to "0",
                "txHash" to AnikaConstants.PROTOCOL_REF_TX_HASH,
                "status" to "submitted"
            )
        )
    }
}
