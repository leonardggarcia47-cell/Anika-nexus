package com.example.domain

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.security.MessageDigest
import java.util.Locale

data class ParsedDAppTxRequest(
    val toAddress: String,
    val valueWei: BigInteger,
    val valueEth: BigDecimal,
    val calldataHex: String,
    val summary: String
)

data class ContractUpgradeTimelock(
    val operationId: String,
    val contractName: String,
    val targetAddress: String,
    val description: String,
    val queuedAtMillis: Long,
    val executableAtMillis: Long,
    val executed: Boolean = false
)

enum class MuseDevTaskStatus(val label: String) {
    OPEN("OPEN"),
    IN_PROGRESS("IN PROGRESS"),
    AWAITING_APPROVAL("AWAITING APPROVAL"),
    DONE("DONE")
}

data class MuseDevTask(
    val taskId: String,
    val title: String,
    val category: String,
    val requiresFounderApproval: Boolean,
    val status: MuseDevTaskStatus = if (requiresFounderApproval) MuseDevTaskStatus.AWAITING_APPROVAL else MuseDevTaskStatus.OPEN,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * Real EIP-1193 dApp transaction payload parser, Foundry/BaseScan verification command builder,
 * 24-hour smart contract upgrade timelock helper, and Meta Muse development task tracker.
 */
object DAppTransactionAndContractTools {

    const val TIMELOCK_DELAY_MILLIS: Long = 24L * 60L * 60L * 1000L
    private const val MAX_CALLDATA_CHARS = 8194 // 0x + 4096 bytes
    private val WEI_PER_ETH = BigDecimal("1000000000000000000")
    private val HEX_QUANTITY_REGEX = Regex("^0x[0-9a-fA-F]{1,64}$")
    private val HEX_DATA_REGEX = Regex("^0x([0-9a-fA-F]{2})*$")
    private val moshi: Moshi = Moshi.Builder().build()

    /**
     * Parses raw EIP-1193 `eth_sendTransaction` params JSON (`[{"to":"0x...","value":"0x...","data":"0x..."}]`)
     * into a validated Base Mainnet transaction input ready for the 10-step simulation pipeline.
     * Rejects invalid addresses, malformed hex values, oversized calldata, and negative values.
     */
    fun parseEthSendTransactionParams(paramsJson: String): Result<ParsedDAppTxRequest> {
        val trimmed = paramsJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Empty eth_sendTransaction parameters."))
        }
        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val listType = Types.newParameterizedType(List::class.java, mapType)
        val list = runCatching { moshi.adapter<List<Map<String, Any?>>>(listType).fromJson(trimmed) }.getOrNull()
        val txObj = list?.firstOrNull()
            ?: runCatching { moshi.adapter<Map<String, Any?>>(mapType).fromJson(trimmed) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Malformed JSON in eth_sendTransaction params."))

        val toRaw = txObj["to"]?.toString()?.trim().orEmpty()
        if (!AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(toRaw)) {
            return Result.failure(IllegalArgumentException("Invalid or missing 'to' EVM address: '$toRaw'."))
        }

        val valueRaw = txObj["value"]?.toString()?.trim().orEmpty()
        val valueWei = when {
            valueRaw.isEmpty() || valueRaw.equals("0x0", ignoreCase = true) || valueRaw == "0" -> BigInteger.ZERO
            HEX_QUANTITY_REGEX.matches(valueRaw) -> BigInteger(valueRaw.removePrefix("0x"), 16)
            valueRaw.all { it.isDigit() } && valueRaw.length <= 30 -> BigInteger(valueRaw, 10)
            else -> return Result.failure(IllegalArgumentException("Invalid transaction 'value' field: '$valueRaw'."))
        }
        if (valueWei < BigInteger.ZERO) {
            return Result.failure(IllegalArgumentException("Transaction value cannot be negative."))
        }

        val dataRaw = (txObj["data"] ?: txObj["input"])?.toString()?.trim().orEmpty().ifBlank { "0x" }
        val normalizedData = if (dataRaw == "0x") "0x" else dataRaw
        if (normalizedData.length > MAX_CALLDATA_CHARS) {
            return Result.failure(IllegalArgumentException("Calldata exceeds safe browser bridge limit (4096 bytes)."))
        }
        if (normalizedData != "0x" && !HEX_DATA_REGEX.matches(normalizedData)) {
            return Result.failure(IllegalArgumentException("Malformed hex calldata in dApp request."))
        }

        val valueEth = BigDecimal(valueWei).divide(WEI_PER_ETH, 8, RoundingMode.HALF_UP).stripTrailingZeros()
        val safeEth = if (valueEth.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else valueEth
        val byteLen = (normalizedData.removePrefix("0x").length) / 2
        val summary = "to=${toRaw.take(10)}…${toRaw.takeLast(4)} · ${safeEth.toPlainString()} ETH · $byteLen bytes data"

        return Result.success(
            ParsedDAppTxRequest(
                toAddress = toRaw,
                valueWei = valueWei,
                valueEth = safeEth,
                calldataHex = normalizedData,
                summary = summary
            )
        )
    }

    /**
     * Generates hardware-wallet / encrypted-keystore Foundry deployment and BaseScan verification
     * commands for a staged Base Mainnet (Chain ID 8453) contract manifest.
     * NEVER outputs raw `--private-key` flags.
     */
    fun buildFoundryCommands(manifest: ContractDeploymentManifest): String {
        val contractPath = when (manifest.contractName) {
            "AnikaIPLiquidatorConnector" -> "AnikaIPLiquidatorConnector.sol:AnikaIPLiquidatorConnector"
            "AnikaTreasuryPolicyVault",
            "AnikaRoyaltySplitter",
            "AnikaIpTokenERC20" -> "contracts/AnikaSmartContractTemplates.sol:${manifest.contractName}"
            else -> "contracts/${manifest.contractName}.sol:${manifest.contractName}"
        }
        val cleanTarget = manifest.deployedAddress?.takeIf { AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(it) }
            ?: "<DEPLOYED_0X_ADDRESS>"
        return buildString {
            appendLine("# 1. Compile & run Foundry tests (Solidity 0.8.23 · Base 8453)")
            appendLine("forge test -vv")
            appendLine("# 2. Simulate & deploy using encrypted keystore or hardware wallet (no raw private key)")
            appendLine("forge create $contractPath --chain ${manifest.chainId} --rpc-url \$BASE_MAINNET_RPC_URL --account anika-founder --verify --etherscan-api-key \$BASESCAN_API_KEY")
            appendLine("# 3. Manual BaseScan source verification (manifest ${manifest.manifestId})")
            append("forge verify-contract $cleanTarget $contractPath --chain-id ${manifest.chainId} --compiler-version v0.8.23 --etherscan-api-key \$BASESCAN_API_KEY")
        }
    }

    fun queueContractUpgrade(
        contractName: String,
        targetAddress: String,
        description: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<ContractUpgradeTimelock> {
        if (!AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(targetAddress)) {
            return Result.failure(IllegalArgumentException("Invalid contract target EVM address."))
        }
        val cleanDesc = description.trim()
        if (cleanDesc.isEmpty()) {
            return Result.failure(IllegalArgumentException("Upgrade rationale description is required."))
        }
        val opHash = sha256Hex("$contractName|$targetAddress|$cleanDesc|$nowMillis").take(12)
        return Result.success(
            ContractUpgradeTimelock(
                operationId = "TL-${opHash.removePrefix("0x").uppercase(Locale.US)}",
                contractName = contractName.trim(),
                targetAddress = targetAddress.trim(),
                description = cleanDesc,
                queuedAtMillis = nowMillis,
                executableAtMillis = nowMillis + TIMELOCK_DELAY_MILLIS,
                executed = false
            )
        )
    }

    fun canExecuteUpgrade(timelock: ContractUpgradeTimelock, founderApproved: Boolean, nowMillis: Long): Boolean =
        !timelock.executed && founderApproved && nowMillis >= timelock.executableAtMillis

    fun defaultDevTasks(): List<MuseDevTask> = listOf(
        MuseDevTask("TASK-01", "Verify AnikaIPCatalog ownership & sync Base 8453 block", "Mainnet", false, MuseDevTaskStatus.OPEN, 1L),
        MuseDevTask("TASK-02", "Import full 1,000-track Garcia Sounds / Suno catalog CSV", "IP Registry", true, MuseDevTaskStatus.AWAITING_APPROVAL, 2L),
        MuseDevTask("TASK-03", "Attach ownership deeds in Nexus Drive for missing assets", "Nexus Drive", false, MuseDevTaskStatus.OPEN, 3L),
        MuseDevTask("TASK-04", "Deploy AnikaIPLiquidatorConnector.sol via Foundry (8453)", "Contracts", true, MuseDevTaskStatus.AWAITING_APPROVAL, 4L)
    )

    private fun sha256Hex(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "0x" + bytes.joinToString("") { "%02x".format(it) }
    }
}
