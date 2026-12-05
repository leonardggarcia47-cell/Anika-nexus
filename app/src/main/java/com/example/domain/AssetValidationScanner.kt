package com.example.domain

import com.example.data.local.AssetEntity
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Advisory verification status for registered asset metadata.
 * Incomplete metadata generates warnings only and NEVER represents a
 * Base Mainnet blockchain prohibition.
 */
enum class AssetSchemaStatus(val label: String) {
    VERIFIED("METADATA COMPLETE"),
    ADVISORY_WARNING("ADVISORY WARNING")
}

data class AssetValidationItem(
    val asset: AssetEntity,
    val status: AssetSchemaStatus,
    val tokenSymbolValid: Boolean,
    val tokenSupplyValid: Boolean,
    val tokenUnitPriceUsdValid: Boolean,
    val missingOrInvalidFields: Set<String>,
    val warnings: List<String>,
    val recommendations: List<String>,
    val dataQualityScorePercent: Int,
    val isMetadataComplete: Boolean,
    val userAcknowledgmentRecommended: Boolean,
    val advisorySummary: String?,
    val abiInvariantsSatisfied: Boolean,
    val abiInvariantError: String?
) {
    /** Informational service never imposes an application-level transaction block for metadata. */
    val isMetadataBlockingBaseTx: Boolean get() = false
}

data class AssetValidationDashboardReport(
    val totalAssets: Int,
    val verifiedCount: Int,
    val warningCount: Int,
    val missingTokenSymbolCount: Int,
    val missingTokenSupplyCount: Int,
    val missingTokenUnitPriceUsdCount: Int,
    val anchoredWithWarningsCount: Int,
    val dataQualityPercent: Int,
    val fullyCompletePercent: Int,
    val isAdvisoryMode: Boolean,
    val scannedAtMs: Long,
    val items: List<AssetValidationItem>
) {
    val hasWarnings: Boolean get() = warningCount > 0
}

/**
 * Read-only advisory scanner evaluating all registered [AssetEntity] records against
 * recommended token valuation fields (`tokenSymbol`, `tokenSupply`, `tokenUnitPriceUSD`).
 *
 * Principle: ANIKA INC does not control Base. Asset validation informs the user with
 * warnings, data-quality scores, and recommended corrections — it does NOT independently
 * block wallet signing, transaction submission, receipt attachment, or confirmation.
 */
object AssetValidationScanner {

    const val FIELD_TOKEN_SYMBOL = "tokenSymbol"
    const val FIELD_TOKEN_SUPPLY = "tokenSupply"
    const val FIELD_TOKEN_UNIT_PRICE_USD = "tokenUnitPriceUSD"

    val recommendedTokenFields: List<String> = listOf(
        FIELD_TOKEN_SYMBOL,
        FIELD_TOKEN_SUPPLY,
        FIELD_TOKEN_UNIT_PRICE_USD
    )

    fun scanAsset(asset: AssetEntity): AssetValidationItem {
        val result = AssetPreFlightValidator.validateEntity(asset)
        val bad = result.missingOrInvalidFields
        val symOk = FIELD_TOKEN_SYMBOL !in bad
        val supOk = FIELD_TOKEN_SUPPLY !in bad
        val priceOk = FIELD_TOKEN_UNIT_PRICE_USD !in bad
        val complete = result.isValid
        val abiCheck = AssetPreFlightValidator.validateContractAbiInvariants(asset)

        val fieldScore = listOf(symOk, supOk, priceOk).count { it }
        val qualityPct = ((fieldScore.toDouble() / 3.0) * 100.0).roundToInt()
        val label = asset.title.ifBlank { "Asset #${asset.id}" }

        return AssetValidationItem(
            asset = asset,
            status = if (complete) AssetSchemaStatus.VERIFIED else AssetSchemaStatus.ADVISORY_WARNING,
            tokenSymbolValid = symOk,
            tokenSupplyValid = supOk,
            tokenUnitPriceUsdValid = priceOk,
            missingOrInvalidFields = bad,
            warnings = result.warnings,
            recommendations = result.recommendations,
            dataQualityScorePercent = qualityPct,
            isMetadataComplete = complete,
            userAcknowledgmentRecommended = !complete,
            advisorySummary = if (complete) {
                null
            } else {
                "Advisory warning for '$label': incomplete metadata (${bad.joinToString(", ")}). " +
                    "You may still submit or verify Base Mainnet transactions with your wallet."
            },
            abiInvariantsSatisfied = abiCheck.isSuccess,
            abiInvariantError = abiCheck.exceptionOrNull()?.message
        )
    }

    fun scanAll(
        assets: List<AssetEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): AssetValidationDashboardReport {
        val items = assets
            .map { scanAsset(it) }
            .sortedWith(
                compareBy<AssetValidationItem> { it.isMetadataComplete }
                    .thenBy { it.dataQualityScorePercent }
                    .thenByDescending { it.asset.createdAt }
            )

        val total = items.size
        val verified = items.count { it.isMetadataComplete }
        val warnings = total - verified
        val missingSym = items.count { !it.tokenSymbolValid }
        val missingSup = items.count { !it.tokenSupplyValid }
        val missingPrice = items.count { !it.tokenUnitPriceUsdValid }
        val anchoredWithWarnings = items.count { !it.isMetadataComplete && it.asset.isAnchored }

        val completePct = if (total == 0) 100 else ((verified.toDouble() / total.toDouble()) * 100.0).roundToInt()
        val avgQualityPct = if (total == 0) {
            100
        } else {
            items.map { it.dataQualityScorePercent }.average().roundToInt()
        }

        return AssetValidationDashboardReport(
            totalAssets = total,
            verifiedCount = verified,
            warningCount = warnings,
            missingTokenSymbolCount = missingSym,
            missingTokenSupplyCount = missingSup,
            missingTokenUnitPriceUsdCount = missingPrice,
            anchoredWithWarningsCount = anchoredWithWarnings,
            dataQualityPercent = avgQualityPct,
            fullyCompletePercent = completePct,
            isAdvisoryMode = true,
            scannedAtMs = nowMs,
            items = items
        )
    }

    /**
     * Pure advisory assessment that never fails or blocks a Base Mainnet action due to
     * missing token valuation metadata.
     */
    fun assessAdvisory(asset: AssetEntity): AssetValidationItem = scanAsset(asset)

    fun buildAuditSummaryText(report: AssetValidationDashboardReport): String = buildString {
        appendLine("ANIKA NEXUS — ASSET VALIDATION REPORT (ADVISORY MODE)")
        appendLine("Policy: Informational verification only — does NOT block Base Mainnet (8453) transactions.")
        appendLine("Tracked Token Fields: ${recommendedTokenFields.joinToString(", ")}")
        appendLine(
            "Total Assets: ${report.totalAssets} · Verified: ${report.verifiedCount} · " +
                "Advisory Warnings: ${report.warningCount} · Avg Data Quality: ${report.dataQualityPercent}%"
        )
        appendLine(
            "Incomplete Field Counts -> tokenSymbol: ${report.missingTokenSymbolCount}, " +
                "tokenSupply: ${report.missingTokenSupplyCount}, " +
                "tokenUnitPriceUSD: ${report.missingTokenUnitPriceUsdCount}"
        )
        appendLine("Wallet Transaction Autonomy: UNRESTRICTED (wallet signature & contract rules govern execution)")
        if (report.anchoredWithWarningsCount > 0) {
            appendLine("NOTE: ${report.anchoredWithWarningsCount} anchored asset(s) have incomplete optional metadata.")
        }
        val flagged = report.items.filter { !it.isMetadataComplete }
        if (flagged.isNotEmpty()) {
            appendLine()
            appendLine("Assets With Advisory Warnings:")
            flagged.forEach { item ->
                val label = item.asset.title.ifBlank { "Asset #${item.asset.id}" }
                appendLine(
                    "- [ID ${item.asset.id}] $label (${item.dataQualityScorePercent}% quality): " +
                        "incomplete ${item.missingOrInvalidFields.joinToString(", ")}"
                )
            }
        }
        if (report.totalAssets > 0 && flagged.isEmpty()) {
            appendLine("All ${report.totalAssets} registered asset(s) have complete token valuation metadata.")
        }
        appendLine(String.format(Locale.US, "Scanned at epoch ms: %d", report.scannedAtMs))
    }
}
