package com.example.domain

import com.example.data.local.AssetEntity
import java.util.Locale
import kotlin.math.roundToInt

enum class AssetSchemaStatus(val label: String) {
    VALID("SCHEMA VALID"),
    INVALID("ANCHOR BLOCKED")
}

data class AssetValidationItem(
    val asset: AssetEntity,
    val status: AssetSchemaStatus,
    val tokenSymbolValid: Boolean,
    val tokenSupplyValid: Boolean,
    val tokenUnitPriceUsdValid: Boolean,
    val missingOrInvalidFields: Set<String>,
    val errors: List<String>,
    val canAnchorToBaseMainnet: Boolean,
    val summaryMessage: String?
)

data class AssetValidationDashboardReport(
    val totalAssets: Int,
    val validCount: Int,
    val invalidCount: Int,
    val missingTokenSymbolCount: Int,
    val missingTokenSupplyCount: Int,
    val missingTokenUnitPriceUsdCount: Int,
    val anchoredInvalidCount: Int,
    val isBatchAnchoringAllowed: Boolean,
    val compliancePercent: Int,
    val scannedAtMs: Long,
    val items: List<AssetValidationItem>
) {
    val hasBlockingIssues: Boolean get() = invalidCount > 0
}

/**
 * Scans all registered [AssetEntity] records against the required Base Mainnet
 * token valuation schema (`tokenSymbol`, `tokenSupply`, `tokenUnitPriceUSD`).
 *
 * Delegates field validation directly to [AssetPreFlightValidator] so UI gates,
 * ViewModel commands, ABI encoding, and receipt-polling repository anchors share
 * one authoritative schema contract.
 */
object AssetValidationScanner {

    const val FIELD_TOKEN_SYMBOL = "tokenSymbol"
    const val FIELD_TOKEN_SUPPLY = "tokenSupply"
    const val FIELD_TOKEN_UNIT_PRICE_USD = "tokenUnitPriceUSD"

    val requiredTokenFields: List<String> = listOf(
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
        val valid = result.isValid
        return AssetValidationItem(
            asset = asset,
            status = if (valid) AssetSchemaStatus.VALID else AssetSchemaStatus.INVALID,
            tokenSymbolValid = symOk,
            tokenSupplyValid = supOk,
            tokenUnitPriceUsdValid = priceOk,
            missingOrInvalidFields = bad,
            errors = result.errors,
            canAnchorToBaseMainnet = valid,
            summaryMessage = if (valid) {
                null
            } else {
                "Base Mainnet anchor blocked for '${asset.title.ifBlank { "Asset #${asset.id}" }}': " +
                    "missing or invalid ${bad.joinToString(", ")}."
            }
        )
    }

    fun scanAll(
        assets: List<AssetEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): AssetValidationDashboardReport {
        val items = assets
            .map { scanAsset(it) }
            .sortedWith(compareBy<AssetValidationItem> { it.canAnchorToBaseMainnet }.thenByDescending { it.asset.createdAt })

        val total = items.size
        val valid = items.count { it.canAnchorToBaseMainnet }
        val invalid = total - valid
        val missingSym = items.count { !it.tokenSymbolValid }
        val missingSup = items.count { !it.tokenSupplyValid }
        val missingPrice = items.count { !it.tokenUnitPriceUsdValid }
        val anchoredInvalid = items.count { !it.canAnchorToBaseMainnet && it.asset.isAnchored }
        val pct = if (total == 0) 100 else ((valid.toDouble() / total.toDouble()) * 100.0).roundToInt()

        return AssetValidationDashboardReport(
            totalAssets = total,
            validCount = valid,
            invalidCount = invalid,
            missingTokenSymbolCount = missingSym,
            missingTokenSupplyCount = missingSup,
            missingTokenUnitPriceUsdCount = missingPrice,
            anchoredInvalidCount = anchoredInvalid,
            isBatchAnchoringAllowed = total > 0 && invalid == 0,
            compliancePercent = pct,
            scannedAtMs = nowMs,
            items = items
        )
    }

    /**
     * Authoritative guard invoked before any Base Mainnet (chain 8453) anchoring action.
     */
    fun checkAnchorEligibility(asset: AssetEntity): Result<AssetEntity> {
        val item = scanAsset(asset)
        return if (item.canAnchorToBaseMainnet) {
            Result.success(asset)
        } else {
            Result.failure(
                IllegalStateException(
                    item.summaryMessage
                        ?: "Base Mainnet anchor blocked: required token valuation fields are incomplete."
                )
            )
        }
    }

    fun buildAuditSummaryText(report: AssetValidationDashboardReport): String = buildString {
        appendLine("ANIKA NEXUS — ASSET VALIDATION DASHBOARD REPORT")
        appendLine("Required Schema Fields: ${requiredTokenFields.joinToString(", ")}")
        appendLine("Total Assets: ${report.totalAssets} · Valid: ${report.validCount} · Blocked: ${report.invalidCount} (${report.compliancePercent}%)")
        appendLine("Missing/Invalid Counts -> tokenSymbol: ${report.missingTokenSymbolCount}, tokenSupply: ${report.missingTokenSupplyCount}, tokenUnitPriceUSD: ${report.missingTokenUnitPriceUsdCount}")
        appendLine("Batch Base Mainnet Anchoring: ${if (report.isBatchAnchoringAllowed) "ALLOWED" else "BLOCKED"}")
        if (report.anchoredInvalidCount > 0) {
            appendLine("WARNING: ${report.anchoredInvalidCount} previously anchored asset(s) currently fail token valuation schema checks.")
        }
        val failing = report.items.filter { !it.canAnchorToBaseMainnet }
        if (failing.isNotEmpty()) {
            appendLine()
            appendLine("Blocked Assets:")
            failing.forEach { it ->
                val label = it.asset.title.ifBlank { "Asset #${it.asset.id}" }
                appendLine("- [ID ${it.asset.id}] $label: missing/invalid ${it.missingOrInvalidFields.joinToString(", ")}")
            }
        }
        if (report.totalAssets > 0 && failing.isEmpty()) {
            appendLine("All ${report.totalAssets} registered asset(s) satisfy Base Mainnet anchoring schema requirements.")
        }
        appendLine(String.format(Locale.US, "Scanned at epoch ms: %d", report.scannedAtMs))
    }
}
