package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.EcosystemFilter
import com.example.domain.EcosystemScope
import com.example.domain.HandoffAction
import com.example.domain.NexusEcosystemCatalog
import com.example.domain.ProbeStatus
import com.example.ui.NexusEcosystemUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.theme.ConfirmedEmerald

@Composable
fun NexusEcosystemScreen(
    state: NexusEcosystemUiState,
    onNavigateBack: () -> Unit,
    onRunFullSweep: () -> Unit,
    onSelectFilter: (EcosystemFilter) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onRefreshMarket: () -> Unit,
    onAddressInputChanged: (String) -> Unit,
    onLookupBaseAddress: () -> Unit,
    onCustomIpfsUrlChanged: (String) -> Unit,
    onProbeCustomIpfs: () -> Unit,
    onCustomBridgeUrlChanged: (String) -> Unit,
    onProbeCustomBridge: () -> Unit,
    onPlayStoreQueryChanged: (String) -> Unit,
    onToggleOwnerAction: (String) -> Unit,
    onBuildExportReport: () -> String,
    onOpenBaseDev: () -> Unit,
    onOpenBaseWallet: () -> Unit,
    onOpenWeb3Tools: () -> Unit,
    onOpenVerifier: () -> Unit,
    autoRunOnLaunch: Boolean = true
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Health & Map", "Live Tools", "Brief & Rules")

    LaunchedEffect(autoRunOnLaunch) {
        if (autoRunOnLaunch && state.lastSweepAtMs == null && !state.isRunningFullSweep) {
            onRunFullSweep()
        }
    }

    fun openExternalUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "No app available to open $url", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleHandoff(action: HandoffAction) {
        when (action) {
            HandoffAction.GMAIL_APP -> {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                runCatching { context.startActivity(Intent.createChooser(intent, "Open Mail App")) }
                    .onFailure { Toast.makeText(context, "No mail app found on device", Toast.LENGTH_SHORT).show() }
            }
            HandoffAction.CALENDAR_APP -> {
                val intent = Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build())
                runCatching { context.startActivity(intent) }
                    .onFailure { Toast.makeText(context, "No calendar app found on device", Toast.LENGTH_SHORT).show() }
            }
            HandoffAction.CONTACTS_APP -> {
                val intent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
                runCatching { context.startActivity(intent) }
                    .onFailure { Toast.makeText(context, "No contacts app found on device", Toast.LENGTH_SHORT).show() }
            }
            HandoffAction.PLAY_STORE_SEARCH -> {
                val q = Uri.encode(state.playStoreQuery.trim().ifBlank { "Anika" })
                openExternalUrl("https://play.google.com/store/search?q=$q&c=apps")
            }
            HandoffAction.BASE_DEV_SCREEN -> onOpenBaseDev()
            HandoffAction.BASE_WALLET_SCREEN -> onOpenBaseWallet()
            HandoffAction.WEB3_TOOLS_SCREEN -> onOpenWeb3Tools()
            HandoffAction.VERIFIER_SCREEN -> onOpenVerifier()
            HandoffAction.NONE -> Unit
        }
    }

    fun copyReport() {
        val text = onBuildExportReport()
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("NEXUS status.sh report", text))
        Toast.makeText(context, "Copied status.sh ecosystem report", Toast.LENGTH_SHORT).show()
    }

    fun shareReport() {
        val text = onBuildExportReport()
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "NEXUS Brain Connection Ecosystem Report")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share status report")) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("nexus_ecosystem_screen")
    ) {
        // Screen Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_nexus_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.nexus_ecosystem_back_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.nexus_ecosystem_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.nexus_ecosystem_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = ::copyReport,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_nexus_copy_report")
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy status.sh report",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = ::shareReport,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_nexus_share_report")
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "Share status.sh report",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 8.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            indicator = { tabPositions ->
                if (selectedTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("nexus_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> HealthAndMapTab(
                state = state,
                onRunFullSweep = onRunFullSweep,
                onSelectFilter = onSelectFilter,
                onSearchQueryChanged = onSearchQueryChanged,
                onHandoffClick = ::handleHandoff,
                onToggleOwnerAction = onToggleOwnerAction
            )
            1 -> LiveToolsTab(
                state = state,
                onRunFullSweep = onRunFullSweep,
                onRefreshMarket = onRefreshMarket,
                onAddressInputChanged = onAddressInputChanged,
                onLookupBaseAddress = onLookupBaseAddress,
                onCustomIpfsUrlChanged = onCustomIpfsUrlChanged,
                onProbeCustomIpfs = onProbeCustomIpfs,
                onCustomBridgeUrlChanged = onCustomBridgeUrlChanged,
                onProbeCustomBridge = onProbeCustomBridge,
                onPlayStoreQueryChanged = onPlayStoreQueryChanged,
                onOpenUrl = ::openExternalUrl,
                onHandoffClick = ::handleHandoff
            )
            2 -> BriefAndRulesTab(
                state = state,
                onToggleOwnerAction = onToggleOwnerAction,
                onBuildExportReport = onBuildExportReport,
                onCopyReport = ::copyReport,
                onShareReport = ::shareReport
            )
        }
    }
}

@Composable
private fun HealthAndMapTab(
    state: NexusEcosystemUiState,
    onRunFullSweep: () -> Unit,
    onSelectFilter: (EcosystemFilter) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onHandoffClick: (HandoffAction) -> Unit,
    onToggleOwnerAction: (String) -> Unit
) {
    val allLiveSpecs = remember {
        NexusEcosystemCatalog.connections.filter { it.scope == EcosystemScope.LIVE_DEVICE_PROBE }
    }
    val liveVerifiedCount = allLiveSpecs.count { state.outcomes[it.id]?.status == ProbeStatus.LIVE }
    val handoffCount = remember {
        NexusEcosystemCatalog.connections.count { it.scope == EcosystemScope.DEVICE_INTENT_HANDOFF }
    }
    val workspaceCount = remember {
        NexusEcosystemCatalog.connections.count { it.scope == EcosystemScope.WORKSPACE_AGENT }
    }
    val ownerPendingCount = NexusEcosystemCatalog.ownerActions.count { it.id !in state.acknowledgedOwnerIds }

    val query = state.searchQuery.trim().lowercase()
    val filteredConnections = remember(state.selectedFilter, query) {
        if (state.selectedFilter == EcosystemFilter.NEEDS_OWNER) {
            emptyList()
        } else {
            NexusEcosystemCatalog.connections.filter { spec ->
                val matchesScope = when (state.selectedFilter) {
                    EcosystemFilter.ALL -> true
                    EcosystemFilter.LIVE_PROBES -> spec.scope == EcosystemScope.LIVE_DEVICE_PROBE
                    EcosystemFilter.HANDOFFS -> spec.scope == EcosystemScope.DEVICE_INTENT_HANDOFF
                    EcosystemFilter.WORKSPACE -> spec.scope == EcosystemScope.WORKSPACE_AGENT
                    EcosystemFilter.NEEDS_OWNER -> false
                }
                val matchesQuery = query.isEmpty() ||
                    spec.title.lowercase().contains(query) ||
                    spec.category.lowercase().contains(query) ||
                    spec.capabilitySummary.lowercase().contains(query) ||
                    spec.workspaceRef.lowercase().contains(query)
                matchesScope && matchesQuery
            }
        }
    }

    val showOwnerItems = state.selectedFilter == EcosystemFilter.ALL || state.selectedFilter == EcosystemFilter.NEEDS_OWNER

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("nexus_health_list"),
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            EcosystemHealthHeroCard(
                liveVerifiedCount = liveVerifiedCount,
                totalLiveProbes = allLiveSpecs.size,
                handoffCount = handoffCount,
                workspaceCount = workspaceCount,
                ownerPendingCount = ownerPendingCount,
                isRunningSweep = state.isRunningFullSweep,
                lastSweepAtMs = state.lastSweepAtMs,
                lastSweepDurationMs = state.lastSweepDurationMs,
                onRunSweep = onRunFullSweep
            )
        }

        item {
            Button(
                onClick = onRunFullSweep,
                enabled = !state.isRunningFullSweep,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_nexus_run_status_sh")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Run status.sh sweep", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (state.isRunningFullSweep) "PROBING ECOSYSTEM..." else "RUN STATUS.SH HEALTH CHECK")
            }
        }

        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChanged,
                label = { Text("Filter connections, paths, or categories") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_nexus_search")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EcosystemFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("chip_nexus_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        items(filteredConnections, key = { it.id }) { spec ->
            EcosystemConnectionCard(
                spec = spec,
                outcome = state.outcomes[spec.id],
                onHandoffClick = onHandoffClick
            )
        }

        if (filteredConnections.isEmpty() && !showOwnerItems) {
            item {
                TerminalCard {
                    Text(
                        text = "No connections matched \"${state.searchQuery}\". Try clearing the filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (showOwnerItems) {
            item {
                SectionHeader(
                    title = "STILL NEEDS LEONARD",
                    subtitle = "Manual owner-only actions that cannot be automated by an agent",
                    trailing = {
                        StatusPill(
                            label = "$ownerPendingCount PENDING",
                            tone = if (ownerPendingCount == 0) StatusTone.SUCCESS else StatusTone.WARNING
                        )
                    }
                )
            }
            items(NexusEcosystemCatalog.ownerActions, key = { it.id }) { ownerItem ->
                OwnerActionCard(
                    item = ownerItem,
                    acknowledged = ownerItem.id in state.acknowledgedOwnerIds,
                    onToggleAcknowledged = { onToggleOwnerAction(ownerItem.id) }
                )
            }
        }
    }
}

@Composable
private fun LiveToolsTab(
    state: NexusEcosystemUiState,
    onRunFullSweep: () -> Unit,
    onRefreshMarket: () -> Unit,
    onAddressInputChanged: (String) -> Unit,
    onLookupBaseAddress: () -> Unit,
    onCustomIpfsUrlChanged: (String) -> Unit,
    onProbeCustomIpfs: () -> Unit,
    onCustomBridgeUrlChanged: (String) -> Unit,
    onProbeCustomBridge: () -> Unit,
    onPlayStoreQueryChanged: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onHandoffClick: (HandoffAction) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("nexus_tools_list"),
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MarketTelemetryCard(
                snapshot = state.marketFeed,
                isLoading = state.isLoadingMarket,
                error = state.marketError,
                onRefresh = onRefreshMarket
            )
        }

        // Read-Only Base Mainnet Address & GSMC2 Post-Deploy Verifier
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BASE MAINNET READ-ONLY LOOKUP",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(label = "NO KEYS", tone = StatusTone.SUCCESS)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Batch JSON-RPC balance, nonce & contract bytecode inspection (GSMC2 / ERC-1155 / EOA) on Base 8453.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.sepoliaOutcome?.let { sep ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sepolia 84532: ${sep.detail}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.addressInput,
                    onValueChange = onAddressInputChanged,
                    label = { Text("EVM Address or Contract (0x...)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_nexus_base_address")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onLookupBaseAddress,
                        enabled = !state.isLookingUpAddress,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_nexus_lookup_address")
                    ) {
                        if (state.isLookingUpAddress) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("QUERYING...")
                        } else {
                            Text("INSPECT ON BASE 8453")
                        }
                    }
                    OutlinedButton(
                        onClick = { onHandoffClick(HandoffAction.VERIFIER_SCREEN) },
                        modifier = Modifier.testTag("btn_nexus_open_verifier")
                    ) {
                        Text("Tx Hash")
                    }
                }
                state.addressLookupError?.let { err ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                state.addressLookupResult?.let { res ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile("ETH BALANCE", res.ethBalanceFormatted, Modifier.weight(1f))
                        MetricTile("TX NONCE", res.nonce.toString(), Modifier.weight(0.7f))
                        MetricTile(
                            label = if (res.isContract) "CONTRACT" else "EOA WALLET",
                            value = "${res.bytecodeBytes} B",
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Read-only RPC ${res.endpointUsed} · ${res.latencyMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = ConfirmedEmerald
                    )
                }
            }
        }

        item {
            PublishingTargetsCard(
                targets = state.publishingTargets,
                onOpenUrl = onOpenUrl
            )
        }

        // Play Store zero-login listing lookup
        item {
            TerminalCard {
                Text(
                    text = "PLAY STORE LISTING LOOKUP",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Opens official Play Store search with zero login wall. Direct APK downloading is omitted for Play compliance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.playStoreQuery,
                    onValueChange = onPlayStoreQueryChanged,
                    label = { Text("Search app name or package ID") },
                    placeholder = { Text("e.g. Coinbase Wallet") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_nexus_play_query")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onHandoffClick(HandoffAction.PLAY_STORE_SEARCH) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_nexus_search_play")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Play Store search", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SEARCH GOOGLE PLAY")
                }
            }
        }

        // IPFS Kubo / Custom Gateway Probe
        item {
            TerminalCard {
                Text(
                    text = "IPFS / KUBO 0.33.2 NODE PROBE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Check public IPFS gateway or point to your LAN Kubo API (/api/v0/version).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.customIpfsUrl,
                    onValueChange = onCustomIpfsUrlChanged,
                    label = { Text("IPFS Gateway or Kubo RPC URL") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_nexus_ipfs_url")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onProbeCustomIpfs,
                        enabled = !state.isProbingIpfs,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_nexus_probe_ipfs")
                    ) {
                        Text(if (state.isProbingIpfs) "PROBING..." else "PROBE IPFS")
                    }
                    OutlinedButton(
                        onClick = { onCustomIpfsUrlChanged(NexusEcosystemCatalog.DEFAULT_KUBO_LOCAL_URL) }
                    ) {
                        Text("Kubo :5001")
                    }
                }
                state.customIpfsOutcome?.let { res ->
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusPill(label = "${res.status.label} · ${res.latencyMs ?: 0}ms", tone = probeStatusTone(res.status))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(res.detail, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
        }

        // Optional Desktop Workspace Bridge Probe
        item {
            TerminalCard {
                Text(
                    text = "WORKSPACE AGENT BRIDGE PROBE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Optional: probe a reachable HTTPS/LAN health endpoint for your ~/workspace NEXUS brain host.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.customBridgeUrl,
                    onValueChange = onCustomBridgeUrlChanged,
                    label = { Text("Bridge Health URL (Optional)") },
                    placeholder = { Text("https://your-nexus-host/health") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_nexus_bridge_url")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onProbeCustomBridge,
                        enabled = !state.isProbingBridge && state.customBridgeUrl.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_nexus_probe_bridge")
                    ) {
                        Text(if (state.isProbingBridge) "PROBING..." else "PING BRIDGE")
                    }
                    OutlinedButton(
                        onClick = onRunFullSweep,
                        enabled = !state.isRunningFullSweep
                    ) {
                        Text("Re-run All")
                    }
                }
                state.customBridgeOutcome?.let { res ->
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusPill(label = res.status.label, tone = probeStatusTone(res.status))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(res.detail, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
private fun BriefAndRulesTab(
    state: NexusEcosystemUiState,
    onToggleOwnerAction: (String) -> Unit,
    onBuildExportReport: () -> String,
    onCopyReport: () -> Unit,
    onShareReport: () -> Unit
) {
    val reportPreview = remember(state.outcomes, state.publishingTargets, state.marketFeed, state.lastSweepAtMs) {
        onBuildExportReport()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("nexus_brief_list"),
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ECOSYSTEM GOVERNANCE RULES",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(Icons.Filled.Security, contentDescription = "Security rules", tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                NexusEcosystemCatalog.governanceRules.forEachIndexed { idx, rule ->
                    Text(
                        text = "${idx + 1}. $rule",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
            }
        }

        item {
            TerminalCard {
                Text(
                    text = "SOLIDITY & STORAGE TOOLCHAIN MANIFEST",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Brief snapshot verified ${NexusEcosystemCatalog.BRIEF_VERIFIED_DATE} (desktop workspace runtime)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NexusEcosystemCatalog.toolchain.forEach { tc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${tc.name} ${tc.version}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = tc.role,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(label = tc.runtimeLocation, tone = StatusTone.NEUTRAL)
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "STILL NEEDS LEONARD",
                subtitle = "Cannot be completed automatically by the agent"
            )
        }

        items(NexusEcosystemCatalog.ownerActions, key = { it.id }) { ownerItem ->
            OwnerActionCard(
                item = ownerItem,
                acknowledged = ownerItem.id in state.acknowledgedOwnerIds,
                onToggleAcknowledged = { onToggleOwnerAction(ownerItem.id) }
            )
        }

        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "EXPORTABLE STATUS.SH OUTPUT",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(Icons.Filled.Terminal, contentDescription = "Terminal log", tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onCopyReport,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_nexus_export_copy")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("COPY REPORT")
                    }
                    OutlinedButton(
                        onClick = onShareReport,
                        modifier = Modifier.testTag("btn_nexus_export_share")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share report", modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = reportPreview,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Live terminal report preview") },
                    textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                )
            }
        }
    }
}
