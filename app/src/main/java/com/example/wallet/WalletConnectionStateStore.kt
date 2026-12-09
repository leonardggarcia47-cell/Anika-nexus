package com.example.wallet

import android.content.Context
import com.example.domain.AnikaConstants
import com.example.network.WalletChainSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Identifies how the currently linked public wallet address was supplied.
 * Private keys and seed phrases are NEVER held or persisted by this store.
 */
enum class WalletProviderSource(val label: String) {
    NONE("No active wallet provider session"),
    COINBASE_CALLBACK("Coinbase Wallet Callback (com.coinbase.wallet)"),
    EXTERNAL_WATCH_ONLY("External Wallet (Watch-Only / EIP-191)"),
    EMBEDDED_KEYSTORE("Embedded Keystore Signer (AES-256-GCM)"),
    NATIVE_WEB3J_SIGNER("Web3j Signer SDK (com.anikanexus.web3j)")
}

/**
 * Process-wide synchronous wallet connection state shared across MainActivity,
 * AnikaViewModel, MainnetExecutionViewModel, and every Compose workspace.
 */
data class SharedWalletSession(
    val activeAddress: String = AnikaConstants.FOUNDER_WALLET_ADDRESS,
    val connectedProviderAddress: String? = null,
    val providerSource: WalletProviderSource = WalletProviderSource.NONE,
    val chainId: Long = AnikaConstants.BASE_CHAIN_ID,
    val rpcSnapshot: WalletChainSnapshot? = null,
    val revision: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val coinbaseSessionAddress: String?
        get() = connectedProviderAddress?.takeIf { providerSource == WalletProviderSource.COINBASE_CALLBACK }

    val externalConnectedAddress: String?
        get() = connectedProviderAddress?.takeIf {
            providerSource == WalletProviderSource.COINBASE_CALLBACK ||
                providerSource == WalletProviderSource.EXTERNAL_WATCH_ONLY
        }

    val isProviderConnected: Boolean
        get() = !connectedProviderAddress.isNullOrBlank() && providerSource != WalletProviderSource.NONE

    val snapshotMatchesActiveAddress: Boolean
        get() = rpcSnapshot != null && rpcSnapshot.address.equals(activeAddress.trim(), ignoreCase = true)
}

/**
 * Thread-safe singleton backing synchronous wallet address updates across all ViewModels.
 * Tracks a monotonic [revision] counter so slow/out-of-order RPC snapshots or EIP-6963
 * diagnostic probes cannot overwrite a newer wallet connection or display stale balances.
 */
object WalletConnectionStateStore {
    private const val PREFS_NAME = "anika_wallet_session_state"
    private const val KEY_ACTIVE_ADDRESS = "active_address"
    private const val KEY_PROVIDER_ADDRESS = "connected_provider_address"
    private const val KEY_PROVIDER_SOURCE = "provider_source"
    private const val KEY_CHAIN_ID = "chain_id"

    private val revisionCounter = AtomicLong(0L)
    private val _session = MutableStateFlow(SharedWalletSession())
    val session: StateFlow<SharedWalletSession> = _session.asStateFlow()

    @Volatile
    private var restoredFromPrefs = false

    fun currentRevision(): Long = revisionCounter.get()

    /**
     * Restores the last user-authorized public wallet session (Coinbase callback or external
     * watch-only address) on cold launch. Never restores private keys or marks locked local
     * signers as active. Does NOT overwrite a newer session already committed in this process
     * (for example, a cold-launch Coinbase callback deep link processed in MainActivity.onCreate).
     */
    @Synchronized
    fun restorePersistedSession(context: Context): SharedWalletSession {
        if (restoredFromPrefs || revisionCounter.get() > 0L) {
            restoredFromPrefs = true
            return _session.value
        }
        restoredFromPrefs = true
        val prefs = runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }.getOrNull() ?: return _session.value

        val savedActive = prefs.getString(KEY_ACTIVE_ADDRESS, null)
            ?.let { BaseMainnetWalletActivator.normalizeAndChecksumAddress(it).getOrNull() }
        val savedProvider = prefs.getString(KEY_PROVIDER_ADDRESS, null)
            ?.let { BaseMainnetWalletActivator.normalizeAndChecksumAddress(it).getOrNull() }
        val savedSource = prefs.getString(KEY_PROVIDER_SOURCE, null)
            ?.let { raw -> runCatching { WalletProviderSource.valueOf(raw) }.getOrNull() }
            ?: WalletProviderSource.NONE
        val savedChainId = prefs.getLong(KEY_CHAIN_ID, AnikaConstants.BASE_CHAIN_ID)

        // Only restore non-custodial public references; local signers remain locked until unlocked.
        val restorableSource = when (savedSource) {
            WalletProviderSource.COINBASE_CALLBACK,
            WalletProviderSource.EXTERNAL_WATCH_ONLY -> if (savedProvider != null) savedSource else WalletProviderSource.NONE
            else -> WalletProviderSource.NONE
        }
        val restorableProvider = if (restorableSource != WalletProviderSource.NONE) savedProvider else null
        val targetActive = restorableProvider ?: savedActive ?: AnikaConstants.FOUNDER_WALLET_ADDRESS

        val rev = revisionCounter.incrementAndGet()
        val restored = SharedWalletSession(
            activeAddress = targetActive,
            connectedProviderAddress = restorableProvider,
            providerSource = restorableSource,
            chainId = savedChainId,
            rpcSnapshot = null,
            revision = rev,
            updatedAtMillis = System.currentTimeMillis()
        )
        _session.value = restored
        return restored
    }

    fun onCoinbaseCallbackConnected(
        rawAddress: String,
        context: Context? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<SharedWalletSession> {
        val checksum = BaseMainnetWalletActivator.normalizeAndChecksumAddress(rawAddress)
            .getOrElse { return Result.failure(it) }
        val rev = revisionCounter.incrementAndGet()
        var updated = _session.value
        _session.update { cur ->
            val keepSnap = cur.rpcSnapshot?.takeIf { it.address.equals(checksum, ignoreCase = true) }
            cur.copy(
                activeAddress = checksum,
                connectedProviderAddress = checksum,
                providerSource = WalletProviderSource.COINBASE_CALLBACK,
                chainId = AnikaConstants.BASE_CHAIN_ID,
                rpcSnapshot = keepSnap,
                revision = rev,
                updatedAtMillis = nowMillis
            ).also { updated = it }
        }
        context?.let { persistPublicSession(it, updated) }
        return Result.success(updated)
    }

    fun onExternalAddressConnected(
        rawAddress: String,
        context: Context? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<SharedWalletSession> {
        val checksum = BaseMainnetWalletActivator.normalizeAndChecksumAddress(rawAddress)
            .getOrElse { return Result.failure(it) }
        val rev = revisionCounter.incrementAndGet()
        var updated = _session.value
        _session.update { cur ->
            val keepSnap = cur.rpcSnapshot?.takeIf { it.address.equals(checksum, ignoreCase = true) }
            cur.copy(
                activeAddress = checksum,
                connectedProviderAddress = checksum,
                providerSource = WalletProviderSource.EXTERNAL_WATCH_ONLY,
                chainId = AnikaConstants.BASE_CHAIN_ID,
                rpcSnapshot = keepSnap,
                revision = rev,
                updatedAtMillis = nowMillis
            ).also { updated = it }
        }
        context?.let { persistPublicSession(it, updated) }
        return Result.success(updated)
    }

    fun onLocalSignerActivated(
        rawAddress: String,
        source: WalletProviderSource = WalletProviderSource.EMBEDDED_KEYSTORE,
        context: Context? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<SharedWalletSession> {
        val checksum = BaseMainnetWalletActivator.normalizeAndChecksumAddress(rawAddress)
            .getOrElse { return Result.failure(it) }
        val rev = revisionCounter.incrementAndGet()
        var updated = _session.value
        _session.update { cur ->
            val keepSnap = cur.rpcSnapshot?.takeIf { it.address.equals(checksum, ignoreCase = true) }
            cur.copy(
                activeAddress = checksum,
                connectedProviderAddress = checksum,
                providerSource = source,
                chainId = AnikaConstants.BASE_CHAIN_ID,
                rpcSnapshot = keepSnap,
                revision = rev,
                updatedAtMillis = nowMillis
            ).also { updated = it }
        }
        context?.let { persistPublicSession(it, updated) }
        return Result.success(updated)
    }

    /**
     * Reflects a manual UI wallet address edit while preserving [connectedProviderAddress]
     * so AccountMatchStatus.MISMATCH stays accurate until the user re-syncs or reconnects.
     */
    fun onUiAddressEdited(
        rawAddress: String,
        nowMillis: Long = System.currentTimeMillis()
    ): SharedWalletSession {
        val trimmed = rawAddress.trim()
        val normalized = BaseMainnetWalletActivator.normalizeAndChecksumAddress(trimmed).getOrDefault(trimmed)
        val rev = revisionCounter.incrementAndGet()
        var updated = _session.value
        _session.update { cur ->
            val sameAddress = cur.activeAddress.equals(normalized, ignoreCase = true)
            val keepSnap = if (sameAddress) cur.rpcSnapshot else null
            cur.copy(
                activeAddress = normalized,
                rpcSnapshot = keepSnap,
                revision = rev,
                updatedAtMillis = nowMillis
            ).also { updated = it }
        }
        return updated
    }

    /**
     * Commits an RPC balance/nonce snapshot ONLY if it matches the currently active address
     * and was started at or after the latest address change revision.
     */
    fun onRpcSnapshotFetched(
        expectedRevision: Long,
        snapshot: WalletChainSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val normalizedSnapAddr = BaseMainnetWalletActivator.normalizeAndChecksumAddress(snapshot.address)
            .getOrDefault(snapshot.address.trim())
        val normalizedSnap = snapshot.copy(address = normalizedSnapAddr)
        var accepted = false
        _session.update { cur ->
            val addressStillMatches = cur.activeAddress.equals(normalizedSnapAddr, ignoreCase = true)
            val revisionStillCurrent = cur.revision == expectedRevision ||
                (addressStillMatches && cur.rpcSnapshot == null)
            if (addressStillMatches && revisionStillCurrent) {
                accepted = true
                cur.copy(
                    rpcSnapshot = normalizedSnap,
                    chainId = normalizedSnap.chainId,
                    updatedAtMillis = nowMillis
                )
            } else {
                cur
            }
        }
        return accepted
    }

    fun onDisconnected(
        context: Context? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): SharedWalletSession {
        val rev = revisionCounter.incrementAndGet()
        var updated = _session.value
        _session.update { cur ->
            cur.copy(
                connectedProviderAddress = null,
                providerSource = WalletProviderSource.NONE,
                rpcSnapshot = null,
                revision = rev,
                updatedAtMillis = nowMillis
            ).also { updated = it }
        }
        context?.let { clearPersistedSession(it) }
        return updated
    }

    private fun persistPublicSession(context: Context, state: SharedWalletSession) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_ACTIVE_ADDRESS, state.activeAddress)
                .apply {
                    if (state.providerSource == WalletProviderSource.COINBASE_CALLBACK ||
                        state.providerSource == WalletProviderSource.EXTERNAL_WATCH_ONLY
                    ) {
                        putString(KEY_PROVIDER_ADDRESS, state.connectedProviderAddress)
                        putString(KEY_PROVIDER_SOURCE, state.providerSource.name)
                    } else {
                        remove(KEY_PROVIDER_ADDRESS)
                        putString(KEY_PROVIDER_SOURCE, WalletProviderSource.NONE.name)
                    }
                }
                .putLong(KEY_CHAIN_ID, state.chainId)
                .apply()
        }
    }

    private fun clearPersistedSession(context: Context) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .remove(KEY_PROVIDER_ADDRESS)
                .putString(KEY_PROVIDER_SOURCE, WalletProviderSource.NONE.name)
                .apply()
        }
    }

    internal fun resetForTesting() {
        restoredFromPrefs = false
        revisionCounter.set(0L)
        _session.value = SharedWalletSession()
    }
}

/**
 * Pure-JVM parser for Coinbase Wallet and external wallet callback deep links.
 * Supports query parameters, URI fragments (#address=0x...), path segments (/0x...),
 * comma-separated accounts lists, and JSON-encoded payload fields (result/data/p).
 * Returns an EIP-55 checksummed EVM address when valid, or null otherwise.
 */
object CoinbaseCallbackUriParser {
    private val SUPPORTED_SCHEMES = setOf("anikanexus", "anikainc", "coinbase", "cbwallet")
    private val DIRECT_PARAM_KEYS = listOf(
        "address",
        "account",
        "selectedaddress",
        "wallet",
        "wallet_address",
        "cb_address",
        "public_address",
        "target",
        "accounts"
    )
    private val EMBEDDED_PAYLOAD_KEYS = listOf("result", "data", "p", "payload", "response")
    private val INLINE_EVM_ADDRESS_REGEX = Regex("\\b0[xX][0-9a-fA-F]{40}\\b")

    fun isSupportedCallbackScheme(scheme: String?): Boolean =
        scheme?.trim()?.lowercase(Locale.US) in SUPPORTED_SCHEMES

    fun extractAddressFromUriString(rawUri: String?): String? {
        val text = rawUri?.trim().orEmpty()
        if (text.isEmpty()) return null
        val uri = runCatching { URI(text) }.getOrNull() ?: return null
        if (!isSupportedCallbackScheme(uri.scheme)) return null

        val params = LinkedHashMap<String, String>()
        parseKeyValuePairs(uri.rawQuery, params)
        parseKeyValuePairs(uri.rawFragment, params)

        // 1. Direct query / fragment parameter lookup
        for (key in DIRECT_PARAM_KEYS) {
            val candidate = params[key] ?: continue
            extractFirstChecksumAddress(candidate)?.let { return it }
        }

        // 2. Last / any path segment matching a 42-char 0x EVM address
        val pathSegments = uri.rawPath?.split('/')?.filter { it.isNotBlank() }.orEmpty()
        for (seg in pathSegments.asReversed()) {
            val decoded = decodeUrlComponent(seg)
            BaseMainnetWalletActivator.normalizeAndChecksumAddress(decoded).getOrNull()?.let { return it }
        }

        // 3. JSON / encoded callback payload parameters (result, data, p, payload, response)
        for (key in EMBEDDED_PAYLOAD_KEYS) {
            val rawPayload = params[key] ?: continue
            extractFirstChecksumAddress(rawPayload)?.let { return it }
        }

        return null
    }

    fun extractFirstChecksumAddress(rawValue: String?): String? {
        val text = rawValue?.trim().orEmpty()
        if (text.isEmpty()) return null
        BaseMainnetWalletActivator.normalizeAndChecksumAddress(text).getOrNull()?.let { return it }
        val match = INLINE_EVM_ADDRESS_REGEX.find(text)?.value ?: return null
        return BaseMainnetWalletActivator.normalizeAndChecksumAddress(match).getOrNull()
    }

    private fun parseKeyValuePairs(raw: String?, out: MutableMap<String, String>) {
        if (raw.isNullOrBlank()) return
        raw.split('&').forEach { pair ->
            if (pair.isBlank()) return@forEach
            val eqIdx = pair.indexOf('=')
            val key = decodeUrlComponent(if (eqIdx >= 0) pair.substring(0, eqIdx) else pair)
                .trim()
                .lowercase(Locale.US)
            val value = if (eqIdx >= 0) decodeUrlComponent(pair.substring(eqIdx + 1)).trim() else ""
            if (key.isNotEmpty() && value.isNotEmpty() && key !in out) {
                out[key] = value
            }
        }
    }

    private fun decodeUrlComponent(raw: String): String =
        runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
}
