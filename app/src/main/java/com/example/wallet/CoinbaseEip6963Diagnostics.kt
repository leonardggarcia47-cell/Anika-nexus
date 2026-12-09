package com.example.wallet

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.domain.AnikaConstants
import com.example.domain.CoinbaseWalletLinks
import java.util.concurrent.atomic.AtomicLong

enum class Eip6963EventType(val protocolName: String) {
    REQUEST_PROVIDER("eip6963:requestProvider"),
    ANNOUNCE_PROVIDER("eip6963:announceProvider"),
    ACCOUNTS_CHANGED("accountsChanged"),
    CHAIN_CHANGED("chainChanged"),
    CONNECT("connect"),
    DISCONNECT("disconnect"),
    SDK_ACCOUNT_SYNC("sdk:accountSync"),
    ADDRESS_MISMATCH("diagnostic:addressMismatch")
}

data class Eip6963ProviderInfo(
    val uuid: String,
    val name: String,
    val rdns: String,
    val transport: String,
    val isInstalledOnDevice: Boolean
)

data class Eip6963ProviderEventLog(
    val id: Long,
    val timestampMs: Long,
    val eventType: Eip6963EventType,
    val providerRdns: String,
    val detail: String,
    val chainIdHex: String = "0x2105", // 8453
    val accountAddress: String? = null
)

enum class CoinbaseConnectionStatus(val label: String) {
    CONNECTED_READY("CONNECTED & READY"),
    INSTALLED_AWAITING_SESSION("INSTALLED · AWAITING SESSION"),
    NOT_INSTALLED_WEB_BRIDGE("APP NOT INSTALLED · DAPP BRIDGE READY"),
    RPC_DEGRADED("RPC DEGRADED · CHECK BASE 8453")
}

enum class AccountMatchStatus(val label: String) {
    MATCH("CONFIRMED MATCH"),
    MISMATCH("MISMATCH DETECTED"),
    SDK_NOT_CONNECTED("NO SDK ADDRESS"),
    INVALID_UI_ADDRESS("INVALID UI ADDRESS")
}

data class WalletSdkDiagnosticState(
    val coinbaseStatus: CoinbaseConnectionStatus = CoinbaseConnectionStatus.NOT_INSTALLED_WEB_BRIDGE,
    val coinbaseInstalled: Boolean = false,
    val coinbasePackageName: String? = null,
    val coinbaseVersionName: String? = null,
    val canResolveDeepLink: Boolean = false,
    val baseRpcReachable: Boolean = false,
    val activeChainId: Long = AnikaConstants.BASE_CHAIN_ID,
    val uiActiveAccount: String = AnikaConstants.FOUNDER_WALLET_ADDRESS,
    val sdkReportedAddress: String? = null,
    val sdkSourceLabel: String = "No active SDK session",
    val matchStatus: AccountMatchStatus = AccountMatchStatus.SDK_NOT_CONNECTED,
    val announcedProviders: List<Eip6963ProviderInfo> = emptyList(),
    val eventLogs: List<Eip6963ProviderEventLog> = emptyList(),
    val lastCheckedAtMs: Long? = null,
    val isProbing: Boolean = false
)

object SdkAccountMatcher {
    private val EVM_ADDRESS_REGEX = Regex("^0[xX][0-9a-fA-F]{40}$")

    fun isValidEvmAddress(address: String?): Boolean {
        val trimmed = address?.trim().orEmpty()
        return EVM_ADDRESS_REGEX.matches(trimmed)
    }

    fun evaluateAccountMatch(uiAddress: String, sdkAddress: String?): AccountMatchStatus {
        val cleanUi = uiAddress.trim()
        if (!isValidEvmAddress(cleanUi)) {
            return AccountMatchStatus.INVALID_UI_ADDRESS
        }
        val cleanSdk = sdkAddress?.trim().orEmpty()
        if (cleanSdk.isEmpty()) {
            return AccountMatchStatus.SDK_NOT_CONNECTED
        }
        if (!isValidEvmAddress(cleanSdk)) {
            return AccountMatchStatus.MISMATCH
        }
        return if (cleanUi.equals(cleanSdk, ignoreCase = true)) {
            AccountMatchStatus.MATCH
        } else {
            AccountMatchStatus.MISMATCH
        }
    }
}

object CoinbaseEip6963Probe {
    private val eventIdCounter = AtomicLong(1L)
    private const val COINBASE_PACKAGE_PRIMARY = "org.toshi"
    private const val COINBASE_PACKAGE_ALT = "com.coinbase.wallet"
    private const val METAMASK_PACKAGE = "io.metamask"

    const val COINBASE_RDNS = "com.coinbase.wallet"
    const val WEB3J_SIGNER_RDNS = "com.anikanexus.web3j"
    const val METAMASK_RDNS = "io.metamask"

    fun nextEvent(
        eventType: Eip6963EventType,
        providerRdns: String,
        detail: String,
        accountAddress: String? = null,
        chainId: Long = AnikaConstants.BASE_CHAIN_ID
    ): Eip6963ProviderEventLog {
        return Eip6963ProviderEventLog(
            id = eventIdCounter.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            eventType = eventType,
            providerRdns = providerRdns,
            detail = detail,
            chainIdHex = "0x" + chainId.toString(16),
            accountAddress = accountAddress
        )
    }

    fun probeDeviceEnvironment(
        context: Context,
        uiActiveAccount: String,
        coinbaseSessionAddress: String?,
        nativeSignerAddress: String?,
        baseRpcReachable: Boolean,
        activeChainId: Long = AnikaConstants.BASE_CHAIN_ID,
        externalConnectedAddress: String? = null
    ): ProbeOutput {
        val pm = context.packageManager
        val cbInfo = findPackageVersion(pm, COINBASE_PACKAGE_PRIMARY)
            ?: findPackageVersion(pm, COINBASE_PACKAGE_ALT)
        val mmInfo = findPackageVersion(pm, METAMASK_PACKAGE)

        val deepLinkIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(CoinbaseWalletLinks.buildCoinbaseDappDeepLink())
        )
        val eip681Intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(CoinbaseWalletLinks.buildProtocolBroadcastEip681())
        )
        val canResolveDeepLink = canResolveIntent(pm, deepLinkIntent) || canResolveIntent(pm, eip681Intent)

        val events = mutableListOf<Eip6963ProviderEventLog>()
        events.add(
            nextEvent(
                eventType = Eip6963EventType.REQUEST_PROVIDER,
                providerRdns = "eip6963:window",
                detail = "Dispatched EIP-6963 provider discovery probe (chainId=0x${activeChainId.toString(16)})"
            )
        )

        val providers = mutableListOf<Eip6963ProviderInfo>()

        if (cbInfo != null || canResolveDeepLink) {
            val info = Eip6963ProviderInfo(
                uuid = "fd20dc42-6b92-47d6-8906-1114f14a5634",
                name = "Coinbase Wallet",
                rdns = COINBASE_RDNS,
                transport = if (cbInfo != null) "Android Package (${cbInfo.first}) + EIP-681" else "dApp Deep-Link Bridge",
                isInstalledOnDevice = cbInfo != null
            )
            providers.add(info)
            events.add(
                nextEvent(
                    eventType = Eip6963EventType.ANNOUNCE_PROVIDER,
                    providerRdns = COINBASE_RDNS,
                    detail = if (cbInfo != null) {
                        "Announced Coinbase Wallet v${cbInfo.second} (${cbInfo.first})"
                    } else {
                        "Announced Coinbase Wallet web bridge (go.cb-w.com); native APK not installed"
                    },
                    accountAddress = coinbaseSessionAddress
                )
            )
        }

        if (!nativeSignerAddress.isNullOrBlank()) {
            val info = Eip6963ProviderInfo(
                uuid = "a149c0de-8453-4b45-9e01-94f1a95d6f2c",
                name = "Anika Web3j Signer SDK",
                rdns = WEB3J_SIGNER_RDNS,
                transport = "In-Process Web3j RawTransactionManager",
                isInstalledOnDevice = true
            )
            providers.add(info)
            events.add(
                nextEvent(
                    eventType = Eip6963EventType.ANNOUNCE_PROVIDER,
                    providerRdns = WEB3J_SIGNER_RDNS,
                    detail = "Announced active Web3j signer credentials (${nativeSignerAddress.take(10)}...)",
                    accountAddress = nativeSignerAddress
                )
            )
        }

        if (mmInfo != null) {
            providers.add(
                Eip6963ProviderInfo(
                    uuid = "d512f8a1-33c4-4c91-9b7a-81e30b2c5e11",
                    name = "MetaMask Mobile",
                    rdns = METAMASK_RDNS,
                    transport = "Android Package (${mmInfo.first})",
                    isInstalledOnDevice = true
                )
            )
            events.add(
                nextEvent(
                    eventType = Eip6963EventType.ANNOUNCE_PROVIDER,
                    providerRdns = METAMASK_RDNS,
                    detail = "Announced MetaMask v${mmInfo.second} (${mmInfo.first})"
                )
            )
        }

        val resolvedSdkAddress: String?
        val sdkSourceLabel: String
        val resolvedProviderRdns: String
        when {
            !coinbaseSessionAddress.isNullOrBlank() && SdkAccountMatcher.isValidEvmAddress(coinbaseSessionAddress) -> {
                resolvedSdkAddress = BaseMainnetWalletActivator.normalizeAndChecksumAddress(coinbaseSessionAddress)
                    .getOrDefault(coinbaseSessionAddress.trim())
                sdkSourceLabel = "Coinbase Wallet Callback ($COINBASE_RDNS)"
                resolvedProviderRdns = COINBASE_RDNS
            }
            !nativeSignerAddress.isNullOrBlank() && SdkAccountMatcher.isValidEvmAddress(nativeSignerAddress) -> {
                resolvedSdkAddress = BaseMainnetWalletActivator.normalizeAndChecksumAddress(nativeSignerAddress)
                    .getOrDefault(nativeSignerAddress.trim())
                sdkSourceLabel = "Web3j Signer SDK ($WEB3J_SIGNER_RDNS)"
                resolvedProviderRdns = WEB3J_SIGNER_RDNS
            }
            !externalConnectedAddress.isNullOrBlank() && SdkAccountMatcher.isValidEvmAddress(externalConnectedAddress) -> {
                resolvedSdkAddress = BaseMainnetWalletActivator.normalizeAndChecksumAddress(externalConnectedAddress)
                    .getOrDefault(externalConnectedAddress.trim())
                sdkSourceLabel = "Connected External Wallet ($COINBASE_RDNS)"
                resolvedProviderRdns = COINBASE_RDNS
            }
            else -> {
                resolvedSdkAddress = null
                sdkSourceLabel = "No active Coinbase callback or Web3j SDK signer loaded"
                resolvedProviderRdns = COINBASE_RDNS
            }
        }

        val matchStatus = SdkAccountMatcher.evaluateAccountMatch(uiActiveAccount, resolvedSdkAddress)

        if (resolvedSdkAddress != null) {
            events.add(
                nextEvent(
                    eventType = Eip6963EventType.ACCOUNTS_CHANGED,
                    providerRdns = resolvedProviderRdns,
                    detail = "SDK reported active account $resolvedSdkAddress (status=${matchStatus.label})",
                    accountAddress = resolvedSdkAddress
                )
            )
        }
        if (matchStatus == AccountMatchStatus.MISMATCH) {
            events.add(
                nextEvent(
                    eventType = Eip6963EventType.ADDRESS_MISMATCH,
                    providerRdns = resolvedProviderRdns,
                    detail = "Mismatch: UI=${uiActiveAccount.trim()} vs SDK=$resolvedSdkAddress",
                    accountAddress = resolvedSdkAddress
                )
            )
        }
        events.add(
            nextEvent(
                eventType = if (baseRpcReachable) Eip6963EventType.CHAIN_CHANGED else Eip6963EventType.DISCONNECT,
                providerRdns = COINBASE_RDNS,
                detail = if (baseRpcReachable) {
                    "Base Mainnet RPC reachable on chain 0x${activeChainId.toString(16)} ($activeChainId)"
                } else {
                    "Base Mainnet RPC unreachable during diagnostic probe"
                },
                chainId = activeChainId
            )
        )

        val hasCoinbaseCallback = !coinbaseSessionAddress.isNullOrBlank() &&
            SdkAccountMatcher.isValidEvmAddress(coinbaseSessionAddress)
        val connectionStatus = when {
            !baseRpcReachable && resolvedSdkAddress == null -> CoinbaseConnectionStatus.RPC_DEGRADED
            hasCoinbaseCallback -> CoinbaseConnectionStatus.CONNECTED_READY
            !nativeSignerAddress.isNullOrBlank() && baseRpcReachable -> CoinbaseConnectionStatus.CONNECTED_READY
            !externalConnectedAddress.isNullOrBlank() && baseRpcReachable -> CoinbaseConnectionStatus.CONNECTED_READY
            cbInfo != null -> CoinbaseConnectionStatus.INSTALLED_AWAITING_SESSION
            else -> CoinbaseConnectionStatus.NOT_INSTALLED_WEB_BRIDGE
        }

        return ProbeOutput(
            coinbaseStatus = connectionStatus,
            coinbaseInstalled = cbInfo != null,
            coinbasePackageName = cbInfo?.first,
            coinbaseVersionName = cbInfo?.second,
            canResolveDeepLink = canResolveDeepLink,
            sdkReportedAddress = resolvedSdkAddress,
            sdkSourceLabel = sdkSourceLabel,
            matchStatus = matchStatus,
            announcedProviders = providers,
            emittedEvents = events
        )
    }

    private fun findPackageVersion(pm: PackageManager, pkg: String): Pair<String, String>? {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
            }
            Pair(pkg, info.versionName ?: "installed")
        } catch (_: Exception) {
            null
        }
    }

    private fun canResolveIntent(pm: PackageManager, intent: Intent): Boolean {
        return try {
            val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            list.isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    data class ProbeOutput(
        val coinbaseStatus: CoinbaseConnectionStatus,
        val coinbaseInstalled: Boolean,
        val coinbasePackageName: String?,
        val coinbaseVersionName: String?,
        val canResolveDeepLink: Boolean,
        val sdkReportedAddress: String?,
        val sdkSourceLabel: String,
        val matchStatus: AccountMatchStatus,
        val announcedProviders: List<Eip6963ProviderInfo>,
        val emittedEvents: List<Eip6963ProviderEventLog>
    )
}
