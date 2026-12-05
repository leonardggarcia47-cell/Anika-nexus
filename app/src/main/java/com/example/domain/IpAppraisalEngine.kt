package com.example.domain

import com.example.data.local.AssetEntity
import java.util.Locale
import kotlin.math.roundToInt

enum class IpCategory(
    val label: String,
    val defaultMultiple: Double,
    val defaultUnitPrice: Double,
    val defaultSupply: Double,
    val defaultSymbolPrefix: String
) {
    MUSIC_CATALOG("Music Master Rights & Publishing", 12.0, 45.0, 10_000.0, "ANIKA"),
    SOFTWARE_PROTOCOL("Software, Factory IP & Protocol Code", 10.0, 50.0, 5_500.0, "GUA"),
    AI_MODEL_WEIGHTS("AI Model Weights & Training Datasets", 14.0, 25.0, 20_000.0, "AI"),
    BRAND_TRADEMARK("Brand, Media & Merchandising Rights", 8.0, 60.0, 5_000.0, "BRAND"),
    LUXURY_TANGIBLE("Luxury Fleet & Physical Treasury Reserves", 1.0, 325.0, 1_000.0, "FLEET")
}

enum class IpQualityGrade(
    val code: String,
    val label: String,
    val multiplier: Double
) {
    AAA("AAA", "Sovereign Tier (Verifiable ISRC / Base L2 Anchored)", 1.20),
    AA("AA", "Institutional Grade (Recurring Yield & Verified Distribution)", 1.10),
    A("A", "Commercial Grade (Standard Market Multiple)", 1.00),
    BBB("BBB", "Growth Tier (High Upside Speculative Stage)", 0.85)
}

data class IpAppraisalInput(
    val title: String,
    val category: IpCategory = IpCategory.MUSIC_CATALOG,
    val annualGrossRoyaltyUsd: Double = 35_000.0,
    val valuationMultiple: Double = 12.0,
    val qualityGrade: IpQualityGrade = IpQualityGrade.AAA,
    val syncLicensingUpside: Boolean = true,
    val desiredUnitPriceUsd: Double = 45.0,
    val customTokenSymbol: String = ""
)

data class IpAppraisalReport(
    val title: String,
    val category: IpCategory,
    val tokenSymbol: String,
    val annualGrossRoyaltyUsd: Double,
    val valuationMultiple: Double,
    val qualityGrade: IpQualityGrade,
    val syncLicensingUpside: Boolean,
    val baseMultipleValuationUsd: Double,
    val appraisedValuationUsd: Double,
    val monthlyEstimatedYieldUsd: Double,
    val recommendedTokenSupply: Double,
    val tokenUnitPriceUsd: Double,
    val totalTokenValueUsd: Double,
    val sha256ManifestDigest: String,
    val splitBreakdown: SplitDistributionBreakdown,
    val aiAppraisalRationale: String? = null
) {
    fun toAssetEntity(): AssetEntity {
        return AssetEntity(
            title = title.trim(),
            category = category.label,
            valuationUsd = appraisedValuationUsd,
            tokenSymbol = tokenSymbol.trim().uppercase(Locale.US),
            tokenSupply = recommendedTokenSupply,
            tokenUnitPriceUsd = tokenUnitPriceUsd,
            tokenValueUsd = totalTokenValueUsd,
            sha256Digest = sha256ManifestDigest,
            isAnchored = false
        )
    }
}

object IpAppraisalEngine {
    fun appraise(
        input: IpAppraisalInput,
        splitTier: SplitTier = SplitAgreementEngine.TIER_GOOGLE_NEXUS
    ): IpAppraisalReport {
        val cleanTitle = input.title.trim().ifBlank { "Untitled Intellectual Property" }
        val rawSymbol = input.customTokenSymbol.trim().ifBlank {
            val prefix = input.category.defaultSymbolPrefix
            val tag = cleanTitle.replace(Regex("[^A-Za-z0-9]"), "").take(4).uppercase(Locale.US)
            if (tag.isNotBlank()) "$prefix-$tag" else prefix
        }
        val cleanSymbol = rawSymbol.take(12).uppercase(Locale.US)

        val gross = input.annualGrossRoyaltyUsd.coerceAtLeast(100.0)
        val multiple = input.valuationMultiple.coerceIn(1.0, 30.0)
        val baseVal = gross * multiple

        val syncFactor = if (input.syncLicensingUpside) 1.25 else 1.00
        val gradeFactor = input.qualityGrade.multiplier
        val appraisedValuation = (baseVal * syncFactor * gradeFactor)

        val unitPrice = input.desiredUnitPriceUsd.coerceAtLeast(0.01)
        val calculatedSupply = (appraisedValuation / unitPrice).roundToInt().toDouble().coerceAtLeast(1.0)
        val totalTokenVal = calculatedSupply * unitPrice

        val digest = AssetDigestUtils.computeAssetDigest(
            cleanTitle,
            cleanSymbol,
            calculatedSupply,
            unitPrice,
            appraisedValuation
        )

        val split = SplitAgreementEngine.calculateBreakdown(
            totalValuationUsd = appraisedValuation,
            tier = splitTier
        )

        return IpAppraisalReport(
            title = cleanTitle,
            category = input.category,
            tokenSymbol = cleanSymbol,
            annualGrossRoyaltyUsd = gross,
            valuationMultiple = multiple,
            qualityGrade = input.qualityGrade,
            syncLicensingUpside = input.syncLicensingUpside,
            baseMultipleValuationUsd = baseVal,
            appraisedValuationUsd = appraisedValuation,
            monthlyEstimatedYieldUsd = appraisedValuation * RoyaltyProjectionEngine.MONTHLY_YIELD_RATE,
            recommendedTokenSupply = calculatedSupply,
            tokenUnitPriceUsd = unitPrice,
            totalTokenValueUsd = totalTokenVal,
            sha256ManifestDigest = digest,
            splitBreakdown = split
        )
    }
}
