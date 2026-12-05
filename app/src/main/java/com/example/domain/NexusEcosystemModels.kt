package com.example.domain

import org.json.JSONObject
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class EcosystemScope(val label: String) {
    LIVE_DEVICE_PROBE("LIVE ON ANDROID"),
    DEVICE_INTENT_HANDOFF("DEVICE HANDOFF"),
    WORKSPACE_AGENT("WORKSPACE AGENT"),
    NEEDS_OWNER("NEEDS LEONARD")
}

enum class ProbeStatus(val label: String) {
    IDLE("READY"),
    PROBING("PROBING"),
    LIVE("LIVE"),
    DEGRADED("DEGRADED"),
    UNREACHABLE("UNREACHABLE"),
    HANDOFF_READY("HANDOFF"),
    WORKSPACE_ONLY("WORKSPACE"),
    NEEDS_OWNER("ACTION REQ")
}

enum class EcosystemFilter(val label: String) {
    ALL("All"),
    LIVE_PROBES("Live Probes"),
    HANDOFFS("Handoffs"),
    WORKSPACE("Workspace"),
    NEEDS_OWNER("Needs Leonard")
}

enum class HandoffAction {
    NONE,
    GMAIL_APP,
    CALENDAR_APP,
    CONTACTS_APP,
    BASE_WALLET_SCREEN,
    BASE_DEV_SCREEN,
    PLAY_STORE_SEARCH,
    WEB3_TOOLS_SCREEN,
    VERIFIER_SCREEN
}

data class EcosystemConnectionSpec(
    val id: String,
    val title: String,
    val category: String,
    val scope: EcosystemScope,
    val capabilitySummary: String,
    val workspaceRef: String,
    val implementationNote: String,
    val probeUrl: String? = null,
    val handoffAction: HandoffAction = HandoffAction.NONE,
    val handoffLabel: String? = null,
    val authRequirement: String = "No sign-in required"
)

data class ProbeOutcome(
    val connectionId: String,
    val status: ProbeStatus,
    val detail: String,
    val httpCode: Int? = null,
    val latencyMs: Long? = null,
    val checkedAtMs: Long = System.currentTimeMillis()
)

data class CoinMarketQuote(
    val symbol: String,
    val name: String,
    val usdPrice: Double,
    val change24hPct: Double,
    val briefRefPriceUsd: Double,
    val briefRefChange24hPct: Double
)

data class MarketFeedSnapshot(
    val btc: CoinMarketQuote,
    val eth: CoinMarketQuote,
    val sourceLabel: String,
    val latencyMs: Long,
    val fetchedAtMs: Long,
    val httpCode: Int
)

data class BaseAddressLookupResult(
    val address: String,
    val ethBalanceFormatted: String,
    val nonce: Long,
    val bytecodeBytes: Int,
    val isContract: Boolean,
    val endpointUsed: String,
    val latencyMs: Long,
    val checkedAtMs: Long
)

data class ToolchainComponent(
    val name: String,
    val version: String,
    val role: String,
    val runtimeLocation: String
)

data class OwnerActionItem(
    val id: String,
    val title: String,
    val channel: String,
    val reason: String,
    val androidPolicyNote: String
)

data class PublishingTargetResult(
    val id: String,
    val name: String,
    val url: String,
    val status: ProbeStatus,
    val httpCode: Int? = null,
    val latencyMs: Long? = null,
    val detail: String = "Not probed yet"
)

object NexusEcosystemCatalog {
    const val BRIEF_VERIFIED_DATE = "2026-09-18"
    const val STATUS_SCRIPT_PATH = "~/workspace/tools/connections/status.sh"
    const val BASE_MAINNET_RPC = "https://mainnet.base.org"
    const val BASE_SEPOLIA_RPC = "https://sepolia.base.org"
    const val COINGECKO_SIMPLE_PRICE_URL =
        "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd&include_24hr_change=true"
    const val DEFAULT_IPFS_GATEWAY_URL = "https://ipfs.io"
    const val DEFAULT_KUBO_LOCAL_URL = "http://127.0.0.1:5001/api/v0/version"
    const val PLAY_STORE_APPS_URL = "https://play.google.com/store/apps"

    const val BRIEF_BTC_PRICE_USD = 79_926.0
    const val BRIEF_BTC_CHANGE_24H = 4.4
    const val BRIEF_ETH_PRICE_USD = 2_549.0
    const val BRIEF_ETH_CHANGE_24H = 3.7

    private val ADDRESS_REGEX = Regex("^0x[a-fA-F0-9]{40}$")

    val publishingTargets: List<PublishingTargetResult> = listOf(
        PublishingTargetResult("pub_catbox", "Catbox", "https://catbox.moe", ProbeStatus.IDLE),
        PublishingTargetResult("pub_herenow", "here.now", "https://here.now", ProbeStatus.IDLE),
        PublishingTargetResult("pub_brewpage", "Brewpage", "https://brewpage.com", ProbeStatus.IDLE)
    )

    val connections: List<EcosystemConnectionSpec> = listOf(
        EcosystemConnectionSpec(
            id = "chain_rpc",
            title = "Chain Data (Read-Only)",
            category = "Blockchain",
            scope = EcosystemScope.LIVE_DEVICE_PROBE,
            capabilitySummary = "Balances, token info, tx lookup, gas estimates, contract reads, ERC-1155, ENS, GSMC2 post-deploy verifier.",
            workspaceRef = "tools/blockchain/",
            implementationNote = "Live on Android via Base Mainnet (8453) & Sepolia (84532) public JSON-RPC. Zero keys or signing.",
            probeUrl = BASE_MAINNET_RPC,
            handoffAction = HandoffAction.BASE_DEV_SCREEN,
            handoffLabel = "Open Base Dev",
            authRequirement = "Public RPC · Read-only"
        ),
        EcosystemConnectionSpec(
            id = "market_data",
            title = "Market Data (Read-Only)",
            category = "Market",
            scope = EcosystemScope.LIVE_DEVICE_PROBE,
            capabilitySummary = "USD spot price & 24h change for BTC / ETH via CoinGecko with no API key.",
            workspaceRef = "tools/blockchain/price.mjs",
            implementationNote = "Live on Android via CoinGecko keyless simple price endpoint. Brief ref (2026-09-18): BTC $79,926 (+4.4%) / ETH $2,549 (+3.7%).",
            probeUrl = COINGECKO_SIMPLE_PRICE_URL,
            authRequirement = "No key · Read-only"
        ),
        EcosystemConnectionSpec(
            id = "publishing",
            title = "Anonymous HTTPS Publishing",
            category = "Publishing",
            scope = EcosystemScope.LIVE_DEVICE_PROBE,
            capabilitySummary = "Reachability monitoring for catbox.moe, here.now, and brewpage anonymous static hosting.",
            workspaceRef = "tools/connections/status.sh",
            implementationNote = "Live HTTPS HEAD/GET reachability check directly from this Android device.",
            probeUrl = "https://catbox.moe",
            authRequirement = "Anonymous HTTPS"
        ),
        EcosystemConnectionSpec(
            id = "playstore",
            title = "Play Store / Apps Lookup",
            category = "Distribution",
            scope = EcosystemScope.LIVE_DEVICE_PROBE,
            capabilitySummary = "Search listings and inspect full app details without an embedded scraper login.",
            workspaceRef = "tools/playstore/",
            implementationNote = "Live Play Store web reachability probe + zero-permission Play Store listing launcher. APK side-loading omitted for Play compliance.",
            probeUrl = PLAY_STORE_APPS_URL,
            handoffAction = HandoffAction.PLAY_STORE_SEARCH,
            handoffLabel = "Search Play Store",
            authRequirement = "No login required"
        ),
        EcosystemConnectionSpec(
            id = "ipfs",
            title = "IPFS Content Addressing",
            category = "Storage",
            scope = EcosystemScope.LIVE_DEVICE_PROBE,
            capabilitySummary = "Local kubo 0.33.2 daemon pins in workspace plus live public/custom IPFS endpoint probe on Android.",
            workspaceRef = "kubo 0.33.2 daemon",
            implementationNote = "Checks public gateway reachability by default; point to your LAN Kubo API in Live Tools to probe a local node.",
            probeUrl = DEFAULT_IPFS_GATEWAY_URL,
            authRequirement = "Local daemon / Public gateway"
        ),
        EcosystemConnectionSpec(
            id = "android_device",
            title = "Android Device Pairing",
            category = "Device Sync",
            scope = EcosystemScope.LIVE_DEVICE_PROBE,
            capabilitySummary = "On-device hardware profile, network transport, Room storage, and Firebase auth telemetry.",
            workspaceRef = "Android device bridge",
            implementationNote = "Real on-device status verified locally. Notification listener & background location permissions omitted for privacy compliance.",
            authRequirement = "On-device runtime"
        ),
        EcosystemConnectionSpec(
            id = "gmail",
            title = "Gmail",
            category = "Mail",
            scope = EcosystemScope.DEVICE_INTENT_HANDOFF,
            capabilitySummary = "Brief: search, read, draft, send via workspace connector. Android: draft/open via system Gmail handoff.",
            workspaceRef = "NEXUS mail connector",
            implementationNote = "Implemented in workspace agent. On Android, uses zero-permission mailto/app intent so no passwords or OAuth tokens sit in chat.",
            handoffAction = HandoffAction.GMAIL_APP,
            handoffLabel = "Open Mail",
            authRequirement = "System app / OAuth flow"
        ),
        EcosystemConnectionSpec(
            id = "calendars_contacts",
            title = "Calendars & Contacts",
            category = "Productivity",
            scope = EcosystemScope.DEVICE_INTENT_HANDOFF,
            capabilitySummary = "Google & Outlook calendar and contact integration in workspace; Android calendar & contacts app handoff.",
            workspaceRef = "Google & Outlook connectors",
            implementationNote = "Uses standard Android Calendar & Contacts intents without requesting sensitive background read permissions.",
            handoffAction = HandoffAction.CALENDAR_APP,
            handoffLabel = "Open Calendar",
            authRequirement = "System app / OAuth flow"
        ),
        EcosystemConnectionSpec(
            id = "evm_wallets",
            title = "EVM Wallets (External Approval)",
            category = "Blockchain",
            scope = EcosystemScope.DEVICE_INTENT_HANDOFF,
            capabilitySummary = "Injected wallets + Coinbase Wallet SDK v4 (no account needed). Every signature approved in Leonard's wallet.",
            workspaceRef = "EIP-6963 / Coinbase SDK v4",
            implementationNote = "Read-only tools never touch keys or signing. Signatures occur strictly inside Leonard's external wallet app.",
            handoffAction = HandoffAction.BASE_WALLET_SCREEN,
            handoffLabel = "Open Base L2",
            authRequirement = "Owner wallet signature"
        ),
        EcosystemConnectionSpec(
            id = "social_messaging",
            title = "Messenger / Instagram / Threads",
            category = "Messaging",
            scope = EcosystemScope.WORKSPACE_AGENT,
            capabilitySummary = "Read, search, and send through the authenticated NEXUS desktop/workspace agent runtime.",
            workspaceRef = "NEXUS social connector",
            implementationNote = "Workspace agent only (verified 2026-09-18 in brief). Not bundled directly inside this Android APK.",
            authRequirement = "Workspace connect flow"
        ),
        EcosystemConnectionSpec(
            id = "deploy_pipeline",
            title = "Deploy Pipeline",
            category = "Build & Deploy",
            scope = EcosystemScope.WORKSPACE_AGENT,
            capabilitySummary = "Local Hardhat node + headless V1/V2 deploy-page transaction sequences.",
            workspaceRef = "tools/deployer-bridge/",
            implementationNote = "Runs on the desktop workspace host. Android provides read-only pre-flight inspection, calldata encoding, and receipt verification.",
            handoffAction = HandoffAction.VERIFIER_SCREEN,
            handoffLabel = "Tx Verifier",
            authRequirement = "Localhost / Owner approval"
        ),
        EcosystemConnectionSpec(
            id = "solidity_toolchain",
            title = "Solidity Toolchain",
            category = "Build & Deploy",
            scope = EcosystemScope.WORKSPACE_AGENT,
            capabilitySummary = "solc 0.8.30, Hardhat 2.22.18, ethers 6.13.4, OpenZeppelin v5.",
            workspaceRef = "workspace package toolchain",
            implementationNote = "Desktop compiler & test stack recorded from brief. Android hosts local Solidity draft editor & bytecode audit tools.",
            handoffAction = HandoffAction.WEB3_TOOLS_SCREEN,
            handoffLabel = "Web3 Tools",
            authRequirement = "Offline toolchain"
        )
    )

    val toolchain: List<ToolchainComponent> = listOf(
        ToolchainComponent("solc", "0.8.30", "Solidity compiler (GSMC2 ERC-1155 & V1/V2 contracts)", "Workspace host"),
        ToolchainComponent("Hardhat", "2.22.18", "Local EVM node, compile tasks & deploy scripts", "Workspace host"),
        ToolchainComponent("ethers.js", "6.13.4", "ABI encoding, RPC calls & tx sequence tooling", "Workspace host"),
        ToolchainComponent("OpenZeppelin", "v5.x", "Audited ERC-1155, Ownable & access control libs", "Workspace host"),
        ToolchainComponent("IPFS Kubo", "0.33.2", "Local content-addressed node & pin daemon", "Workspace host")
    )

    val ownerActions: List<OwnerActionItem> = listOf(
        OwnerActionItem(
            id = "owner_whatsapp",
            title = "WhatsApp channel linking (in-app)",
            channel = "Messaging",
            reason = "Requires physical QR / in-app device confirmation by Leonard; cannot be completed automatically by an agent.",
            androidPolicyNote = "Complete inside the official WhatsApp linked-devices flow. Never paste pairing codes in chat."
        ),
        OwnerActionItem(
            id = "owner_plaid",
            title = "Plaid provider login (bank accounts)",
            channel = "Financial Link",
            reason = "Requires Leonard's direct interactive institution authentication via Plaid's OAuth flow.",
            androidPolicyNote = "Intentionally excluded from this Android APK (no live bank connections or credential capture; complies with Play Creator Program rules)."
        )
    )

    val governanceRules: List<String> = listOf(
        "Read-only chain tools never touch keys or signing; wallet signatures happen only in Leonard's own wallet, approved by him per signature.",
        "No passwords, API keys, or OAuth codes in chat — service connect flows only.",
        "Technology information only: implemented features are labeled implemented, workspace-only tools are labeled workspace, and roadmap items are labeled roadmap."
    )

    fun isValidEvmAddress(address: String): Boolean = ADDRESS_REGEX.matches(address.trim())

    fun isValidHttpUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase(Locale.US)
        if (!(trimmed.startsWith("https://") || trimmed.startsWith("http://"))) return false
        val afterScheme = trimmed.substringAfter("://")
        return afterScheme.isNotBlank() && !afterScheme.contains(" ")
    }

    fun parseHexToLong(hex: String?): Long? {
        if (hex.isNullOrBlank()) return null
        val cleaned = hex.trim().removePrefix("0x").removePrefix("0X")
        if (cleaned.isEmpty()) return 0L
        return cleaned.toLongOrNull(16)
    }

    fun parseWeiHexToEth(weiHex: String?): BigDecimal? {
        if (weiHex.isNullOrBlank()) return null
        val cleaned = weiHex.trim().removePrefix("0x").removePrefix("0X")
        if (cleaned.isEmpty()) return BigDecimal.ZERO
        return runCatching {
            val wei = BigInteger(cleaned, 16)
            BigDecimal(wei).divide(BigDecimal("1000000000000000000"), 6, RoundingMode.DOWN)
        }.getOrNull()
    }

    fun parseWeiHexToGwei(weiHex: String?): BigDecimal? {
        if (weiHex.isNullOrBlank()) return null
        val cleaned = weiHex.trim().removePrefix("0x").removePrefix("0X")
        if (cleaned.isEmpty()) return BigDecimal.ZERO
        return runCatching {
            val wei = BigInteger(cleaned, 16)
            BigDecimal(wei).divide(BigDecimal("1000000000"), 4, RoundingMode.HALF_UP)
        }.getOrNull()
    }

    fun parseCoinGeckoSimplePriceJson(
        rawJson: String,
        latencyMs: Long,
        httpCode: Int,
        fetchedAtMs: Long = System.currentTimeMillis()
    ): MarketFeedSnapshot? {
        return runCatching {
            val root = JSONObject(rawJson)
            val btcObj = root.getJSONObject("bitcoin")
            val ethObj = root.getJSONObject("ethereum")
            val btcUsd = btcObj.getDouble("usd")
            val btcChange = btcObj.optDouble("usd_24h_change", 0.0)
            val ethUsd = ethObj.getDouble("usd")
            val ethChange = ethObj.optDouble("usd_24h_change", 0.0)
            MarketFeedSnapshot(
                btc = CoinMarketQuote(
                    symbol = "BTC",
                    name = "Bitcoin",
                    usdPrice = btcUsd,
                    change24hPct = btcChange,
                    briefRefPriceUsd = BRIEF_BTC_PRICE_USD,
                    briefRefChange24hPct = BRIEF_BTC_CHANGE_24H
                ),
                eth = CoinMarketQuote(
                    symbol = "ETH",
                    name = "Ethereum",
                    usdPrice = ethUsd,
                    change24hPct = ethChange,
                    briefRefPriceUsd = BRIEF_ETH_PRICE_USD,
                    briefRefChange24hPct = BRIEF_ETH_CHANGE_24H
                ),
                sourceLabel = "CoinGecko Public API (no key)",
                latencyMs = latencyMs,
                fetchedAtMs = fetchedAtMs,
                httpCode = httpCode
            )
        }.getOrNull()
    }

    fun formatStatusShReport(
        outcomes: Map<String, ProbeOutcome>,
        publishingResults: List<PublishingTargetResult>,
        marketFeed: MarketFeedSnapshot?,
        deviceSummary: String,
        generatedAtMs: Long = System.currentTimeMillis()
    ): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date(generatedAtMs))
        val liveCount = outcomes.values.count { it.status == ProbeStatus.LIVE }
        val failCount = outcomes.values.count { it.status == ProbeStatus.UNREACHABLE || it.status == ProbeStatus.DEGRADED }
        val sb = StringBuilder()
        sb.appendLine("# NEXUS Brain — Connection Ecosystem Status Report")
        sb.appendLine("Generated: $ts")
        sb.appendLine("Brief Reference Date: $BRIEF_VERIFIED_DATE")
        sb.appendLine("Workspace Parity Script: $STATUS_SCRIPT_PATH")
        sb.appendLine("Runtime Host: $deviceSummary")
        sb.appendLine("Summary: $liveCount live Android probes · $failCount degraded/unreachable · ${ownerActions.size} manual owner items")
        sb.appendLine("---")
        sb.appendLine("## Connections")
        connections.forEach { spec ->
            val outcome = outcomes[spec.id]
            val badge = outcome?.status?.label ?: when (spec.scope) {
                EcosystemScope.WORKSPACE_AGENT -> ProbeStatus.WORKSPACE_ONLY.label
                EcosystemScope.DEVICE_INTENT_HANDOFF -> ProbeStatus.HANDOFF_READY.label
                EcosystemScope.NEEDS_OWNER -> ProbeStatus.NEEDS_OWNER.label
                EcosystemScope.LIVE_DEVICE_PROBE -> ProbeStatus.IDLE.label
            }
            val latencyStr = outcome?.latencyMs?.let { " (${it}ms)" }.orEmpty()
            val codeStr = outcome?.httpCode?.let { " HTTP $it" }.orEmpty()
            sb.appendLine("[$badge] ${spec.title} — ${spec.scope.label}$codeStr$latencyStr")
            sb.appendLine("  Ref: ${spec.workspaceRef}")
            if (outcome != null) {
                sb.appendLine("  Detail: ${outcome.detail}")
            }
        }
        sb.appendLine()
        sb.appendLine("## Anonymous HTTPS Publishing Targets")
        publishingResults.forEach { pub ->
            val lat = pub.latencyMs?.let { " (${it}ms)" }.orEmpty()
            val code = pub.httpCode?.let { " HTTP $it" }.orEmpty()
            sb.appendLine("- [${pub.status.label}] ${pub.name} (${pub.url})$code$lat — ${pub.detail}")
        }
        sb.appendLine()
        sb.appendLine("## Market Data (Read-Only)")
        if (marketFeed != null) {
            sb.appendLine(
                String.format(
                    Locale.US,
                    "Live CoinGecko: BTC $%,.2f (%+.2f%%) | ETH $%,.2f (%+.2f%%) [%dms]",
                    marketFeed.btc.usdPrice,
                    marketFeed.btc.change24hPct,
                    marketFeed.eth.usdPrice,
                    marketFeed.eth.change24hPct,
                    marketFeed.latencyMs
                )
            )
        } else {
            sb.appendLine("Live CoinGecko: Not fetched in this session.")
        }
        sb.appendLine("Brief Snapshot ($BRIEF_VERIFIED_DATE): BTC \$79,926 (+4.4%) | ETH \$2,549 (+3.7%)")
        sb.appendLine()
        sb.appendLine("## Still Needs Leonard (Manual Only)")
        ownerActions.forEach { item ->
            sb.appendLine("- [PENDING] ${item.title}: ${item.reason}")
        }
        sb.appendLine()
        sb.appendLine("## Ecosystem Rules")
        governanceRules.forEach { rule -> sb.appendLine("- $rule") }
        return sb.toString().trimEnd()
    }
}
