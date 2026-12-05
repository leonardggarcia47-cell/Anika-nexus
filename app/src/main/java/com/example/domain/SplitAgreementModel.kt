package com.example.domain

data class SplitTier(
    val id: String,
    val name: String,
    val shortLabel: String,
    val description: String,
    val leonardPct: Double,
    val anikaPct: Double,
    val googlePlatformPct: Double
) {
    init {
        require(leonardPct + anikaPct + googlePlatformPct in 99.99..100.01) {
            "Split percentages must sum to 100%"
        }
    }
}

data class SplitDistributionBreakdown(
    val tier: SplitTier,
    val totalValuationUsd: Double,
    val monthlyYieldUsd: Double,
    val annualCompoundedUsd: Double,
    val leonardValuationShareUsd: Double,
    val leonardMonthlyUsd: Double,
    val leonardAnnualUsd: Double,
    val anikaValuationShareUsd: Double,
    val anikaMonthlyUsd: Double,
    val anikaAnnualUsd: Double,
    val googlePlatformValuationShareUsd: Double,
    val googlePlatformMonthlyUsd: Double,
    val googlePlatformAnnualUsd: Double,
    val legalCovenantSummary: String
)

object SplitAgreementEngine {
    val TIER_GOOGLE_NEXUS = SplitTier(
        id = "google_nexus",
        name = "Google Anika Nexus Ecosystem Tier (50 / 40 / 10)",
        shortLabel = "50/40/10 Google Nexus",
        description = "50% Leonard G. Garcia (Sovereign Founder & Creator), 40% Anika Incorporated (Master Studio & IP Rights), 10% Google Cloud & AI Platform Reserve",
        leonardPct = 50.0,
        anikaPct = 40.0,
        googlePlatformPct = 10.0
    )

    val TIER_SOVEREIGN_DUAL = SplitTier(
        id = "sovereign_dual",
        name = "Sovereign Dual Founder Split (50 / 50)",
        shortLabel = "50/50 Dual Founder",
        description = "50% Leonard G. Garcia (Principal Executive), 50% Anika Incorporated (Operating Company & Production)",
        leonardPct = 50.0,
        anikaPct = 50.0,
        googlePlatformPct = 0.0
    )

    val TIER_CREATOR_LEAD = SplitTier(
        id = "creator_lead",
        name = "Creator Innovation Tier (60 / 30 / 10)",
        shortLabel = "60/30/10 Creator Lead",
        description = "60% Leonard G. Garcia (IP Architect), 30% Anika Incorporated (Publishing Rights), 10% Google AI Ecosystem Reserve",
        leonardPct = 60.0,
        anikaPct = 30.0,
        googlePlatformPct = 10.0
    )

    val ALL_TIERS = listOf(TIER_GOOGLE_NEXUS, TIER_SOVEREIGN_DUAL, TIER_CREATOR_LEAD)

    fun calculateBreakdown(
        totalValuationUsd: Double,
        tier: SplitTier = TIER_GOOGLE_NEXUS,
        monthlyRate: Double = RoyaltyProjectionEngine.MONTHLY_YIELD_RATE,
        annualCompoundedUsd: Double? = null
    ): SplitDistributionBreakdown {
        val monthlyYield = totalValuationUsd * monthlyRate
        val annual = annualCompoundedUsd ?: (monthlyYield * 12.0)

        val lFrac = tier.leonardPct / 100.0
        val aFrac = tier.anikaPct / 100.0
        val gFrac = tier.googlePlatformPct / 100.0

        val covenant = "LEGAL COVENANT: Irrevocable royalty payout split governed by Anika Incorporated & Garcia Holdings LLC (Elk Plain, WA). Founder distributions settle non-custodially to payout address ${AnikaConstants.FOUNDER_WALLET_ADDRESS} (${AnikaConstants.PAYMENT_TAG}). Google ecosystem allocations fund server-side Gemini 3.8 Flash AI inference, Base L2 gas subsidies, and Cloud Run telemetry infrastructure."

        return SplitDistributionBreakdown(
            tier = tier,
            totalValuationUsd = totalValuationUsd,
            monthlyYieldUsd = monthlyYield,
            annualCompoundedUsd = annual,
            leonardValuationShareUsd = totalValuationUsd * lFrac,
            leonardMonthlyUsd = monthlyYield * lFrac,
            leonardAnnualUsd = annual * lFrac,
            anikaValuationShareUsd = totalValuationUsd * aFrac,
            anikaMonthlyUsd = monthlyYield * aFrac,
            anikaAnnualUsd = annual * aFrac,
            googlePlatformValuationShareUsd = totalValuationUsd * gFrac,
            googlePlatformMonthlyUsd = monthlyYield * gFrac,
            googlePlatformAnnualUsd = annual * gFrac,
            legalCovenantSummary = covenant
        )
    }
}
