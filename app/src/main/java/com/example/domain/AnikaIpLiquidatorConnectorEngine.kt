package com.example.domain

import org.web3j.abi.FunctionEncoder
import org.web3j.abi.TypeReference
import org.web3j.abi.datatypes.Address
import org.web3j.abi.datatypes.Bool
import org.web3j.abi.datatypes.Function
import org.web3j.abi.datatypes.Utf8String
import org.web3j.abi.datatypes.generated.Bytes32
import org.web3j.abi.datatypes.generated.Uint256
import org.web3j.crypto.Hash
import org.web3j.utils.Numeric
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.util.Locale

enum class LoanCurrency(val symbol: String, val decimals: Int, val label: String) {
    USDC("USDC", 6, "USDC (Base 8453)"),
    ETH("ETH", 18, "ETH (Base Native)")
}

enum class CollateralHealthStatus(val label: String) {
    UNLOCKED("UNLOCKED · AVAILABLE"),
    HEALTHY("HEALTHY"),
    WARNING_HIGH_LTV("HIGH LTV WARNING"),
    IN_GRACE_PERIOD("IN 14D GRACE PERIOD"),
    LIQUIDATABLE_OVERDUE("LIQUIDATABLE · OVERDUE"),
    LIQUIDATABLE_LTV("LIQUIDATABLE · LTV >= 75%"),
    LIQUIDATED("LIQUIDATED")
}

data class IpCollateralPosition(
    val recordId: String,
    val assetTitle: String = "",
    val assetRowId: Long? = null,
    val audioHash: String,
    val ownerAddress: String,
    val valuationWei: BigInteger,
    val valuationUsd: Double = 0.0,
    val loanDrawnWei: BigInteger = BigInteger.ZERO,
    val loanDrawnUsd: Double = 0.0,
    val currency: LoanCurrency = LoanCurrency.USDC,
    val annualInterestBps: Int = 800, // 8.00% APR reference
    val lockedAtMillis: Long = 0L,
    val dueAtMillis: Long = 0L,
    val graceEndsAtMillis: Long = 0L,
    val isLocked: Boolean = false,
    val isLiquidated: Boolean = false,
    val onChainTxHash: String? = null
)

data class LoanAuditEvent(
    val id: String,
    val recordId: String,
    val assetTitle: String,
    val eventType: String, // LOCK, DRAW, REPAY, RELEASE, LIQUIDATE, RPC_VERIFY, EXTEND_GRACE
    val currency: LoanCurrency,
    val amountDisplay: String,
    val amountUsd: Double,
    val remainingDebtUsd: Double,
    val txHash: String? = null,
    val detail: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class RepaymentInstallment(
    val installmentNumber: Int,
    val dueDateMillis: Long,
    val principalUsd: Double,
    val interestUsd: Double,
    val totalPaymentUsd: Double,
    val remainingBalanceUsd: Double
)

data class DoubleEntryJournalLeg(
    val accountCode: String,
    val accountName: String,
    val isDebit: Boolean,
    val amountUsd: Double,
    val entryType: FinanceEntryType,
    val memo: String
)

data class DoubleEntryJournalPlan(
    val referenceCode: String,
    val counterparty: String,
    val department: String,
    val legs: List<DoubleEntryJournalLeg>
) {
    val totalDebitsUsd: Double get() = legs.filter { it.isDebit }.sumOf { it.amountUsd }
    val totalCreditsUsd: Double get() = legs.filter { !it.isDebit }.sumOf { it.amountUsd }
    val isBalanced: Boolean get() = kotlin.math.abs(totalDebitsUsd - totalCreditsUsd) < 0.01
}

data class TreasuryReconciliationSummary(
    val totalLockedPositions: Int,
    val liquidatedPositions: Int,
    val totalCollateralValuationUsd: Double,
    val totalMaxBorrowCapacityUsd: Double,
    val totalOutstandingUsd: Double,
    val totalOutstandingUsdc: Double,
    val totalOutstandingEth: BigDecimal,
    val availableCreditUsd: Double,
    val portfolioLtvPct: Double,
    val positionsInGracePeriod: Int,
    val liquidatablePositions: Int,
    val unlockedAvailablePositions: Int = 0
)

data class LiquidationEvaluation(
    val eligible: Boolean,
    val status: CollateralHealthStatus,
    val ltvBps: Int,
    val healthFactorBps: Int,
    val reason: String
)

object AnikaIpLiquidatorConnectorEngine {
    const val BASE_CHAIN_ID = 8453L
    const val IP_CATALOG_CONTRACT_ADDRESS = "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF"
    const val VAULT_ADMIN_ADDRESS = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16"
    // Preserved alias for backwards compatibility; update deployed connector address in UI after Foundry broadcast.
    const val CONNECTOR_CONTRACT_ADDRESS = VAULT_ADMIN_ADDRESS

    const val BPS_DENOMINATOR = 10_000
    const val MAX_LTV_BPS = 5_000          // 50% max Loan-to-Value
    const val WARNING_LTV_BPS = 6_250      // 62.5% early warning threshold
    const val LIQUIDATION_LTV_BPS = 7_500  // 75% liquidation threshold
    const val DEFAULT_LOAN_TERM_DAYS = 90L
    const val REPAYMENT_GRACE_PERIOD_DAYS = 14L
    const val DEFAULT_ETH_USD_PRICE = 3_200.0

    private val MILLIS_PER_DAY = 86_400_000L
    private val WEI_PER_ETH = BigDecimal("1000000000000000000")
    private val EVM_ADDRESS_REGEX = Regex("^0x[0-9a-fA-F]{40}$")
    private val BYTES32_REGEX = Regex("^0x[0-9a-fA-F]{64}$")

    fun isValidEvmAddress(address: String): Boolean = EVM_ADDRESS_REGEX.matches(address.trim())

    fun isValidBytes32(hex: String): Boolean = BYTES32_REGEX.matches(hex.trim())

    fun computeRecordId(namespace: String, externalId: String, title: String): String {
        val canonical = "${namespace.trim().lowercase(Locale.US)}|${externalId.trim().lowercase(Locale.US)}|${title.trim().lowercase(Locale.US)}"
        return normalizeBytes32(Hash.sha3String(canonical))
    }

    fun computeAudioHash(seed: String): String = normalizeBytes32(Hash.sha3String("anika:audio:${seed.trim()}"))

    fun normalizeBytes32(raw: String): String {
        val cleaned = raw.trim().removePrefix("0x").removePrefix("0X").lowercase(Locale.US)
        if (cleaned.length == 64 && cleaned.all { it in '0'..'9' || it in 'a'..'f' }) {
            return "0x$cleaned"
        }
        return Hash.sha3String(raw.trim()).let {
            val h = it.removePrefix("0x").lowercase(Locale.US).padStart(64, '0').takeLast(64)
            "0x$h"
        }
    }

    fun toBytes32Array(hex: String): ByteArray {
        val normalized = normalizeBytes32(hex)
        val raw = Numeric.hexStringToByteArray(normalized)
        if (raw.size == 32) return raw
        val out = ByteArray(32)
        val copyLen = minOf(raw.size, 32)
        System.arraycopy(raw, raw.size - copyLen, out, 32 - copyLen, copyLen)
        return out
    }

    fun ethToWei(ethAmount: Double): BigInteger {
        if (!ethAmount.isFinite() || ethAmount <= 0.0) return BigInteger.ZERO
        return BigDecimal.valueOf(ethAmount)
            .multiply(WEI_PER_ETH)
            .setScale(0, RoundingMode.DOWN)
            .toBigInteger()
    }

    fun usdToWei(usdAmount: Double, ethUsdPrice: Double = DEFAULT_ETH_USD_PRICE): BigInteger {
        if (!usdAmount.isFinite() || usdAmount <= 0.0 || !ethUsdPrice.isFinite() || ethUsdPrice <= 0.0) {
            return BigInteger.ZERO
        }
        return BigDecimal.valueOf(usdAmount)
            .divide(BigDecimal.valueOf(ethUsdPrice), 18, RoundingMode.DOWN)
            .multiply(WEI_PER_ETH)
            .setScale(0, RoundingMode.DOWN)
            .toBigInteger()
    }

    fun weiToEth(wei: BigInteger): BigDecimal {
        if (wei <= BigInteger.ZERO) return BigDecimal.ZERO
        return BigDecimal(wei).divide(WEI_PER_ETH, 6, RoundingMode.HALF_UP)
    }

    fun evaluateCollateralEligibility(
        recordId: String,
        walletAddress: String,
        ownerAddress: String,
        timestamp: Long,
        isAlreadyLocked: Boolean
    ): Boolean {
        val cleanWallet = walletAddress.trim()
        val cleanOwner = ownerAddress.trim()
        return timestamp > 0L &&
            cleanWallet.equals(cleanOwner, ignoreCase = true) &&
            !isAlreadyLocked &&
            recordId.isNotBlank()
    }

    fun computeLoanToValueLimit(valuationUsd: Double, ltvBps: Int = MAX_LTV_BPS): Double {
        if (!valuationUsd.isFinite() || valuationUsd <= 0.0 || ltvBps <= 0) return 0.0
        return valuationUsd * (ltvBps.toDouble() / BPS_DENOMINATOR.toDouble())
    }

    // ==================== SOLC-COMPATIBLE ABI CALLDATA ENCODERS ====================

    fun encodeCatalogRecordsCall(recordIdHex: String): String {
        val fn = Function(
            "records",
            listOf(Bytes32(toBytes32Array(recordIdHex))),
            listOf(
                object : TypeReference<Utf8String>() {},
                object : TypeReference<Utf8String>() {},
                object : TypeReference<Bytes32>() {},
                object : TypeReference<Address>() {},
                object : TypeReference<Uint256>() {}
            )
        )
        return FunctionEncoder.encode(fn)
    }

    fun encodeIsCollateralEligibleCall(recordIdHex: String, walletAddress: String): Result<String> {
        if (!isValidEvmAddress(walletAddress)) {
            return Result.failure(IllegalArgumentException("Invalid wallet address: $walletAddress"))
        }
        val fn = Function(
            "isCollateralEligible",
            listOf(Bytes32(toBytes32Array(recordIdHex)), Address(walletAddress.trim())),
            listOf(
                object : TypeReference<Bool>() {},
                object : TypeReference<Bytes32>() {},
                object : TypeReference<Utf8String>() {}
            )
        )
        return Result.success(FunctionEncoder.encode(fn))
    }

    fun encodeIsLiquidatableCall(recordIdHex: String): String {
        val fn = Function(
            "isLiquidatable",
            listOf(Bytes32(toBytes32Array(recordIdHex))),
            listOf(
                object : TypeReference<Bool>() {},
                object : TypeReference<Utf8String>() {}
            )
        )
        return FunctionEncoder.encode(fn)
    }

    fun encodePositionsCall(recordIdHex: String): String {
        val fn = Function(
            "positions",
            listOf(Bytes32(toBytes32Array(recordIdHex))),
            emptyList()
        )
        return FunctionEncoder.encode(fn)
    }

    fun encodeVerifyAndLockIp(recordIdHex: String, valuationWei: BigInteger): Result<String> {
        if (valuationWei <= BigInteger.ZERO) {
            return Result.failure(IllegalArgumentException("Valuation in wei must be greater than zero."))
        }
        val fn = Function(
            "verifyAndLockIP",
            listOf(Bytes32(toBytes32Array(recordIdHex)), Uint256(valuationWei)),
            emptyList()
        )
        return Result.success(FunctionEncoder.encode(fn))
    }

    fun encodeDrawLoan(recordIdHex: String, amountWei: BigInteger): Result<String> {
        if (amountWei <= BigInteger.ZERO) {
            return Result.failure(IllegalArgumentException("Drawdown amount in wei must be greater than zero."))
        }
        val fn = Function(
            "drawLoan",
            listOf(Bytes32(toBytes32Array(recordIdHex)), Uint256(amountWei)),
            emptyList()
        )
        return Result.success(FunctionEncoder.encode(fn))
    }

    fun encodeRepayLoan(recordIdHex: String): String {
        val fn = Function(
            "repayLoan",
            listOf(Bytes32(toBytes32Array(recordIdHex))),
            emptyList()
        )
        return FunctionEncoder.encode(fn)
    }

    fun encodeReleaseIpCollateral(recordIdHex: String): String {
        val fn = Function(
            "releaseIPCollateral",
            listOf(Bytes32(toBytes32Array(recordIdHex))),
            emptyList()
        )
        return FunctionEncoder.encode(fn)
    }

    fun encodeLiquidateCollateral(recordIdHex: String, beneficiaryAddress: String): Result<String> {
        if (!isValidEvmAddress(beneficiaryAddress)) {
            return Result.failure(IllegalArgumentException("Invalid beneficiary address: $beneficiaryAddress"))
        }
        val fn = Function(
            "liquidateCollateral",
            listOf(Bytes32(toBytes32Array(recordIdHex)), Address(beneficiaryAddress.trim())),
            emptyList()
        )
        return Result.success(FunctionEncoder.encode(fn))
    }

    fun buildEip681Uri(
        targetContract: String,
        calldataHex: String,
        valueWei: BigInteger = BigInteger.ZERO,
        chainId: Long = BASE_CHAIN_ID
    ): String {
        return "ethereum:${targetContract.trim()}@$chainId?value=$valueWei&data=${calldataHex.trim()}"
    }

    // ==================== COLLATERAL LIFECYCLE & ACCOUNTING ====================

    fun lockPosition(
        existingPositions: List<IpCollateralPosition>,
        recordId: String,
        assetTitle: String,
        assetRowId: Long?,
        audioHash: String,
        ownerAddress: String,
        valuationUsd: Double,
        currency: LoanCurrency,
        ethUsdPrice: Double = DEFAULT_ETH_USD_PRICE,
        txHash: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<IpCollateralPosition> {
        val normalizedId = normalizeBytes32(recordId)
        if (!isValidEvmAddress(ownerAddress)) {
            return Result.failure(IllegalArgumentException("Valid 0x owner wallet address is required."))
        }
        if (!valuationUsd.isFinite() || valuationUsd <= 0.0) {
            return Result.failure(IllegalArgumentException("Collateral valuation USD must be greater than zero."))
        }
        val duplicate = existingPositions.firstOrNull {
            it.recordId.equals(normalizedId, ignoreCase = true) && (it.isLocked || it.isLiquidated)
        }
        if (duplicate != null) {
            val stateLabel = if (duplicate.isLiquidated) "liquidated" else "already locked"
            return Result.failure(
                IllegalStateException("Duplicate collateral blocked: '${duplicate.assetTitle.ifBlank { normalizedId.take(12) }}' is $stateLabel.")
            )
        }
        val pos = IpCollateralPosition(
            recordId = normalizedId,
            assetTitle = assetTitle.trim().ifBlank { "IP Record ${normalizedId.take(10)}" },
            assetRowId = assetRowId,
            audioHash = normalizeBytes32(audioHash),
            ownerAddress = ownerAddress.trim(),
            valuationWei = usdToWei(valuationUsd, ethUsdPrice),
            valuationUsd = valuationUsd,
            loanDrawnWei = BigInteger.ZERO,
            loanDrawnUsd = 0.0,
            currency = currency,
            lockedAtMillis = nowMillis,
            dueAtMillis = 0L,
            graceEndsAtMillis = 0L,
            isLocked = true,
            isLiquidated = false,
            onChainTxHash = txHash?.takeIf { it.isNotBlank() }
        )
        return Result.success(pos)
    }

    /**
     * Global Asset Unlock Directive: clears off-chain vault lock restrictions across all
     * non-liquidated IP positions while preserving every record ID, owner, valuation, debt,
     * and on-chain reference. Note: on-chain AnikaIPLiquidatorConnector contract locks require
     * owner wallet signature via `releaseIPCollateral(bytes32)`.
     */
    fun unlockAllPositionsOffChain(
        positions: List<IpCollateralPosition>
    ): Pair<List<IpCollateralPosition>, Int> {
        var unlockedCount = 0
        val updated = positions.map { pos ->
            if (pos.isLocked && !pos.isLiquidated) {
                unlockedCount++
                pos.copy(isLocked = false)
            } else {
                pos
            }
        }
        return updated to unlockedCount
    }

    /**
     * Global Asset Unlock Directive: registers or updates an IP collateral evaluation in the
     * unlocked/available state (isLocked = false) so valuation and 50% LTV credit capacity are
     * tracked without applying any off-chain vault lock restriction.
     */
    fun registerUnlockedCollateral(
        existingPositions: List<IpCollateralPosition>,
        recordId: String,
        assetTitle: String,
        assetRowId: Long?,
        audioHash: String,
        ownerAddress: String,
        valuationUsd: Double,
        currency: LoanCurrency,
        ethUsdPrice: Double = DEFAULT_ETH_USD_PRICE,
        txHash: String? = null
    ): Result<IpCollateralPosition> {
        val normalizedId = normalizeBytes32(recordId)
        if (!isValidEvmAddress(ownerAddress)) {
            return Result.failure(IllegalArgumentException("Valid 0x owner wallet address is required."))
        }
        if (!valuationUsd.isFinite() || valuationUsd <= 0.0) {
            return Result.failure(IllegalArgumentException("Collateral valuation USD must be greater than zero."))
        }
        val existing = existingPositions.firstOrNull { it.recordId.equals(normalizedId, ignoreCase = true) }
        if (existing?.isLiquidated == true) {
            return Result.failure(
                IllegalStateException("Position '${existing.assetTitle.ifBlank { normalizedId.take(12) }}' was already liquidated.")
            )
        }
        val cleanTx = txHash?.trim()?.takeIf { it.isNotBlank() } ?: existing?.onChainTxHash
        val pos = if (existing != null) {
            existing.copy(
                assetTitle = assetTitle.trim().ifBlank { existing.assetTitle },
                assetRowId = assetRowId ?: existing.assetRowId,
                audioHash = normalizeBytes32(audioHash),
                ownerAddress = ownerAddress.trim(),
                valuationWei = usdToWei(valuationUsd, ethUsdPrice),
                valuationUsd = valuationUsd,
                currency = currency,
                isLocked = false,
                onChainTxHash = cleanTx
            )
        } else {
            IpCollateralPosition(
                recordId = normalizedId,
                assetTitle = assetTitle.trim().ifBlank { "IP Record ${normalizedId.take(10)}" },
                assetRowId = assetRowId,
                audioHash = normalizeBytes32(audioHash),
                ownerAddress = ownerAddress.trim(),
                valuationWei = usdToWei(valuationUsd, ethUsdPrice),
                valuationUsd = valuationUsd,
                loanDrawnWei = BigInteger.ZERO,
                loanDrawnUsd = 0.0,
                currency = currency,
                lockedAtMillis = 0L,
                dueAtMillis = 0L,
                graceEndsAtMillis = 0L,
                isLocked = false,
                isLiquidated = false,
                onChainTxHash = cleanTx
            )
        }
        return Result.success(pos)
    }

    fun drawLoan(
        position: IpCollateralPosition,
        amountUsd: Double,
        ethUsdPrice: Double = DEFAULT_ETH_USD_PRICE,
        loanTermDays: Long = DEFAULT_LOAN_TERM_DAYS,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<IpCollateralPosition> {
        if (position.isLiquidated) {
            return Result.failure(IllegalStateException("Cannot draw loan on a liquidated position."))
        }
        if (!amountUsd.isFinite() || amountUsd <= 0.0) {
            return Result.failure(IllegalArgumentException("Loan drawdown must be greater than $0.00."))
        }
        val maxLoanUsd = computeLoanToValueLimit(position.valuationUsd, MAX_LTV_BPS)
        if (position.loanDrawnUsd + amountUsd > maxLoanUsd + 0.005) {
            val remaining = (maxLoanUsd - position.loanDrawnUsd).coerceAtLeast(0.0)
            return Result.failure(
                IllegalArgumentException(
                    "Exceeds 50% MAX LTV limit. Remaining borrow capacity: $${String.format(Locale.US, "%.2f", remaining)}."
                )
            )
        }
        val newDebtUsd = position.loanDrawnUsd + amountUsd
        val addWei = if (position.currency == LoanCurrency.ETH) usdToWei(amountUsd, ethUsdPrice) else BigInteger.ZERO
        val dueAt = if (position.dueAtMillis > 0L) position.dueAtMillis else nowMillis + loanTermDays * MILLIS_PER_DAY
        val graceEnds = dueAt + REPAYMENT_GRACE_PERIOD_DAYS * MILLIS_PER_DAY
        return Result.success(
            position.copy(
                loanDrawnUsd = newDebtUsd,
                loanDrawnWei = position.loanDrawnWei.add(addWei),
                dueAtMillis = dueAt,
                graceEndsAtMillis = graceEnds
            )
        )
    }

    fun repayLoan(
        position: IpCollateralPosition,
        paymentUsd: Double,
        ethUsdPrice: Double = DEFAULT_ETH_USD_PRICE
    ): Result<Pair<IpCollateralPosition, Double>> {
        if (position.isLiquidated) {
            return Result.failure(IllegalStateException("Position has already been liquidated."))
        }
        if (position.loanDrawnUsd <= 0.0) {
            return Result.failure(IllegalStateException("No active loan balance to repay."))
        }
        if (!paymentUsd.isFinite() || paymentUsd <= 0.0) {
            return Result.failure(IllegalArgumentException("Repayment amount must be greater than $0.00."))
        }
        val appliedUsd = minOf(paymentUsd, position.loanDrawnUsd)
        val refundUsd = (paymentUsd - appliedUsd).coerceAtLeast(0.0)
        val remainingUsd = (position.loanDrawnUsd - appliedUsd).let { if (it < 0.005) 0.0 else it }
        val remainingWei = if (remainingUsd == 0.0) {
            BigInteger.ZERO
        } else if (position.currency == LoanCurrency.ETH) {
            val subWei = usdToWei(appliedUsd, ethUsdPrice)
            position.loanDrawnWei.subtract(subWei).max(BigInteger.ZERO)
        } else {
            BigInteger.ZERO
        }
        val updated = position.copy(
            loanDrawnUsd = remainingUsd,
            loanDrawnWei = remainingWei,
            dueAtMillis = if (remainingUsd == 0.0) 0L else position.dueAtMillis,
            graceEndsAtMillis = if (remainingUsd == 0.0) 0L else position.graceEndsAtMillis
        )
        return Result.success(updated to refundUsd)
    }

    fun releaseCollateral(position: IpCollateralPosition): Result<IpCollateralPosition> {
        if (!position.isLocked) {
            return Result.failure(IllegalStateException("Position is already unlocked."))
        }
        if (position.loanDrawnUsd > 0.004 || position.loanDrawnWei > BigInteger.ZERO) {
            return Result.failure(
                IllegalStateException(
                    "Active loan balance of $${String.format(Locale.US, "%.2f", position.loanDrawnUsd)} must be repaid in full before release."
                )
            )
        }
        return Result.success(position.copy(isLocked = false))
    }

    fun evaluateLiquidationStatus(
        position: IpCollateralPosition,
        nowMillis: Long = System.currentTimeMillis()
    ): LiquidationEvaluation {
        if (position.isLiquidated) {
            return LiquidationEvaluation(false, CollateralHealthStatus.LIQUIDATED, 0, 0, "ALREADY_LIQUIDATED")
        }
        if (position.loanDrawnUsd <= 0.004 || position.valuationUsd <= 0.0) {
            return if (!position.isLocked) {
                LiquidationEvaluation(false, CollateralHealthStatus.UNLOCKED, 0, Int.MAX_VALUE, "UNLOCKED_AVAILABLE")
            } else {
                LiquidationEvaluation(false, CollateralHealthStatus.HEALTHY, 0, Int.MAX_VALUE, "NO_ACTIVE_DEBT")
            }
        }
        val ltvBps = ((position.loanDrawnUsd / position.valuationUsd) * BPS_DENOMINATOR).toInt()
        val liqThresholdUsd = position.valuationUsd * (LIQUIDATION_LTV_BPS.toDouble() / BPS_DENOMINATOR.toDouble())
        val healthBps = ((liqThresholdUsd / position.loanDrawnUsd) * BPS_DENOMINATOR).toInt()

        if (position.graceEndsAtMillis > 0L && nowMillis > position.graceEndsAtMillis) {
            return LiquidationEvaluation(
                eligible = true,
                status = CollateralHealthStatus.LIQUIDATABLE_OVERDUE,
                ltvBps = ltvBps,
                healthFactorBps = healthBps,
                reason = "PAST_14_DAY_GRACE_PERIOD"
            )
        }
        if (healthBps < BPS_DENOMINATOR || ltvBps >= LIQUIDATION_LTV_BPS) {
            return LiquidationEvaluation(
                eligible = true,
                status = CollateralHealthStatus.LIQUIDATABLE_LTV,
                ltvBps = ltvBps,
                healthFactorBps = healthBps,
                reason = "EXCEEDS_75_PCT_LIQUIDATION_LTV"
            )
        }
        if (position.dueAtMillis > 0L && nowMillis > position.dueAtMillis) {
            return LiquidationEvaluation(
                eligible = false,
                status = CollateralHealthStatus.IN_GRACE_PERIOD,
                ltvBps = ltvBps,
                healthFactorBps = healthBps,
                reason = "PROTECTED_BY_14_DAY_GRACE_PERIOD"
            )
        }
        if (ltvBps >= WARNING_LTV_BPS) {
            return LiquidationEvaluation(
                eligible = false,
                status = CollateralHealthStatus.WARNING_HIGH_LTV,
                ltvBps = ltvBps,
                healthFactorBps = healthBps,
                reason = "APPROACHING_LIQUIDATION_THRESHOLD"
            )
        }
        return LiquidationEvaluation(
            eligible = false,
            status = CollateralHealthStatus.HEALTHY,
            ltvBps = ltvBps,
            healthFactorBps = healthBps,
            reason = "HEALTHY"
        )
    }

    fun buildRepaymentSchedule(
        principalUsd: Double,
        annualInterestBps: Int = 800,
        installments: Int = 3,
        startMillis: Long = System.currentTimeMillis(),
        intervalDays: Long = 30L
    ): List<RepaymentInstallment> {
        if (!principalUsd.isFinite() || principalUsd <= 0.0 || installments <= 0) return emptyList()
        val periodRate = (annualInterestBps.toDouble() / BPS_DENOMINATOR.toDouble()) * (intervalDays.toDouble() / 365.0)
        val basePrincipal = principalUsd / installments.toDouble()
        var balance = principalUsd
        return (1..installments).map { idx ->
            val interest = balance * periodRate
            val principalPart = if (idx == installments) balance else basePrincipal
            balance = (balance - principalPart).coerceAtLeast(0.0)
            RepaymentInstallment(
                installmentNumber = idx,
                dueDateMillis = startMillis + idx * intervalDays * MILLIS_PER_DAY,
                principalUsd = roundCents(principalPart),
                interestUsd = roundCents(interest),
                totalPaymentUsd = roundCents(principalPart + interest),
                remainingBalanceUsd = roundCents(balance)
            )
        }
    }

    /**
     * Generates a balanced double-entry accounting journal plan (debits == credits)
     * for persisting into the existing `finance_ledger_entries` Room table.
     */
    fun buildDoubleEntryJournal(
        action: String, // LOCK, DRAW, REPAY, RELEASE, LIQUIDATE
        position: IpCollateralPosition,
        amountUsd: Double
    ): DoubleEntryJournalPlan {
        val rounded = roundCents(amountUsd.coerceAtLeast(0.0))
        val tag = position.currency.symbol
        val shortId = position.recordId.take(12)
        val ref = "IPLIQ-${action.uppercase(Locale.US)}-$tag-${shortId.removePrefix("0x")}"
        val dept = "IP-Liquidator Credit Treasury"
        val party = "${position.assetTitle} ($tag Vault)"

        val legs = when (action.uppercase(Locale.US)) {
            "LOCK" -> listOf(
                DoubleEntryJournalLeg("1410", "Locked IP Collateral Vault ($tag)", true, rounded, FinanceEntryType.RESERVE, "DR Pledged IP collateral $shortId"),
                DoubleEntryJournalLeg("1400", "Unencumbered IP Catalog Registry", false, rounded, FinanceEntryType.TRANSFER, "CR Reclass from unencumbered registry $shortId")
            )
            "EVALUATE", "UNLOCK" -> listOf(
                DoubleEntryJournalLeg("1400", "Unencumbered IP Catalog Registry ($tag)", true, rounded, FinanceEntryType.TRANSFER, "DR Unlocked & available IP valuation $shortId"),
                DoubleEntryJournalLeg("1405", "Available IP Collateral Capacity ($tag)", false, rounded, FinanceEntryType.RESERVE, "CR Available collateral capacity memo $shortId")
            )
            "DRAW" -> listOf(
                DoubleEntryJournalLeg(if (position.currency == LoanCurrency.USDC) "1020" else "1030", "Treasury Cash · $tag Operating", true, rounded, FinanceEntryType.TRANSFER, "DR $tag loan drawdown against $shortId"),
                DoubleEntryJournalLeg(if (position.currency == LoanCurrency.USDC) "2210" else "2220", "IP-Backed Notes Payable ($tag)", false, rounded, FinanceEntryType.RESERVE, "CR Secured credit liability $shortId")
            )
            "REPAY" -> listOf(
                DoubleEntryJournalLeg(if (position.currency == LoanCurrency.USDC) "2210" else "2220", "IP-Backed Notes Payable ($tag)", true, rounded, FinanceEntryType.TRANSFER, "DR Reduce $tag loan principal $shortId"),
                DoubleEntryJournalLeg(if (position.currency == LoanCurrency.USDC) "1020" else "1030", "Treasury Cash · $tag Operating", false, rounded, FinanceEntryType.EXPENSE, "CR $tag loan repayment outflow $shortId")
            )
            "RELEASE" -> listOf(
                DoubleEntryJournalLeg("1400", "Unencumbered IP Catalog Registry", true, rounded, FinanceEntryType.TRANSFER, "DR Release IP collateral $shortId"),
                DoubleEntryJournalLeg("1410", "Locked IP Collateral Vault ($tag)", false, rounded, FinanceEntryType.RESERVE, "CR Clear collateral lock $shortId")
            )
            "LIQUIDATE" -> listOf(
                DoubleEntryJournalLeg(if (position.currency == LoanCurrency.USDC) "2210" else "2220", "IP-Backed Notes Payable ($tag)", true, rounded, FinanceEntryType.TRANSFER, "DR Extinguish debt on liquidation $shortId"),
                DoubleEntryJournalLeg("1410", "Locked IP Collateral Vault ($tag)", false, rounded, FinanceEntryType.EXPENSE, "CR Foreclosed IP settlement $shortId")
            )
            else -> emptyList()
        }
        return DoubleEntryJournalPlan(referenceCode = ref, counterparty = party, department = dept, legs = legs)
    }

    fun reconcileTreasury(
        positions: List<IpCollateralPosition>,
        nowMillis: Long = System.currentTimeMillis()
    ): TreasuryReconciliationSummary {
        val active = positions.filter { !it.isLiquidated }
        val lockedCount = active.count { it.isLocked }
        val unlockedCount = active.count { !it.isLocked }
        val liquidatedCount = positions.count { it.isLiquidated }
        val totalValUsd = active.sumOf { it.valuationUsd }
        val maxCapUsd = computeLoanToValueLimit(totalValUsd, MAX_LTV_BPS)
        val totalDebtUsd = active.sumOf { it.loanDrawnUsd }
        val usdcDebt = active.filter { it.currency == LoanCurrency.USDC }.sumOf { it.loanDrawnUsd }
        val ethDebtWei = active.filter { it.currency == LoanCurrency.ETH }
            .fold(BigInteger.ZERO) { acc, p -> acc.add(p.loanDrawnWei) }
        val evals = active.map { evaluateLiquidationStatus(it, nowMillis) }
        val ltvPct = if (totalValUsd > 0.0) (totalDebtUsd / totalValUsd) * 100.0 else 0.0
        return TreasuryReconciliationSummary(
            totalLockedPositions = lockedCount,
            liquidatedPositions = liquidatedCount,
            totalCollateralValuationUsd = roundCents(totalValUsd),
            totalMaxBorrowCapacityUsd = roundCents(maxCapUsd),
            totalOutstandingUsd = roundCents(totalDebtUsd),
            totalOutstandingUsdc = roundCents(usdcDebt),
            totalOutstandingEth = weiToEth(ethDebtWei),
            availableCreditUsd = roundCents((maxCapUsd - totalDebtUsd).coerceAtLeast(0.0)),
            portfolioLtvPct = roundCents(ltvPct),
            positionsInGracePeriod = evals.count { it.status == CollateralHealthStatus.IN_GRACE_PERIOD },
            liquidatablePositions = evals.count { it.eligible },
            unlockedAvailablePositions = unlockedCount
        )
    }

    // ==================== ROYALTY DISTRIBUTION & TOKEN ISSUANCE / REDEMPTION ====================

    data class RoyaltyStakeholder(
        val name: String,
        val walletAddress: String,
        val shareBps: Int // Out of 10_000 (100.00%)
    )

    data class RoyaltyPayoutLine(
        val stakeholderName: String,
        val walletAddress: String,
        val shareBps: Int,
        val payoutUsd: BigDecimal
    )

    data class RoyaltyDistributionPlan(
        val referenceId: String,
        val ipRecordId: String,
        val grossRevenueUsd: BigDecimal,
        val totalBps: Int,
        val lines: List<RoyaltyPayoutLine>,
        val totalDistributedUsd: BigDecimal,
        val settledOnChain: Boolean = false
    )

    /**
     * Exact BigDecimal royalty waterfall split across stakeholders summing strictly to 10,000 bps.
     * Assigns any fractional cent rounding remainder to the primary (highest-bps) stakeholder so
     * `sum(lines.payoutUsd) == grossRevenueUsd` with zero drift.
     */
    fun distributeRoyaltiesExact(
        referenceId: String,
        ipRecordId: String,
        grossRevenueUsd: BigDecimal,
        stakeholders: List<RoyaltyStakeholder>
    ): Result<RoyaltyDistributionPlan> {
        if (grossRevenueUsd <= BigDecimal.ZERO) {
            return Result.failure(IllegalArgumentException("Gross royalty revenue must be positive."))
        }
        if (stakeholders.isEmpty()) {
            return Result.failure(IllegalArgumentException("At least one royalty stakeholder is required."))
        }
        if (stakeholders.any { it.shareBps <= 0 || !isValidEvmAddress(it.walletAddress) }) {
            return Result.failure(IllegalArgumentException("All stakeholders must have positive bps and valid 0x EVM addresses."))
        }
        val totalBps = stakeholders.sumOf { it.shareBps }
        if (totalBps != 10_000) {
            return Result.failure(IllegalArgumentException("Royalty shares must total exactly 10,000 bps (100.00%); got $totalBps bps."))
        }
        val targetTotal = grossRevenueUsd.setScale(2, RoundingMode.HALF_UP)
        val rawLines = stakeholders.map { s ->
            val amt = targetTotal.multiply(BigDecimal.valueOf(s.shareBps.toLong()))
                .divide(BigDecimal.valueOf(10_000L), 2, RoundingMode.DOWN)
            RoyaltyPayoutLine(s.name.trim(), s.walletAddress.trim(), s.shareBps, amt)
        }.toMutableList()

        val allocated = rawLines.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.payoutUsd) }
        val remainder = targetTotal.subtract(allocated)
        if (remainder.compareTo(BigDecimal.ZERO) != 0) {
            val primaryIdx = rawLines.indices.maxByOrNull { rawLines[it].shareBps } ?: 0
            val p = rawLines[primaryIdx]
            rawLines[primaryIdx] = p.copy(payoutUsd = p.payoutUsd.add(remainder))
        }
        val sumCheck = rawLines.fold(BigDecimal.ZERO) { acc, l -> acc.add(l.payoutUsd) }
        return Result.success(
            RoyaltyDistributionPlan(
                referenceId = referenceId,
                ipRecordId = ipRecordId,
                grossRevenueUsd = targetTotal,
                totalBps = totalBps,
                lines = rawLines,
                totalDistributedUsd = sumCheck,
                settledOnChain = false
            )
        )
    }

    data class IpTokenIssuanceRecord(
        val issuanceId: String,
        val ipRecordId: String,
        val tokenSymbol: String,
        val tokenStandard: String, // ERC-20, ERC-721, ERC-1155
        val totalSupply: BigDecimal,
        val backingValuationUsd: BigDecimal,
        val valuationIsIndependent: Boolean,
        val issuerWallet: String,
        val status: String, // PENDING_ONCHAIN_MINT, CONFIRMED, REDEEMED
        val txHash: String? = null,
        val createdAtMillis: Long = System.currentTimeMillis()
    )

    data class IpTokenRedemptionRecord(
        val redemptionId: String,
        val issuanceId: String,
        val ipRecordId: String,
        val tokensRedeemed: BigDecimal,
        val redemptionValueUsd: BigDecimal,
        val remainingSupply: BigDecimal,
        val status: String, // PENDING_BURN_RECEIPT, CONFIRMED
        val txHash: String? = null,
        val createdAtMillis: Long = System.currentTimeMillis()
    )

    fun stageTokenIssuance(
        ipRecordId: String,
        tokenSymbol: String,
        tokenStandard: String,
        totalSupply: BigDecimal,
        backingValuationUsd: BigDecimal,
        valuationIsIndependent: Boolean,
        issuerWallet: String,
        registryReconciled: Boolean,
        userAuthorized: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<IpTokenIssuanceRecord> {
        if (!registryReconciled) {
            return Result.failure(IllegalStateException("Blocked: underlying IP asset must be reconciled in Universal IP Registry before tokenization."))
        }
        if (!userAuthorized) {
            return Result.failure(SecurityException("Blocked: explicit wallet authorization is required to stage token issuance."))
        }
        if (!isValidBytes32(ipRecordId)) {
            return Result.failure(IllegalArgumentException("Invalid bytes32 IP recordId."))
        }
        if (!isValidEvmAddress(issuerWallet)) {
            return Result.failure(IllegalArgumentException("Invalid issuer EVM address."))
        }
        val cleanSymbol = tokenSymbol.trim().uppercase(Locale.US)
        if (cleanSymbol.length !in 2..12 || !cleanSymbol.all { it.isLetterOrDigit() }) {
            return Result.failure(IllegalArgumentException("Token symbol must be 2–12 alphanumeric characters."))
        }
        if (totalSupply <= BigDecimal.ZERO) {
            return Result.failure(IllegalArgumentException("Token supply must be positive."))
        }
        return Result.success(
            IpTokenIssuanceRecord(
                issuanceId = "ISS-${nowMillis % 1_000_000}",
                ipRecordId = ipRecordId,
                tokenSymbol = cleanSymbol,
                tokenStandard = tokenStandard,
                totalSupply = totalSupply,
                backingValuationUsd = backingValuationUsd.setScale(2, RoundingMode.HALF_UP),
                valuationIsIndependent = valuationIsIndependent,
                issuerWallet = issuerWallet.trim(),
                status = "PENDING_ONCHAIN_MINT",
                txHash = null,
                createdAtMillis = nowMillis
            )
        )
    }

    fun stageTokenRedemption(
        issuance: IpTokenIssuanceRecord,
        tokensToRedeem: BigDecimal,
        alreadyRedeemed: BigDecimal = BigDecimal.ZERO,
        userAuthorized: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<IpTokenRedemptionRecord> {
        if (!userAuthorized) {
            return Result.failure(SecurityException("Explicit authorization required to redeem tokens."))
        }
        val circulating = issuance.totalSupply.subtract(alreadyRedeemed)
        if (tokensToRedeem <= BigDecimal.ZERO || tokensToRedeem > circulating) {
            return Result.failure(IllegalArgumentException("Redemption amount exceeds circulating supply ($circulating)."))
        }
        val unitValue = if (issuance.totalSupply > BigDecimal.ZERO) {
            issuance.backingValuationUsd.divide(issuance.totalSupply, 6, RoundingMode.HALF_UP)
        } else BigDecimal.ZERO
        val redemptionUsd = unitValue.multiply(tokensToRedeem).setScale(2, RoundingMode.HALF_UP)
        return Result.success(
            IpTokenRedemptionRecord(
                redemptionId = "RED-${nowMillis % 1_000_000}",
                issuanceId = issuance.issuanceId,
                ipRecordId = issuance.ipRecordId,
                tokensRedeemed = tokensToRedeem,
                redemptionValueUsd = redemptionUsd,
                remainingSupply = circulating.subtract(tokensToRedeem),
                status = "PENDING_BURN_RECEIPT",
                createdAtMillis = nowMillis
            )
        )
    }

    private fun roundCents(v: Double): Double =
        BigDecimal.valueOf(if (v.isFinite()) v else 0.0).setScale(2, RoundingMode.HALF_UP).toDouble()
}
