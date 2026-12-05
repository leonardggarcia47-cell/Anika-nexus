package com.example.domain

import java.util.Locale
import kotlin.math.pow

data class BlockGasElasticityStep(
    val blockOffset: Int,
    val gasUsedPct: Double,
    val calculatedBaseFeeGwei: Double,
    val pctChangeFromOrigin: Double
)

data class BaseTxCostProfile(
    val operationName: String,
    val gasUnits: Long,
    val l2ExecutionCostUsd: Double,
    val l1DataCostUsd: Double,
    val totalCostUsd: Double,
    val l1SavingsRatioVsMainnet: Double
)

data class MultiChainCostComparison(
    val networkName: String,
    val avgGasPriceGwei: Double,
    val typicalErc20TransferUsd: Double,
    val isL2Rollup: Boolean
)

object BaseGasForecasterEngine {

    const val BASE_TARGET_GAS_LIMIT = 15_000_000L
    const val BASE_MAX_BLOCK_GAS = 30_000_000L
    const val MAX_EIP1559_STEP_PCT = 12.5 // 1/8th per block

    fun forecastBaseFeeProgression(
        currentBaseFeeGwei: Double,
        blockUtilizationPct: Double = 100.0,
        blocksAhead: Int = 10
    ): List<BlockGasElasticityStep> {
        val safeBaseFee = if (currentBaseFeeGwei > 0) currentBaseFeeGwei else 0.005
        val steps = mutableListOf<BlockGasElasticityStep>()

        var runningBaseFee = safeBaseFee
        val utilizationFactor = (blockUtilizationPct - 50.0) / 50.0 // 100% -> +1.0, 50% -> 0.0, 0% -> -1.0

        for (i in 1..blocksAhead) {
            val deltaFraction = (utilizationFactor * (MAX_EIP1559_STEP_PCT / 100.0))
            runningBaseFee *= (1.0 + deltaFraction)
            runningBaseFee = runningBaseFee.coerceAtLeast(0.0001)

            val totalPctChange = ((runningBaseFee - safeBaseFee) / safeBaseFee) * 100.0
            steps.add(
                BlockGasElasticityStep(
                    blockOffset = i,
                    gasUsedPct = blockUtilizationPct,
                    calculatedBaseFeeGwei = runningBaseFee,
                    pctChangeFromOrigin = totalPctChange
                )
            )
        }
        return steps
    }

    fun computeTransactionCosts(
        baseFeeGwei: Double = 0.01,
        priorityFeeGwei: Double = 0.005,
        ethUsd: Double = 3200.0
    ): List<BaseTxCostProfile> {
        val totalFeeGwei = baseFeeGwei + priorityFeeGwei
        val ethPerGwei = 1.0 / 1e9

        val operations = listOf(
            Triple("Native ETH Transfer", 21_000L, 0.0000005),
            Triple("ERC-20 Token Transfer", 65_000L, 0.0000010),
            Triple("Uniswap v3 Swap", 145_000L, 0.0000025),
            Triple("GSMC2 Issue / Encumber", 185_000L, 0.0000035),
            Triple("Smart Contract Deployment (12KB)", 1_450_000L, 0.0000500)
        )

        return operations.map { (name, gas, l1DataEth) ->
            val l2ExecutionEth = gas * totalFeeGwei * ethPerGwei
            val l2ExecutionUsd = l2ExecutionEth * ethUsd
            val l1DataUsd = l1DataEth * ethUsd
            val totalUsd = l2ExecutionUsd + l1DataUsd

            // Ethereum Mainnet reference (assuming 25 Gwei base fee on L1)
            val mainnetEth = gas * 25.0 * ethPerGwei
            val mainnetUsd = mainnetEth * ethUsd
            val savingsRatio = if (totalUsd > 0) mainnetUsd / totalUsd else 1.0

            BaseTxCostProfile(
                operationName = name,
                gasUnits = gas,
                l2ExecutionCostUsd = l2ExecutionUsd,
                l1DataCostUsd = l1DataUsd,
                totalCostUsd = totalUsd,
                l1SavingsRatioVsMainnet = savingsRatio
            )
        }
    }

    fun getMultiChainComparisons(ethUsd: Double = 3200.0): List<MultiChainCostComparison> {
        return listOf(
            MultiChainCostComparison("Base Mainnet (8453)", 0.015, 0.002, true),
            MultiChainCostComparison("Arbitrum One (42161)", 0.025, 0.003, true),
            MultiChainCostComparison("OP Mainnet (10)", 0.018, 0.002, true),
            MultiChainCostComparison("Ethereum Mainnet (1)", 25.0, 5.20, false)
        )
    }
}
