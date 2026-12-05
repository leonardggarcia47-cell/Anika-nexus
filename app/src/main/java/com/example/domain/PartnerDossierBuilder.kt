package com.example.domain

import com.example.data.local.AssetEntity
import com.example.data.local.RpcHealthMetricEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PartnerDossierBuilder {
    private fun formatCurrency(value: Double): String =
        "$" + String.format(Locale.US, "%,.2f", value)

    private fun escapeJson(value: String): String =
        value.replace("\"", "\\\"").replace("\n", "\\n")

    fun buildJson(
        assets: List<AssetEntity>,
        projection: ProjectionSummary,
        rpcHealth: List<RpcHealthMetricEntity>
    ): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"generatedAt\": \"${SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())}\",\n")
        sb.append("  \"organization\": {\n")
        sb.append("    \"entity\": \"${escapeJson(AnikaConstants.ORG_NAME)}\",\n")
        sb.append("    \"location\": \"${escapeJson(AnikaConstants.ORG_LOCATION)}\",\n")
        sb.append("    \"principalExecutive\": \"${escapeJson(AnikaConstants.PRINCIPAL_EXECUTIVE)}\",\n")
        sb.append("    \"paymentTag\": \"${escapeJson(AnikaConstants.PAYMENT_TAG)}\",\n")
        sb.append("    \"isrc\": \"${escapeJson(AnikaConstants.ISRC_CODE)}\",\n")
        sb.append("    \"upc\": \"${escapeJson(AnikaConstants.UPC_CODE)}\",\n")
        sb.append("    \"distributor\": \"${escapeJson(AnikaConstants.DISTRIBUTOR)}\",\n")
        sb.append("    \"chainId\": ${AnikaConstants.BASE_CHAIN_ID},\n")
        sb.append("    \"payoutWallet\": \"${escapeJson(AnikaConstants.FOUNDER_WALLET_ADDRESS)}\",\n")
        sb.append("    \"activeContract\": \"${escapeJson(AnikaConstants.GARCIA_CONTRACT_ADDRESS)}\",\n")
        sb.append("    \"entryPointContract\": \"${escapeJson(AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS)}\"\n")
        sb.append("  },\n")
        sb.append("  \"web35BrowserStack\": [")
        sb.append(AnikaConstants.WEB35_BROWSER_STACK.joinToString(", ") { "\"${escapeJson(it)}\"" })
        sb.append("],\n")
        sb.append("  \"royaltySplitModel\": {\n")
        sb.append("    \"splitTier\": \"${escapeJson(projection.activeTier.name)}\",\n")
        sb.append("    \"leonardGGarciaPct\": ${projection.activeTier.leonardPct},\n")
        sb.append("    \"anikaIncorporatedPct\": ${projection.activeTier.anikaPct},\n")
        sb.append("    \"googlePlatformPct\": ${projection.activeTier.googlePlatformPct},\n")
        sb.append("    \"routedPayoutWallet\": \"${escapeJson(AnikaConstants.FOUNDER_WALLET_ADDRESS)}\",\n")
        sb.append("    \"paymentTag\": \"${escapeJson(AnikaConstants.PAYMENT_TAG)}\"\n")
        sb.append("  },\n")
        sb.append("  \"projectionSummary\": {\n")
        sb.append("    \"totalAssetsCapitalized\": ${projection.totalAssetsCount},\n")
        sb.append("    \"anchoredOnBaseCount\": ${projection.anchoredAssetsCount},\n")
        sb.append("    \"totalCapitalizedUsd\": ${projection.totalCapitalizedUsd},\n")
        sb.append("    \"totalTokenValueUsd\": ${projection.totalTokenValueUsd},\n")
        sb.append("    \"monthlyGrossBaselineUsd\": ${projection.monthlyGrossBaselineUsd},\n")
        sb.append("    \"annualizedRunRateUsd\": ${projection.annualizedRunRateUsd},\n")
        sb.append("    \"twelveMonthCompoundedUsd\": ${projection.twelveMonthCompoundedUsd},\n")
        sb.append("    \"monthlyCompoundGrowthRate\": 0.04,\n")
        sb.append("    \"leonardAnnualSplitUsd\": ${projection.leonardAnnualSplitUsd},\n")
        sb.append("    \"anikaAnnualSplitUsd\": ${projection.anikaAnnualSplitUsd},\n")
        sb.append("    \"googlePlatformAnnualSplitUsd\": ${projection.googlePlatformAnnualSplitUsd}\n")
        sb.append("  },\n")
        sb.append("  \"googleNexusPlatformFeatures\": [\n")
        GoogleEcosystemFeatures.FEATURES.forEachIndexed { idx, feat ->
            sb.append("    {\n")
            sb.append("      \"id\": \"${escapeJson(feat.id)}\",\n")
            sb.append("      \"title\": \"${escapeJson(feat.title)}\",\n")
            sb.append("      \"status\": \"${escapeJson(feat.status)}\",\n")
            sb.append("      \"department\": \"${escapeJson(feat.department)}\",\n")
            sb.append("      \"summary\": \"${escapeJson(feat.summary)}\",\n")
            sb.append("      \"technicalSpec\": \"${escapeJson(feat.technicalSpec)}\"\n")
            sb.append("    }${if (idx < GoogleEcosystemFeatures.FEATURES.size - 1) "," else ""}\n")
        }
        sb.append("  ],\n")
        sb.append("  \"capitalizedAssets\": [\n")
        assets.forEachIndexed { idx, a ->
            sb.append("    {\n")
            sb.append("      \"title\": \"${escapeJson(a.title)}\",\n")
            sb.append("      \"category\": \"${escapeJson(a.category)}\",\n")
            sb.append("      \"valuationUsd\": ${a.valuationUsd},\n")
            sb.append("      \"tokenSymbol\": \"${escapeJson(a.tokenSymbol)}\",\n")
            sb.append("      \"tokenSupply\": ${a.tokenSupply},\n")
            sb.append("      \"tokenUnitPriceUsd\": ${a.tokenUnitPriceUsd},\n")
            sb.append("      \"tokenValueUsd\": ${a.tokenValueUsd},\n")
            sb.append("      \"sha256Digest\": \"${escapeJson(a.sha256Digest)}\",\n")
            sb.append("      \"isAnchored\": ${a.isAnchored},\n")
            sb.append("      \"anchorTxHash\": ${if (a.anchorTxHash != null) "\"${a.anchorTxHash}\"" else "null"},\n")
            sb.append("      \"receiptBlock\": ${a.receiptBlock ?: "null"}\n")
            sb.append("    }${if (idx < assets.size - 1) "," else ""}\n")
        }
        sb.append("  ],\n")
        sb.append("  \"baseRpcHealth\": [\n")
        rpcHealth.forEachIndexed { idx, r ->
            sb.append("    {\n")
            sb.append("      \"endpoint\": \"${escapeJson(r.endpointUrl)}\",\n")
            sb.append("      \"lastLatencyMs\": ${r.lastLatencyMs ?: "null"},\n")
            sb.append("      \"lastSuccessfulPingAt\": ${r.lastSuccessfulPingAt ?: "null"},\n")
            sb.append("      \"gatewayTimeoutCount\": ${r.gatewayTimeoutCount}\n")
            sb.append("    }${if (idx < rpcHealth.size - 1) "," else ""}\n")
        }
        sb.append("  ]\n")
        sb.append("}")
        return sb.toString()
    }

    fun buildMarkdown(
        assets: List<AssetEntity>,
        projection: ProjectionSummary
    ): String {
        val sb = StringBuilder()
        sb.appendLine("# Google Anika Nexus — Sovereign Partner Submission Dossier")
        sb.appendLine()
        sb.appendLine("## 1. Google Anika Nexus & Garcia Holdings LLC")
        sb.appendLine("- **Organization**: ${AnikaConstants.ORG_NAME} (${AnikaConstants.ORG_LOCATION})")
        sb.appendLine("- **Principal Executive**: ${AnikaConstants.PRINCIPAL_EXECUTIVE} (${AnikaConstants.PAYMENT_TAG})")
        sb.appendLine("- **ISRC / UPC**: ${AnikaConstants.ISRC_CODE} / ${AnikaConstants.UPC_CODE} (${AnikaConstants.DISTRIBUTOR})")
        sb.appendLine("- **Network**: Base Mainnet (Chain ${AnikaConstants.BASE_CHAIN_ID})")
        sb.appendLine("- **Active Contract**: `${AnikaConstants.GARCIA_CONTRACT_ADDRESS}`")
        sb.appendLine("- **Payout Wallet**: `${AnikaConstants.FOUNDER_WALLET_ADDRESS}`")
        sb.appendLine()
        val lPctStr = if (projection.activeTier.leonardPct % 1.0 == 0.0) "${projection.activeTier.leonardPct.toInt()}%" else "${projection.activeTier.leonardPct}%"
        val aPctStr = if (projection.activeTier.anikaPct % 1.0 == 0.0) "${projection.activeTier.anikaPct.toInt()}%" else "${projection.activeTier.anikaPct}%"
        val gPctStr = if (projection.activeTier.googlePlatformPct % 1.0 == 0.0) "${projection.activeTier.googlePlatformPct.toInt()}%" else "${projection.activeTier.googlePlatformPct}%"
        sb.appendLine("## 2. Updated Split Agreement (${projection.activeTier.name})")
        sb.appendLine("- **Leonard G. Garcia**: $lPctStr -> ${formatCurrency(projection.leonardAnnualSplitUsd)} / yr projected (${AnikaConstants.PAYMENT_TAG})")
        sb.appendLine("- **Anika Incorporated**: $aPctStr -> ${formatCurrency(projection.anikaAnnualSplitUsd)} / yr projected")
        if (projection.activeTier.googlePlatformPct > 0.0) {
            sb.appendLine("- **Google Cloud & AI Platform Reserve**: $gPctStr -> ${formatCurrency(projection.googlePlatformAnnualSplitUsd)} / yr projected")
        }
        sb.appendLine("- **Settlement Wallet**: `${AnikaConstants.FOUNDER_WALLET_ADDRESS}`")
        sb.appendLine()
        sb.appendLine("## 3. New Google Platform Features Added on Their Side")
        GoogleEcosystemFeatures.FEATURES.forEachIndexed { idx, feat ->
            sb.appendLine("${idx + 1}. **${feat.title}** [${feat.status}] (${feat.department})")
            sb.appendLine("   - ${feat.summary}")
            sb.appendLine("   - Spec: `${feat.technicalSpec}`")
        }
        sb.appendLine()
        sb.appendLine("## 4. 6-Browser Web3.5 Stack")
        AnikaConstants.WEB35_BROWSER_STACK.forEachIndexed { idx, browser ->
            sb.appendLine("${idx + 1}. $browser")
        }
        sb.appendLine()
        sb.appendLine("## 5. Projection Summary (+4%/mo Compounded)")
        sb.appendLine("- **Assets Capitalized**: ${projection.totalAssetsCount} (${projection.anchoredAssetsCount} anchored on Base L2)")
        sb.appendLine("- **Total Capitalized Valuation**: ${formatCurrency(projection.totalCapitalizedUsd)}")
        sb.appendLine("- **Total Tokenized Value**: ${formatCurrency(projection.totalTokenValueUsd)}")
        sb.appendLine("- **Monthly Gross Baseline**: ${formatCurrency(projection.monthlyGrossBaselineUsd)}")
        sb.appendLine("- **Annualized Run-Rate**: ${formatCurrency(projection.annualizedRunRateUsd)}")
        sb.appendLine("- **12-Month Compounded Projection**: ${formatCurrency(projection.twelveMonthCompoundedUsd)}")
        sb.appendLine()
        sb.appendLine("## 6. Vault Asset Ledger & Pre-Flight Tokenomics")
        assets.forEach { a ->
            val status = if (a.isAnchored) "Anchored (${a.anchorTxHash ?: ""})" else "Pending Anchor"
            sb.appendLine(
                "- **${a.title}** [${a.tokenSymbol}]: ${a.tokenSupply} x ${formatCurrency(a.tokenUnitPriceUsd)} = " +
                    "${formatCurrency(a.tokenValueUsd)} | $status"
            )
        }
        return sb.toString()
    }
}
