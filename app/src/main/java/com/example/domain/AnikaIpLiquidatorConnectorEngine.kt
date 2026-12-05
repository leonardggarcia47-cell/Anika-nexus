package com.example.domain

import java.math.BigDecimal
import java.math.BigInteger
import java.util.Locale

data class IpCollateralPosition(
    val recordId: String,
    val audioHash: String,
    val ownerAddress: String,
    val valuationWei: BigInteger,
    val loanDrawnWei: BigInteger,
    val isLocked: Boolean
)

object AnikaIpLiquidatorConnectorEngine {
    const val CONNECTOR_CONTRACT_ADDRESS = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16"
    const val IP_CATALOG_CONTRACT_ADDRESS = "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF"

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

    fun computeLoanToValueLimit(valuationUsd: Double, ltvBps: Int = 5000): Double {
        if (!valuationUsd.isFinite() || valuationUsd <= 0.0) return 0.0
        return valuationUsd * (ltvBps.toDouble() / 10000.0)
    }
}
