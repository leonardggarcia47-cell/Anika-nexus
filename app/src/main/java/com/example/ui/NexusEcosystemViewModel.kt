package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.BaseAddressLookupResult
import com.example.domain.EcosystemFilter
import com.example.domain.EcosystemScope
import com.example.domain.MarketFeedSnapshot
import com.example.domain.NexusEcosystemCatalog
import com.example.domain.ProbeOutcome
import com.example.domain.ProbeStatus
import com.example.domain.PublishingTargetResult
import com.example.network.NexusEcosystemProbeClient
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NexusEcosystemUiState(
    val isRunningFullSweep: Boolean = false,
    val lastSweepAtMs: Long? = null,
    val lastSweepDurationMs: Long? = null,
    val selectedFilter: EcosystemFilter = EcosystemFilter.ALL,
    val searchQuery: String = "",
    val outcomes: Map<String, ProbeOutcome> = buildInitialOutcomes(),
    val publishingTargets: List<PublishingTargetResult> = NexusEcosystemCatalog.publishingTargets,
    val marketFeed: MarketFeedSnapshot? = null,
    val isLoadingMarket: Boolean = false,
    val marketError: String? = null,
    val addressInput: String = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16",
    val isLookingUpAddress: Boolean = false,
    val addressLookupResult: BaseAddressLookupResult? = null,
    val addressLookupError: String? = null,
    val customIpfsUrl: String = NexusEcosystemCatalog.DEFAULT_IPFS_GATEWAY_URL,
    val isProbingIpfs: Boolean = false,
    val customIpfsOutcome: ProbeOutcome? = null,
    val customBridgeUrl: String = "",
    val isProbingBridge: Boolean = false,
    val customBridgeOutcome: ProbeOutcome? = null,
    val playStoreQuery: String = "",
    val deviceSummary: String = "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    val acknowledgedOwnerIds: Set<String> = emptySet(),
    val sepoliaOutcome: ProbeOutcome? = null
)

private fun buildInitialOutcomes(): Map<String, ProbeOutcome> {
    return NexusEcosystemCatalog.connections.associate { spec ->
        val (status, detail) = when (spec.scope) {
            EcosystemScope.LIVE_DEVICE_PROBE -> ProbeStatus.IDLE to "Tap Run status.sh to probe live from Android."
            EcosystemScope.DEVICE_INTENT_HANDOFF -> ProbeStatus.HANDOFF_READY to "Ready via zero-permission Android system handoff."
            EcosystemScope.WORKSPACE_AGENT -> ProbeStatus.WORKSPACE_ONLY to "Verified in desktop workspace brief (${NexusEcosystemCatalog.BRIEF_VERIFIED_DATE}); not bundled in APK."
            EcosystemScope.NEEDS_OWNER -> ProbeStatus.NEEDS_OWNER to "Requires direct owner setup."
        }
        spec.id to ProbeOutcome(
            connectionId = spec.id,
            status = status,
            detail = detail
        )
    }
}

class NexusEcosystemViewModel(application: Application) : AndroidViewModel(application) {
    private val probeClient = NexusEcosystemProbeClient()

    private val _uiState = MutableStateFlow(NexusEcosystemUiState())
    val uiState: StateFlow<NexusEcosystemUiState> = _uiState.asStateFlow()

    fun setFilter(filter: EcosystemFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setAddressInput(value: String) {
        _uiState.update { it.copy(addressInput = value, addressLookupError = null) }
    }

    fun setCustomIpfsUrl(value: String) {
        _uiState.update { it.copy(customIpfsUrl = value) }
    }

    fun setCustomBridgeUrl(value: String) {
        _uiState.update { it.copy(customBridgeUrl = value) }
    }

    fun setPlayStoreQuery(value: String) {
        _uiState.update { it.copy(playStoreQuery = value) }
    }

    fun toggleOwnerActionAcknowledged(id: String) {
        _uiState.update { current ->
            val updated = if (id in current.acknowledgedOwnerIds) {
                current.acknowledgedOwnerIds - id
            } else {
                current.acknowledgedOwnerIds + id
            }
            current.copy(acknowledgedOwnerIds = updated)
        }
    }

    fun runFullStatusCheck() {
        if (_uiState.value.isRunningFullSweep) return
        val ipfsUrl = _uiState.value.customIpfsUrl.ifBlank { NexusEcosystemCatalog.DEFAULT_IPFS_GATEWAY_URL }
        val startMs = System.currentTimeMillis()

        _uiState.update { state ->
            val probingMap = state.outcomes.toMutableMap()
            NexusEcosystemCatalog.connections
                .filter { it.scope == EcosystemScope.LIVE_DEVICE_PROBE }
                .forEach { spec ->
                    probingMap[spec.id] = ProbeOutcome(
                        connectionId = spec.id,
                        status = ProbeStatus.PROBING,
                        detail = "Probing ${spec.probeUrl ?: "device runtime"}..."
                    )
                }
            state.copy(
                isRunningFullSweep = true,
                isLoadingMarket = true,
                marketError = null,
                outcomes = probingMap,
                publishingTargets = state.publishingTargets.map {
                    it.copy(status = ProbeStatus.PROBING, detail = "Probing...")
                }
            )
        }

        viewModelScope.launch {
            coroutineScope {
                val deviceOutcomeDeferred = async { buildDeviceOutcome() }
                val baseMainnetDeferred = async {
                    probeClient.probeBaseRpc(
                        connectionId = "chain_rpc",
                        endpointUrl = NexusEcosystemCatalog.BASE_MAINNET_RPC,
                        networkLabel = "Base Mainnet (8453)"
                    )
                }
                val baseSepoliaDeferred = async {
                    probeClient.probeBaseRpc(
                        connectionId = "chain_rpc_sepolia",
                        endpointUrl = NexusEcosystemCatalog.BASE_SEPOLIA_RPC,
                        networkLabel = "Base Sepolia (84532)"
                    )
                }
                val marketDeferred = async { probeClient.fetchCoinGeckoMarketData() }
                val playDeferred = async {
                    probeClient.probeHttpReachability(
                        connectionId = "playstore",
                        url = NexusEcosystemCatalog.PLAY_STORE_APPS_URL,
                        label = "Google Play Web"
                    )
                }
                val ipfsDeferred = async {
                    val isKuboRpc = ipfsUrl.contains("/api/v0/")
                    probeClient.probeHttpReachability(
                        connectionId = "ipfs",
                        url = ipfsUrl,
                        label = if (isKuboRpc) "Kubo Node API" else "IPFS Gateway",
                        usePost = isKuboRpc
                    )
                }
                val pubDeferred = NexusEcosystemCatalog.publishingTargets.map { target ->
                    async { probeClient.probePublishingTarget(target) }
                }

                val deviceOutcome = deviceOutcomeDeferred.await()
                val baseOutcome = baseMainnetDeferred.await()
                val sepoliaOutcome = baseSepoliaDeferred.await()
                val (marketOutcome, marketSnapshot) = marketDeferred.await()
                val playOutcome = playDeferred.await()
                val ipfsOutcome = ipfsDeferred.await()
                val pubResults = pubDeferred.awaitAll()

                val reachablePubs = pubResults.count { it.status == ProbeStatus.LIVE }
                val avgPubLatency = pubResults.mapNotNull { it.latencyMs }.takeIf { it.isNotEmpty() }?.average()?.toLong()
                val pubSummaryOutcome = ProbeOutcome(
                    connectionId = "publishing",
                    status = when {
                        reachablePubs == pubResults.size -> ProbeStatus.LIVE
                        reachablePubs > 0 -> ProbeStatus.DEGRADED
                        else -> ProbeStatus.UNREACHABLE
                    },
                    detail = "$reachablePubs/${pubResults.size} targets reachable (catbox, here.now, brewpage)",
                    latencyMs = avgPubLatency
                )

                val finishedMs = System.currentTimeMillis()
                _uiState.update { state ->
                    val merged = state.outcomes.toMutableMap()
                    merged["android_device"] = deviceOutcome
                    merged["chain_rpc"] = baseOutcome
                    merged["market_data"] = marketOutcome
                    merged["playstore"] = playOutcome
                    merged["ipfs"] = ipfsOutcome
                    merged["publishing"] = pubSummaryOutcome

                    state.copy(
                        isRunningFullSweep = false,
                        isLoadingMarket = false,
                        lastSweepAtMs = finishedMs,
                        lastSweepDurationMs = (finishedMs - startMs).coerceAtLeast(1L),
                        outcomes = merged,
                        publishingTargets = pubResults,
                        marketFeed = marketSnapshot ?: state.marketFeed,
                        marketError = if (marketSnapshot == null) marketOutcome.detail else null,
                        customIpfsOutcome = ipfsOutcome,
                        sepoliaOutcome = sepoliaOutcome
                    )
                }
            }
        }
    }

    fun refreshMarketData() {
        if (_uiState.value.isLoadingMarket) return
        _uiState.update { it.copy(isLoadingMarket = true, marketError = null) }
        viewModelScope.launch {
            val (outcome, snapshot) = probeClient.fetchCoinGeckoMarketData()
            _uiState.update { state ->
                val updated = state.outcomes.toMutableMap()
                updated["market_data"] = outcome
                state.copy(
                    isLoadingMarket = false,
                    marketFeed = snapshot ?: state.marketFeed,
                    marketError = if (snapshot == null) outcome.detail else null,
                    outcomes = updated
                )
            }
        }
    }

    fun probeCustomIpfs() {
        val targetUrl = _uiState.value.customIpfsUrl.trim()
        if (!NexusEcosystemCatalog.isValidHttpUrl(targetUrl)) {
            _uiState.update {
                it.copy(
                    customIpfsOutcome = ProbeOutcome(
                        connectionId = "ipfs",
                        status = ProbeStatus.UNREACHABLE,
                        detail = "Enter a valid https:// or http:// IPFS gateway or Kubo API URL."
                    )
                )
            }
            return
        }
        _uiState.update { it.copy(isProbingIpfs = true) }
        viewModelScope.launch {
            val isKuboApi = targetUrl.contains("/api/v0/")
            val outcome = probeClient.probeHttpReachability(
                connectionId = "ipfs",
                url = targetUrl,
                label = if (isKuboApi) "Kubo Node" else "IPFS Gateway",
                usePost = isKuboApi
            )
            _uiState.update { state ->
                val updated = state.outcomes.toMutableMap()
                updated["ipfs"] = outcome
                state.copy(
                    isProbingIpfs = false,
                    customIpfsOutcome = outcome,
                    outcomes = updated
                )
            }
        }
    }

    fun probeCustomWorkspaceBridge() {
        val targetUrl = _uiState.value.customBridgeUrl.trim()
        if (!NexusEcosystemCatalog.isValidHttpUrl(targetUrl)) {
            _uiState.update {
                it.copy(
                    customBridgeOutcome = ProbeOutcome(
                        connectionId = "workspace_bridge",
                        status = ProbeStatus.UNREACHABLE,
                        detail = "Enter your workspace agent health URL (https:// or http://)."
                    )
                )
            }
            return
        }
        _uiState.update { it.copy(isProbingBridge = true) }
        viewModelScope.launch {
            val outcome = probeClient.probeHttpReachability(
                connectionId = "workspace_bridge",
                url = targetUrl,
                label = "Workspace Bridge"
            )
            _uiState.update { it.copy(isProbingBridge = false, customBridgeOutcome = outcome) }
        }
    }

    fun lookupBaseAddress(addressOverride: String? = null) {
        val target = (addressOverride ?: _uiState.value.addressInput).trim()
        if (!NexusEcosystemCatalog.isValidEvmAddress(target)) {
            _uiState.update {
                it.copy(
                    addressInput = target,
                    addressLookupError = "Invalid EVM address: expected 0x followed by 40 hex characters."
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                addressInput = target,
                isLookingUpAddress = true,
                addressLookupError = null
            )
        }
        viewModelScope.launch {
            val result = probeClient.lookupBaseAddressReadOnly(target)
            _uiState.update { state ->
                result.fold(
                    onSuccess = { lookup ->
                        state.copy(
                            isLookingUpAddress = false,
                            addressLookupResult = lookup,
                            addressLookupError = null
                        )
                    },
                    onFailure = { err ->
                        state.copy(
                            isLookingUpAddress = false,
                            addressLookupError = err.message ?: "Read-only RPC lookup failed."
                        )
                    }
                )
            }
        }
    }

    fun buildExportReport(): String {
        val s = _uiState.value
        return NexusEcosystemCatalog.formatStatusShReport(
            outcomes = s.outcomes,
            publishingResults = s.publishingTargets,
            marketFeed = s.marketFeed,
            deviceSummary = s.deviceSummary
        )
    }

    private fun buildDeviceOutcome(): ProbeOutcome {
        val ctx = getApplication<Application>()
        val transport = runCatching {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = if (network != null) cm.getNetworkCapabilities(network) else null
            when {
                caps == null -> "Offline"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Connected"
            }
        }.getOrDefault("Unknown")

        val authEmail = runCatching { Firebase.auth.currentUser?.email }.getOrNull()
        val authLabel = if (authEmail != null) "Firebase auth OK" else "Local (no sign-in wall)"
        val isOnline = transport != "Offline"
        return ProbeOutcome(
            connectionId = "android_device",
            status = if (isOnline) ProbeStatus.LIVE else ProbeStatus.DEGRADED,
            detail = "${Build.MODEL} · API ${Build.VERSION.SDK_INT} · $transport · $authLabel",
            latencyMs = 1L
        )
    }
}
