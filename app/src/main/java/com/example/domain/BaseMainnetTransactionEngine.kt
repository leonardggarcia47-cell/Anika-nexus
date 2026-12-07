package com.example.domain

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.security.MessageDigest
import java.util.Locale

enum class TxPipelineStage(val stepNumber: Int, val label: String) {
    BUILD(1, "Build Transaction"),
    VALIDATE(2, "Validate Recipient & Params"),
    SIMULATE(3, "Simulate on Base Mainnet"),
    POLICY_CHECK(4, "Verify 0.05 / 0.10 ETH Policy"),
    USER_AUTH(5, "Explicit User Authorization"),
    WALLET_SIGN(6, "Wallet Signature (EIP-155)"),
    BROADCAST(7, "Broadcast to Base Mainnet"),
    FETCH_RECEIPT(8, "Fetch Mainnet Receipt"),
    VERIFY_RECEIPT(9, "Verify Status & Block"),
    RECORD_LEDGER(10, "Record Permanent Ledger")
}

enum class TxStageOutcome(val label: String) {
    NOT_STARTED("PENDING"),
    IN_PROGRESS("RUNNING"),
    PASSED("PASSED"),
    AWAITING_AUTH("AWAITING AUTH"),
    BLOCKED_POLICY("BLOCKED"),
    PENDING_RECEIPT("PENDING RECEIPT"),
    CONFIRMED("CONFIRMED"),
    REVERTED("REVERTED"),
    FAILED("FAILED")
}

data class TxStageRecord(
    val stage: TxPipelineStage,
    val outcome: TxStageOutcome = TxStageOutcome.NOT_STARTED,
    val detail: String = ""
)

data class EthSpendLogEntry(
    val txHash: String,
    val valueEth: BigDecimal,
    val timestampMillis: Long,
    val status: String // PENDING, CONFIRMED, REVERTED
)

data class TxPolicyVerdict(
    val allowed: Boolean,
    val valueEth: BigDecimal,
    val perTxLimitEth: BigDecimal,
    val rolling24hSpentEth: BigDecimal,
    val projected24hTotalEth: BigDecimal,
    val dailyLimitEth: BigDecimal,
    val remainingDailyEth: BigDecimal,
    val reason: String
)

data class ReceiptVerificationInput(
    val txHash: String,
    val statusHex: String?, // "0x1" success, "0x0" revert, null pending/missing
    val blockNumber: Long?,
    val gasUsed: Long?,
    val endpointUsed: String = ""
)

data class MainnetTxPipelineState(
    val draftId: String = "",
    val chainId: Long = BaseMainnetTransactionEngine.REQUIRED_CHAIN_ID,
    val fromAddress: String = AnikaConstants.FOUNDER_WALLET_ADDRESS,
    val toAddress: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
    val valueEth: BigDecimal = BigDecimal.ZERO,
    val valueWei: BigInteger = BigInteger.ZERO,
    val calldataHex: String = "0x",
    val note: String = "",
    val nonce: BigInteger? = null,
    val estimatedGasUnits: Long = 0L,
    val gasPriceWei: BigInteger = BigInteger.ZERO,
    val estimatedFeeEth: BigDecimal = BigDecimal.ZERO,
    val simulationReturnHex: String? = null,
    val simulationEndpoint: String? = null,
    val policyVerdict: TxPolicyVerdict? = null,
    val authorizationPrompt: String? = null,
    val userAuthorized: Boolean = false,
    val authorizedAtMillis: Long? = null,
    val signedRawTxHashPreview: String? = null, // SHA-256 preview ONLY; never stores private key
    val eip681ExternalUri: String? = null,
    val broadcastTxHash: String? = null,
    val broadcastEndpoint: String? = null,
    val receiptBlockNumber: Long? = null,
    val receiptGasUsed: Long? = null,
    val finalStatus: TxStageOutcome = TxStageOutcome.NOT_STARTED,
    val ledgerRecorded: Boolean = false,
    val stages: List<TxStageRecord> = BaseMainnetTransactionEngine.initialStages()
)

data class MuseAuditTrailEntry(
    val sequence: Int,
    val timestampMillis: Long,
    val action: String,
    val classification: String, // DEPLOYED, IMPLEMENTED, SIMULATED, PENDING, CONFIRMED, BLOCKED
    val summary: String,
    val previousHash: String,
    val entryHash: String
)

/**
 * Controlled 10-step Base Mainnet (Chain ID 8453) Transaction Execution Engine.
 *
 * Enforces:
 * - Per-transaction limit: 0.05 ETH
 * - Rolling 24-hour daily limit: 0.10 ETH
 * - Explicit user authorization before signing/broadcast (no autonomous execution)
 * - Hard invariant: transactions are NEVER marked CONFIRMED without an actual Base Mainnet receipt
 *   containing status == 0x1, valid 66-char 0x tx hash, and blockNumber > 0.
 */
object BaseMainnetTransactionEngine {
    const val REQUIRED_CHAIN_ID = 8453L
    val MAX_PER_TX_ETH: BigDecimal = BigDecimal("0.05")
    val MAX_DAILY_ETH: BigDecimal = BigDecimal("0.10")
    private val WEI_PER_ETH: BigDecimal = BigDecimal("1000000000000000000")
    private const val DAY_MILLIS = 86_400_000L
    private val EVM_ADDR_REGEX = Regex("^0x[0-9a-fA-F]{40}$")
    private val HEX_DATA_REGEX = Regex("^0x([0-9a-fA-F]{2})*$")

    fun initialStages(): List<TxStageRecord> =
        TxPipelineStage.entries.map { TxStageRecord(stage = it) }

    fun ethToWei(eth: BigDecimal): BigInteger {
        if (eth <= BigDecimal.ZERO) return BigInteger.ZERO
        return eth.multiply(WEI_PER_ETH).setScale(0, RoundingMode.DOWN).toBigInteger()
    }

    fun computeRolling24hSpendEth(
        spendHistory: List<EthSpendLogEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): BigDecimal {
        val cutoff = nowMillis - DAY_MILLIS
        return spendHistory
            .filter {
                it.timestampMillis >= cutoff &&
                    !it.status.equals("REVERTED", ignoreCase = true) &&
                    !it.status.equals("FAILED", ignoreCase = true)
            }
            .fold(BigDecimal.ZERO) { acc, entry -> acc.add(entry.valueEth.max(BigDecimal.ZERO)) }
    }

    fun evaluatePolicy(
        valueEth: BigDecimal,
        spendHistory: List<EthSpendLogEntry>,
        chainId: Long = REQUIRED_CHAIN_ID,
        nowMillis: Long = System.currentTimeMillis()
    ): TxPolicyVerdict {
        val cleanVal = valueEth.setScale(6, RoundingMode.HALF_UP)
        val spent24h = computeRolling24hSpendEth(spendHistory, nowMillis)
        val projected = spent24h.add(valueEth.max(BigDecimal.ZERO))
        val remaining = MAX_DAILY_ETH.subtract(spent24h).max(BigDecimal.ZERO)

        val (allowed, reason) = when {
            chainId != REQUIRED_CHAIN_ID ->
                false to "Network policy requires Base Mainnet (Chain ID $REQUIRED_CHAIN_ID); got $chainId."
            valueEth < BigDecimal.ZERO ->
                false to "Transaction value cannot be negative."
            valueEth > MAX_PER_TX_ETH ->
                false to "Blocked: ${cleanVal.stripTrailingZeros().toPlainString()} ETH exceeds per-transaction limit of $MAX_PER_TX_ETH ETH."
            projected > MAX_DAILY_ETH ->
                false to "Blocked: rolling 24h spend would reach ${projected.stripTrailingZeros().toPlainString()} ETH (daily cap: $MAX_DAILY_ETH ETH, remaining: ${remaining.stripTrailingZeros().toPlainString()} ETH)."
            else ->
                true to "Policy PASS: ${cleanVal.stripTrailingZeros().toPlainString()} ETH <= $MAX_PER_TX_ETH ETH/tx and ${projected.stripTrailingZeros().toPlainString()} <= $MAX_DAILY_ETH ETH/24h."
        }
        return TxPolicyVerdict(
            allowed = allowed,
            valueEth = valueEth,
            perTxLimitEth = MAX_PER_TX_ETH,
            rolling24hSpentEth = spent24h,
            projected24hTotalEth = projected,
            dailyLimitEth = MAX_DAILY_ETH,
            remainingDailyEth = remaining,
            reason = reason
        )
    }

    /**
     * Executes Step 1 (Build) & Step 2 (Validate) + Step 4 preview (Policy Check).
     */
    fun buildAndValidateDraft(
        fromAddress: String,
        toAddress: String,
        valueEthRaw: String,
        calldataHexRaw: String,
        note: String,
        spendHistory: List<EthSpendLogEntry>,
        chainId: Long = REQUIRED_CHAIN_ID,
        nowMillis: Long = System.currentTimeMillis()
    ): MainnetTxPipelineState {
        val cleanFrom = fromAddress.trim()
        val cleanTo = toAddress.trim()
        val cleanData = calldataHexRaw.trim().let {
            when {
                it.isEmpty() -> "0x"
                it.startsWith("0x", ignoreCase = true) -> "0x" + it.drop(2).lowercase(Locale.US)
                else -> "0x" + it.lowercase(Locale.US)
            }
        }
        val parsedEth = valueEthRaw.trim().ifBlank { "0" }.toBigDecimalOrNull()
        val draftId = "TX-${nowMillis % 1_000_000}"

        val base = MainnetTxPipelineState(
            draftId = draftId,
            chainId = chainId,
            fromAddress = cleanFrom,
            toAddress = cleanTo,
            valueEth = parsedEth ?: BigDecimal.ZERO,
            valueWei = if (parsedEth != null && parsedEth >= BigDecimal.ZERO) ethToWei(parsedEth) else BigInteger.ZERO,
            calldataHex = cleanData,
            note = note.trim()
        ).withStage(TxPipelineStage.BUILD, TxStageOutcome.PASSED, "Draft $draftId targeting chain $chainId")

        val validationErrors = mutableListOf<String>()
        if (chainId != REQUIRED_CHAIN_ID) validationErrors.add("Chain ID must be $REQUIRED_CHAIN_ID (Base Mainnet).")
        if (!EVM_ADDR_REGEX.matches(cleanFrom)) validationErrors.add("Invalid sender address.")
        if (!EVM_ADDR_REGEX.matches(cleanTo)) validationErrors.add("Invalid recipient/contract address.")
        if (cleanTo.equals("0x0000000000000000000000000000000000000000", ignoreCase = true)) {
            validationErrors.add("Burn zero-address recipient blocked.")
        }
        if (parsedEth == null || parsedEth < BigDecimal.ZERO) validationErrors.add("Invalid ETH amount.")
        if (!HEX_DATA_REGEX.matches(cleanData)) validationErrors.add("Calldata must be even-length 0x hex.")

        if (validationErrors.isNotEmpty()) {
            return base
                .withStage(TxPipelineStage.VALIDATE, TxStageOutcome.FAILED, validationErrors.joinToString(" "))
                .copy(finalStatus = TxStageOutcome.FAILED)
        }

        val safeEth = parsedEth!!
        val valueWei = ethToWei(safeEth)
        val verdict = evaluatePolicy(safeEth, spendHistory, chainId, nowMillis)
        val eip681 = AnikaIpLiquidatorConnectorEngine.buildEip681Uri(cleanTo, cleanData, valueWei, chainId)

        return base
            .withStage(
                TxPipelineStage.VALIDATE,
                TxStageOutcome.PASSED,
                "To ${cleanTo.take(10)}…${cleanTo.takeLast(4)} · ${safeEth.stripTrailingZeros().toPlainString()} ETH · ${(cleanData.length - 2) / 2}B data"
            )
            .withStage(
                TxPipelineStage.POLICY_CHECK,
                if (verdict.allowed) TxStageOutcome.PASSED else TxStageOutcome.BLOCKED_POLICY,
                verdict.reason
            )
            .copy(
                policyVerdict = verdict,
                eip681ExternalUri = eip681,
                authorizationPrompt = buildAuthorizationSummary(cleanFrom, cleanTo, safeEth, cleanData, verdict, estimatedGasUnits = 0L),
                finalStatus = if (verdict.allowed) TxStageOutcome.NOT_STARTED else TxStageOutcome.BLOCKED_POLICY
            )
    }

    fun applySimulationResult(
        state: MainnetTxPipelineState,
        succeeded: Boolean,
        endpointUsed: String,
        returnDataHex: String,
        estimatedGasUnits: Long,
        gasPriceWei: BigInteger,
        estimatedFeeEth: BigDecimal,
        failureReason: String?
    ): MainnetTxPipelineState {
        val policyOk = state.policyVerdict?.allowed == true
        val simStageOutcome = if (succeeded) TxStageOutcome.PASSED else TxStageOutcome.FAILED
        val simDetail = if (succeeded) {
            "Gas: $estimatedGasUnits · Est fee: ${estimatedFeeEth.toPlainString()} ETH · via $endpointUsed"
        } else {
            failureReason ?: "Simulation reverted or RPC unreachable"
        }
        val authOutcome = when {
            !policyOk -> TxStageOutcome.BLOCKED_POLICY
            succeeded -> TxStageOutcome.AWAITING_AUTH
            else -> TxStageOutcome.NOT_STARTED
        }
        return state
            .withStage(TxPipelineStage.SIMULATE, simStageOutcome, simDetail)
            .withStage(
                TxPipelineStage.USER_AUTH,
                authOutcome,
                if (succeeded && policyOk) "Review details & explicitly approve before signing." else "Blocked until simulation and policy pass."
            )
            .copy(
                estimatedGasUnits = estimatedGasUnits,
                gasPriceWei = gasPriceWei,
                estimatedFeeEth = estimatedFeeEth,
                simulationReturnHex = returnDataHex,
                simulationEndpoint = endpointUsed,
                userAuthorized = false,
                authorizedAtMillis = null,
                authorizationPrompt = state.policyVerdict?.let {
                    buildAuthorizationSummary(state.fromAddress, state.toAddress, state.valueEth, state.calldataHex, it, estimatedGasUnits)
                },
                finalStatus = if (!policyOk) TxStageOutcome.BLOCKED_POLICY else if (succeeded) TxStageOutcome.AWAITING_AUTH else TxStageOutcome.FAILED
            )
    }

    fun grantExplicitUserAuthorization(
        state: MainnetTxPipelineState,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<MainnetTxPipelineState> {
        val policy = state.policyVerdict
            ?: return Result.failure(IllegalStateException("Run validation & policy check before authorizing."))
        if (!policy.allowed) {
            return Result.failure(SecurityException(policy.reason))
        }
        val simStage = state.stages.first { it.stage == TxPipelineStage.SIMULATE }
        if (simStage.outcome != TxStageOutcome.PASSED) {
            return Result.failure(IllegalStateException("Simulate against Base Mainnet first before authorizing execution."))
        }
        return Result.success(
            state
                .withStage(TxPipelineStage.USER_AUTH, TxStageOutcome.PASSED, "Explicitly authorized by operator at epoch $nowMillis.")
                .copy(userAuthorized = true, authorizedAtMillis = nowMillis)
        )
    }

    fun recordSignedTransaction(
        state: MainnetTxPipelineState,
        nonce: BigInteger,
        signedRawTxHex: String
    ): Result<MainnetTxPipelineState> {
        if (!state.userAuthorized) {
            return Result.failure(SecurityException("Cannot sign: explicit user authorization has not been granted."))
        }
        val policy = state.policyVerdict
        if (policy == null || !policy.allowed) {
            return Result.failure(SecurityException("Cannot sign: transaction policy check failed."))
        }
        val previewHash = sha256Hex(signedRawTxHex).take(18) + "…"
        return Result.success(
            state
                .withStage(TxPipelineStage.WALLET_SIGN, TxStageOutcome.PASSED, "EIP-155 signed (chain 8453, nonce $nonce, digest $previewHash)")
                .copy(nonce = nonce, signedRawTxHashPreview = previewHash)
        )
    }

    fun recordBroadcastSubmitted(
        state: MainnetTxPipelineState,
        txHash: String,
        endpointUsed: String
    ): Result<MainnetTxPipelineState> {
        val validHash = TxHashValidator.validateForVerification(txHash).getOrElse {
            return Result.failure(it)
        }
        return Result.success(
            state
                .withStage(TxPipelineStage.BROADCAST, TxStageOutcome.PASSED, "Broadcast tx $validHash via $endpointUsed")
                .withStage(TxPipelineStage.FETCH_RECEIPT, TxStageOutcome.PENDING_RECEIPT, "Awaiting actual Base Mainnet receipt (never assumed confirmed).")
                .copy(
                    broadcastTxHash = validHash,
                    broadcastEndpoint = endpointUsed,
                    finalStatus = TxStageOutcome.PENDING_RECEIPT
                )
        )
    }

    /**
     * Hard receipt invariant:
     * ONLY marks CONFIRMED when statusHex == "0x1", txHash is 66-char 0x hex, and blockNumber > 0.
     * Reverts on "0x0". Remains PENDING_RECEIPT if receipt is missing or incomplete.
     */
    fun applyReceipt(
        state: MainnetTxPipelineState,
        receipt: ReceiptVerificationInput?
    ): MainnetTxPipelineState {
        if (receipt == null) {
            return state
                .withStage(TxPipelineStage.FETCH_RECEIPT, TxStageOutcome.PENDING_RECEIPT, "Receipt not yet mined on Base Mainnet.")
                .withStage(TxPipelineStage.VERIFY_RECEIPT, TxStageOutcome.PENDING_RECEIPT, "Not confirmed until real receipt arrives.")
                .copy(finalStatus = TxStageOutcome.PENDING_RECEIPT)
        }
        val validHash = TxHashValidator.isValidBaseTxHash(receipt.txHash)
        val statusLower = receipt.statusHex?.trim()?.lowercase(Locale.US)
        val block = receipt.blockNumber

        if (!validHash || block == null || block <= 0L) {
            return state
                .withStage(TxPipelineStage.FETCH_RECEIPT, TxStageOutcome.PENDING_RECEIPT, "Incomplete receipt data (block=$block).")
                .withStage(TxPipelineStage.VERIFY_RECEIPT, TxStageOutcome.PENDING_RECEIPT, "Cannot confirm without valid tx hash and mined block number.")
                .copy(finalStatus = TxStageOutcome.PENDING_RECEIPT)
        }

        return when (statusLower) {
            "0x1" -> state
                .withStage(TxPipelineStage.FETCH_RECEIPT, TxStageOutcome.PASSED, "Receipt fetched via ${receipt.endpointUsed.ifBlank { "Base Mainnet RPC" }}.")
                .withStage(TxPipelineStage.VERIFY_RECEIPT, TxStageOutcome.CONFIRMED, "CONFIRMED in Base block #$block (status 0x1, gasUsed=${receipt.gasUsed ?: 0L}).")
                .copy(
                    broadcastTxHash = receipt.txHash.trim(),
                    receiptBlockNumber = block,
                    receiptGasUsed = receipt.gasUsed,
                    finalStatus = TxStageOutcome.CONFIRMED
                )
            "0x0" -> state
                .withStage(TxPipelineStage.FETCH_RECEIPT, TxStageOutcome.PASSED, "Receipt fetched via ${receipt.endpointUsed.ifBlank { "Base Mainnet RPC" }}.")
                .withStage(TxPipelineStage.VERIFY_RECEIPT, TxStageOutcome.REVERTED, "REVERTED on-chain in Base block #$block (status 0x0).")
                .copy(
                    broadcastTxHash = receipt.txHash.trim(),
                    receiptBlockNumber = block,
                    receiptGasUsed = receipt.gasUsed,
                    finalStatus = TxStageOutcome.REVERTED
                )
            else -> state
                .withStage(TxPipelineStage.FETCH_RECEIPT, TxStageOutcome.PENDING_RECEIPT, "Receipt returned pending/unknown status '$statusLower'.")
                .withStage(TxPipelineStage.VERIFY_RECEIPT, TxStageOutcome.PENDING_RECEIPT, "Not confirmed until status == 0x1.")
                .copy(finalStatus = TxStageOutcome.PENDING_RECEIPT)
        }
    }

    fun markLedgerRecorded(state: MainnetTxPipelineState, ledgerDetail: String): MainnetTxPipelineState =
        state
            .withStage(TxPipelineStage.RECORD_LEDGER, TxStageOutcome.PASSED, ledgerDetail)
            .copy(ledgerRecorded = true)

    fun appendChainedAuditEntry(
        existing: List<MuseAuditTrailEntry>,
        action: String,
        classification: String,
        summary: String,
        nowMillis: Long = System.currentTimeMillis()
    ): MuseAuditTrailEntry {
        val prev = existing.firstOrNull()
        val prevHash = prev?.entryHash ?: "0x" + "0".repeat(64)
        val seq = (prev?.sequence ?: 0) + 1
        val payload = "$seq|$nowMillis|$action|$classification|$summary|$prevHash"
        return MuseAuditTrailEntry(
            sequence = seq,
            timestampMillis = nowMillis,
            action = action,
            classification = classification,
            summary = summary,
            previousHash = prevHash,
            entryHash = sha256Hex(payload)
        )
    }

    fun verifyAuditChain(entriesNewestFirst: List<MuseAuditTrailEntry>): Boolean {
        val ordered = entriesNewestFirst.sortedBy { it.sequence }
        var expectedPrev = "0x" + "0".repeat(64)
        for (entry in ordered) {
            if (entry.previousHash != expectedPrev) return false
            val payload = "${entry.sequence}|${entry.timestampMillis}|${entry.action}|${entry.classification}|${entry.summary}|${entry.previousHash}"
            if (sha256Hex(payload) != entry.entryHash) return false
            expectedPrev = entry.entryHash
        }
        return true
    }

    fun buildAuthorizationSummary(
        fromAddress: String,
        toAddress: String,
        valueEth: BigDecimal,
        calldataHex: String,
        verdict: TxPolicyVerdict,
        estimatedGasUnits: Long
    ): String = buildString {
        appendLine("ANIKA NEXUS · EXPLICIT MAINNET AUTHORIZATION")
        appendLine("Network: Base Mainnet (Chain ID $REQUIRED_CHAIN_ID)")
        appendLine("From: $fromAddress")
        appendLine("To: $toAddress")
        appendLine("Value: ${valueEth.stripTrailingZeros().toPlainString()} ETH")
        appendLine("Calldata: ${(calldataHex.removePrefix("0x").length / 2)} bytes (${calldataHex.take(18)}…)")
        if (estimatedGasUnits > 0L) appendLine("Estimated Gas: $estimatedGasUnits units")
        appendLine("Policy: ${verdict.reason}")
    }.trim()

    // ==================== NONCE MANAGEMENT & FAILURE RECOVERY ====================

    data class PendingNonceEntry(
        val nonce: BigInteger,
        val txHash: String,
        val gasPriceWei: BigInteger,
        val toAddress: String,
        val valueEth: BigDecimal,
        val calldataHex: String = "0x",
        val submittedAtMillis: Long = System.currentTimeMillis()
    )

    /**
     * Resolves the safe next Base Mainnet nonce by taking max(onChainNonce, highestPendingNonce + 1)
     * so concurrent or queued transactions never collide unintentionally.
     */
    fun resolveNextNonce(
        onChainNonce: BigInteger,
        pendingEntries: List<PendingNonceEntry>
    ): BigInteger {
        val safeOnChain = if (onChainNonce < BigInteger.ZERO) BigInteger.ZERO else onChainNonce
        val maxPendingNext = pendingEntries.maxOfOrNull { it.nonce.add(BigInteger.ONE) } ?: BigInteger.ZERO
        return safeOnChain.max(maxPendingNext)
    }

    /**
     * Computes a replacement gas price bumped by at least [minBumpBps] (default 1500 bps = +15%,
     * exceeding the standard 10% node mempool replacement threshold).
     */
    fun computeReplacementGasPriceWei(
        originalGasPriceWei: BigInteger,
        networkGasPriceWei: BigInteger = BigInteger.ZERO,
        minBumpBps: Int = 1500
    ): BigInteger {
        val safeBump = minBumpBps.coerceAtLeast(1250) // Enforce >= +12.5%
        val bumped = originalGasPriceWei
            .multiply(BigInteger.valueOf(10_000L + safeBump))
            .add(BigInteger.valueOf(9_999L))
            .divide(BigInteger.valueOf(10_000L))
        val floor = if (bumped <= originalGasPriceWei) originalGasPriceWei.add(BigInteger.ONE) else bumped
        return floor.max(networkGasPriceWei)
    }

    /**
     * Builds a replacement speed-up draft reusing the exact [stuck.nonce] with bumped gas price.
     * Requires explicit user authorization (userAuthorized = false) before signing.
     */
    fun buildSpeedUpReplacementDraft(
        fromAddress: String,
        stuck: PendingNonceEntry,
        networkGasPriceWei: BigInteger,
        estimatedGasUnits: Long = 21_000L,
        spendHistory: List<EthSpendLogEntry> = emptyList()
    ): MainnetTxPipelineState {
        val newGasPrice = computeReplacementGasPriceWei(stuck.gasPriceWei, networkGasPriceWei)
        val estFeeEth = BigDecimal(newGasPrice.multiply(BigInteger.valueOf(estimatedGasUnits.coerceAtLeast(21_000L))))
            .divide(WEI_PER_ETH, 8, RoundingMode.HALF_UP)
        val filteredHistory = spendHistory.filterNot { it.txHash.equals(stuck.txHash, ignoreCase = true) }
        val base = buildAndValidateDraft(
            fromAddress = fromAddress,
            toAddress = stuck.toAddress,
            valueEthRaw = stuck.valueEth.toPlainString(),
            calldataHexRaw = stuck.calldataHex,
            note = "SPEED-UP replacement for nonce ${stuck.nonce} (${stuck.txHash.take(12)}…)",
            spendHistory = filteredHistory,
            chainId = REQUIRED_CHAIN_ID
        )
        return base.copy(
            nonce = stuck.nonce,
            gasPriceWei = newGasPrice,
            estimatedGasUnits = estimatedGasUnits.coerceAtLeast(21_000L),
            estimatedFeeEth = estFeeEth,
            userAuthorized = false
        )
    }

    /**
     * Builds a 0-ETH self-transfer cancellation draft reusing the exact [stuck.nonce] with bumped gas.
     * Requires explicit user authorization before signing.
     */
    fun buildCancelReplacementDraft(
        fromAddress: String,
        stuck: PendingNonceEntry,
        networkGasPriceWei: BigInteger
    ): MainnetTxPipelineState {
        val newGasPrice = computeReplacementGasPriceWei(stuck.gasPriceWei, networkGasPriceWei)
        val estFeeEth = BigDecimal(newGasPrice.multiply(BigInteger.valueOf(21_000L)))
            .divide(WEI_PER_ETH, 8, RoundingMode.HALF_UP)
        val base = buildAndValidateDraft(
            fromAddress = fromAddress,
            toAddress = fromAddress,
            valueEthRaw = "0",
            calldataHexRaw = "0x",
            note = "CANCEL replacement (0 ETH self-tx) for nonce ${stuck.nonce} (${stuck.txHash.take(12)}…)",
            spendHistory = emptyList(),
            chainId = REQUIRED_CHAIN_ID
        )
        return base.copy(
            nonce = stuck.nonce,
            gasPriceWei = newGasPrice,
            estimatedGasUnits = 21_000L,
            estimatedFeeEth = estFeeEth,
            userAuthorized = false
        )
    }

    private fun MainnetTxPipelineState.withStage(
        target: TxPipelineStage,
        outcome: TxStageOutcome,
        detail: String
    ): MainnetTxPipelineState = copy(
        stages = stages.map { if (it.stage == target) TxStageRecord(target, outcome, detail) else it }
    )

    private fun sha256Hex(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "0x" + bytes.joinToString("") { "%02x".format(it) }
    }
}
