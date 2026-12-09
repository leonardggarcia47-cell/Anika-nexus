package com.example.domain

import com.example.data.local.AssetEntity
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.pow

object AnikaConstants {
    const val APP_BRAND = "ANIKA NEXUS"
    const val ORG_NAME = "Anika Incorporated · Garcia Holdings LLC"
    const val ORG_LOCATION = "Elk Plain, WA"
    const val PRINCIPAL_EXECUTIVE = "Leonard G. Garcia"
    const val PAYMENT_TAG = "\$leonardgg100"
    const val ISRC_CODE = "US-ANI-26-00401"
    const val UPC_CODE = "840294109825"
    const val DISTRIBUTOR = "Jumpstr"
    const val BASE_CHAIN_ID = 8453L
    const val BASE_SEPOLIA_CHAIN_ID = 84532L
    const val PRIMARY_IDENTITY_ENS = "leonardg.base.eth"
    const val FOUNDER_WALLET_ADDRESS = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16"
    const val GARCIA_CONTRACT_ADDRESS = "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF"
    const val NEXUS_STELLAR_VAULT_NAME = "NEXUS STELLAR VAULT"
    const val NEXUS_STELLAR_VAULT_DISPLAY_ID = "0x47d8bd…176590"
    const val NEXUS_STELLAR_VAULT_PREFIX = "0x47d8bd"
    const val NEXUS_STELLAR_VAULT_SUFFIX = "176590"
    const val ENTRYPOINT_CONTRACT_ADDRESS = "0x5FF137D4b0FDCD49DcA30c7CF57E578a026d2789"
    const val PROTOCOL_REF_TX_HASH =
        "0xffd6b5834e4a850f3496bdebf64e99634d437027ea645a5b8975addce5a48896"
    const val FACTORY_INITCODE_BYTECODE =
        "0x6080604052348015600f57600080fd5b50603f80601d6000396000f3fe6080604052600080fdfea2646970667358221220c5f4a8f8c1b7b5b8a9e8f9e8f9e8f9e8f9e8f9e8f9e8f9e8f9e8f9e8f9e8f9e864736f6c63430008110033"
    const val PROTOCOL_BROADCAST_CALLDATA =
        "0x47e7ef240000000000000000000000000000000000000000000000000000000000000065"
    const val HASH_MISSING_SENTINEL = "hash missing at capture"

    const val CASH_APP_PAY_URL = "https://cash.app/\$leonardgg100/500"
    const val PAYPAL_PAY_URL = "https://paypal.me/leonardgg100/500"
    const val VENMO_PAY_URL = "https://venmo.com/leonardgg100?txn=pay&amount=500"
    const val GOOGLE_PAY_URL = "https://pay.google.com"

    const val SUNO_ARTIST_URL = "https://suno.com/@anikainc"
    const val JUMPSTR_APP_URL = "https://app.jumpstr.io/"
    const val SPOTIFY_ARTIST_URL = "https://open.spotify.com/artist/1ZAdSNKE0EHDi8Mi1rvlIu"

    val WEB35_BROWSER_STACK = listOf(
        "Chrome / Chromium",
        "Brave Browser",
        "Coinbase Wallet",
        "MetaMask",
        "Safari / WebKit",
        "Firefox / Gecko"
    )

    val RECEIPT_POLL_BACKOFF_MS = listOf(
        2_000L,
        4_000L,
        8_000L,
        15_000L,
        30_000L,
        30_000L,
        30_000L
    )
}

object CoinbaseWalletLinks {
    fun buildCoinbaseDappDeepLink(dappUrl: String = "https://basescan.org/address/${AnikaConstants.GARCIA_CONTRACT_ADDRESS}"): String {
        val encoded = java.net.URLEncoder.encode(dappUrl, "UTF-8")
        return "https://go.cb-w.com/dapp?cb_url=$encoded"
    }

    fun buildProtocolBroadcastEip681(): String {
        return "ethereum:${AnikaConstants.GARCIA_CONTRACT_ADDRESS}@${AnikaConstants.BASE_CHAIN_ID}?value=0&data=${AnikaConstants.PROTOCOL_BROADCAST_CALLDATA}"
    }

    fun buildEip191ChallengeMessage(address: String, timestampMs: Long): String {
        return "ANIKA NEXUS · OPTION B NON-CUSTODIAL VERIFICATION\n" +
            "Org: ${AnikaConstants.ORG_NAME}\n" +
            "Address: $address\n" +
            "Chain: Base Mainnet (${AnikaConstants.BASE_CHAIN_ID})\n" +
            "Nonce: $timestampMs"
    }
}

object TxHashValidator {
    private val BASE_TX_REGEX = Regex("^0x[0-9a-fA-F]{64}$")
    private val UUID_REGEX =
        Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    fun isValidBaseTxHash(input: String): Boolean = BASE_TX_REGEX.matches(input.trim())

    fun isCoinbaseUuid(input: String): Boolean = UUID_REGEX.matches(input.trim())

    /**
     * Strict validator for verify_base_transaction: rejects any input that is not
     * 66 chars starting with 0x + 64 hex chars, returning an explicit error naming the bad input.
     */
    fun validateForVerification(input: String): Result<String> {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(
                IllegalArgumentException(
                    "verify_base_transaction rejected empty input '': expected 66-char Base tx hash starting with 0x."
                )
            )
        }
        if (isCoinbaseUuid(trimmed)) {
            return Result.failure(
                IllegalArgumentException(
                    "verify_base_transaction rejected Coinbase UUID '$trimmed': keep Coinbase transaction IDs separate from 66-char 0x Base tx hashes."
                )
            )
        }
        if (!trimmed.startsWith("0x") || trimmed.length != 66 || !BASE_TX_REGEX.matches(trimmed)) {
            return Result.failure(
                IllegalArgumentException(
                    "verify_base_transaction rejected invalid hash '$trimmed' (length=${trimmed.length}): must be 66 chars starting with 0x and 64 hex digits."
                )
            )
        }
        return Result.success(trimmed)
    }
}

object AssetDigestUtils {
    fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return "0x" + digest.joinToString("") { "%02x".format(it) }
    }

    fun computeAssetDigest(
        title: String,
        tokenSymbol: String,
        tokenSupply: Double,
        tokenUnitPriceUsd: Double,
        valuationUsd: Double
    ): String {
        val canonical = "${title.trim()}|${tokenSymbol.trim().uppercase(Locale.US)}|" +
            "${String.format(Locale.US, "%.4f", tokenSupply)}|" +
            "${String.format(Locale.US, "%.4f", tokenUnitPriceUsd)}|" +
            "${String.format(Locale.US, "%.2f", valuationUsd)}|chain:${AnikaConstants.BASE_CHAIN_ID}"
        return sha256Hex(canonical)
    }
}

data class AgentWalletGuardrailsConfig(
    val maxPerTradeUsd: Double = 250.0,
    val maxDailyUsd: Double = 500.0,
    val maxSlippageBps: Int = 100,
    val requireHumanApprovalHold: Boolean = true,
    val coinbaseWalletMode: String = "OPTION_B_NON_CUSTODIAL",
    val routerAllowlist: Set<String> = setOf(
        AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS.lowercase(Locale.US),
        AnikaConstants.GARCIA_CONTRACT_ADDRESS.lowercase(Locale.US),
        "0x3fc91a3afd70395cd496c647d5a6cc9d4b2b7fad", // Uniswap Universal Router (Base)
        "0xcf77a3ba9a5ca399b7c97c74d54e5b1beb874e43"  // Aerodrome Router (Base)
    )
)

data class GuardrailCheckResult(
    val allowed: Boolean,
    val reasons: List<String>
)

object AgentWalletGuardrails {
    val defaultConfig = AgentWalletGuardrailsConfig()

    fun evaluateOrder(
        orderUsd: Double,
        spentTodayUsd: Double,
        slippageBps: Int,
        routerAddress: String,
        humanApproved: Boolean,
        config: AgentWalletGuardrailsConfig = defaultConfig
    ): GuardrailCheckResult {
        val violations = mutableListOf<String>()
        if (orderUsd <= 0.0) {
            violations.add("Order amount must be > \$0.00")
        }
        if (orderUsd > config.maxPerTradeUsd) {
            violations.add(
                "Exceeds per-trade cap of \$${String.format(Locale.US, "%.2f", config.maxPerTradeUsd)}"
            )
        }
        if (spentTodayUsd + orderUsd > config.maxDailyUsd) {
            violations.add(
                "Exceeds daily limit of \$${String.format(Locale.US, "%.2f", config.maxDailyUsd)}"
            )
        }
        if (slippageBps > config.maxSlippageBps || slippageBps < 0) {
            violations.add("Slippage ${slippageBps} bps exceeds ${config.maxSlippageBps} bps max")
        }
        if (routerAddress.trim().lowercase(Locale.US) !in config.routerAllowlist) {
            violations.add("Router $routerAddress is not in the Base allowlist")
        }
        if (config.requireHumanApprovalHold && !humanApproved) {
            violations.add("Mandatory human-approval hold active")
        }
        return GuardrailCheckResult(
            allowed = violations.isEmpty(),
            reasons = violations
        )
    }
}

data class MonthlyProjectionPoint(
    val monthIndex: Int,
    val grossUsd: Double,
    val leonardShareUsd: Double,
    val anikaShareUsd: Double,
    val googlePlatformShareUsd: Double = 0.0
)

data class ProjectionSummary(
    val totalAssetsCount: Int,
    val anchoredAssetsCount: Int,
    val totalCapitalizedUsd: Double,
    val totalTokenValueUsd: Double,
    val monthlyGrossBaselineUsd: Double,
    val annualizedRunRateUsd: Double,
    val twelveMonthCompoundedUsd: Double,
    val leonardAnnualSplitUsd: Double,
    val anikaAnnualSplitUsd: Double,
    val googlePlatformAnnualSplitUsd: Double = 0.0,
    val activeTier: SplitTier = SplitAgreementEngine.TIER_SOVEREIGN_DUAL,
    val monthlySchedule: List<MonthlyProjectionPoint> = emptyList()
)

object RoyaltyProjectionEngine {
    const val MONTHLY_YIELD_RATE = 0.015
    const val MONTHLY_COMPOUND_GROWTH = 0.04
    const val ROYALTY_SPLIT_RATIO = 0.50

    fun compute(
        assets: List<AssetEntity>,
        tier: SplitTier = SplitAgreementEngine.TIER_SOVEREIGN_DUAL
    ): ProjectionSummary {
        val totalCap = assets.sumOf { it.valuationUsd }
        val totalTok = assets.sumOf { it.tokenValueUsd }
        val anchored = assets.count { it.isAnchored }
        val monthlyBaseline = totalCap * MONTHLY_YIELD_RATE
        val annualizedRunRate = monthlyBaseline * 12.0

        val lFrac = tier.leonardPct / 100.0
        val aFrac = tier.anikaPct / 100.0
        val gFrac = tier.googlePlatformPct / 100.0

        val schedule = (1..12).map { month ->
            val factor = (1.0 + MONTHLY_COMPOUND_GROWTH).pow(month - 1)
            val gross = monthlyBaseline * factor
            MonthlyProjectionPoint(
                monthIndex = month,
                grossUsd = gross,
                leonardShareUsd = gross * lFrac,
                anikaShareUsd = gross * aFrac,
                googlePlatformShareUsd = gross * gFrac
            )
        }
        val compoundedTotal = schedule.sumOf { it.grossUsd }
        return ProjectionSummary(
            totalAssetsCount = assets.size,
            anchoredAssetsCount = anchored,
            totalCapitalizedUsd = totalCap,
            totalTokenValueUsd = totalTok,
            monthlyGrossBaselineUsd = monthlyBaseline,
            annualizedRunRateUsd = annualizedRunRate,
            twelveMonthCompoundedUsd = compoundedTotal,
            leonardAnnualSplitUsd = compoundedTotal * lFrac,
            anikaAnnualSplitUsd = compoundedTotal * aFrac,
            googlePlatformAnnualSplitUsd = compoundedTotal * gFrac,
            activeTier = tier,
            monthlySchedule = schedule
        )
    }
}

object FounderSovereignPresets {
    fun buildPresetAssets(): List<AssetEntity> {
        data class Seed(
            val title: String,
            val category: String,
            val valuationUsd: Double,
            val symbol: String,
            val supply: Double,
            val unitPrice: Double
        )
        val seeds = listOf(
            Seed(
                title = "2024 Lamborghini Huracan Sterrato (€298,000)",
                category = "Luxury Fleet Asset",
                valuationUsd = 325_000.0,
                symbol = "LAMBO-ST",
                supply = 1_000.0,
                unitPrice = 325.0
            ),
            Seed(
                title = "Anika Master Catalog (ISRC US-ANI-26-00401)",
                category = "Music IP & Royalties",
                valuationUsd = 450_000.0,
                symbol = "ANIKA-IP",
                supply = 10_000.0,
                unitPrice = 45.0
            ),
            Seed(
                title = "Garcia Holdings Elk Plain Reserve",
                category = "Real Estate & Treasury",
                valuationUsd = 680_000.0,
                symbol = "GH-ELK",
                supply = 6_800.0,
                unitPrice = 100.0
            ),
            Seed(
                title = "GUA Smart Factory IP Engine v1",
                category = "Software & Protocol IP",
                valuationUsd = 275_000.0,
                symbol = "GUA-ENG",
                supply = 5_500.0,
                unitPrice = 50.0
            ),
            Seed(
                title = "Jumpstr Distribution Rights (UPC 840294109825)",
                category = "Publishing & Licensing",
                valuationUsd = 190_000.0,
                symbol = "JMP-840",
                supply = 3_800.0,
                unitPrice = 50.0
            )
        )
        val now = System.currentTimeMillis()
        return seeds.mapIndexed { idx, s ->
            val tokenVal = s.supply * s.unitPrice
            AssetEntity(
                title = s.title,
                category = s.category,
                valuationUsd = s.valuationUsd,
                tokenSymbol = s.symbol,
                tokenSupply = s.supply,
                tokenUnitPriceUsd = s.unitPrice,
                tokenValueUsd = tokenVal,
                sha256Digest = AssetDigestUtils.computeAssetDigest(
                    s.title, s.symbol, s.supply, s.unitPrice, s.valuationUsd
                ),
                isAnchored = false,
                createdAt = now - (idx * 1_000L)
            )
        }
    }
}
