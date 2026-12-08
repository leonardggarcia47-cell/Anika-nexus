package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AnikaConstants
import com.example.domain.NexusEventType
import com.example.domain.ReconciliationStatus
import com.example.domain.UniversalAssetReconciliationEngine
import com.example.domain.UniversalAssetSource
import com.example.domain.UniversalPlatformFoundationEngine
import com.example.ui.MainnetExecutionUiState
import com.example.ui.UniversalPlatformUiActions

@Composable
fun UniversalMonitoringAndReconcileTab(
    state: MainnetExecutionUiState,
    actions: UniversalPlatformUiActions,
    onRefreshMainnet: () -> Unit
) {
    var subView by rememberSaveable { mutableIntStateOf(0) } // 0=Dashboard, 1=Reconciled Assets & Sheets Import, 2=Event Bus

    val keystoreLoadedCount = listOf(
        state.portfolioLoadedFromKeystore,
        state.ifsLoadedFromKeystore,
        state.cdpLoadedFromKeystore,
        state.universalPlatformLoaded
    ).count { it }

    val monitoring = remember(
        state.universalReconciledAssets,
        state.universalGatewayProviders,
        state.universalAgentTasks,
        state.universalEventBus,
        state.networkStatus,
        state.socVulnerabilities,
        state.museAuditTrail,
        state.socEmergencyPauseActive,
        keystoreLoadedCount
    ) {
        UniversalPlatformFoundationEngine.buildMonitoringSnapshot(
            reconciledAssets = state.universalReconciledAssets,
            providers = state.universalGatewayProviders,
            tasks = state.universalAgentTasks,
            eventBus = state.universalEventBus,
            pendingApprovals = state.pendingDAppRequests.size + state.scheduledPayouts.size,
            keystoreStoresLoaded = keystoreLoadedCount,
            baseBlockNumber = state.networkStatus?.blockNumber,
            baseGasGwei = state.networkStatus?.gasPriceGwei?.toString(),
            openSecurityAlerts = state.socVulnerabilities.count { it.status.name != "RESOLVED" },
            auditEntriesChained = state.museAuditTrail.size + state.cdpAuditChain.size,
            auditChainValid = state.museAuditChainValid,
            emergencyPause = state.socEmergencyPauseActive
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_universal_monitoring"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = stringResource(R.string.universal_monitoring_title),
                subtitle = "Real measurements · ${AnikaConstants.PRIMARY_IDENTITY_ENS} · Base 8453",
                trailing = {
                    OutlinedButton(
                        onClick = {
                            actions.onReconcileAllAssets()
                            onRefreshMainnet()
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_monitoring_sync_all")
                    ) {
                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sync All")
                    }
                }
            )
        }

        state.universalStatusMessage?.let { msg ->
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss")
                        }
                    }
                }
            }
        }
        state.universalErrorMessage?.let { err ->
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss")
                        }
                    }
                }
            }
        }

        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "Live Telemetry",
                    "Asset Reconciler (${state.universalReconciledAssets.size})",
                    "Event Bus (${state.universalEventBus.size})"
                ).forEachIndexed { idx, lbl ->
                    FilterChip(
                        selected = subView == idx,
                        onClick = { subView = idx },
                        label = { Text(lbl) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        when (subView) {
            0 -> {
                item {
                    TerminalCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    MetricTile("TOTAL ASSETS", "${monitoring.totalRegisteredAssets}")
                                    Text("${monitoring.assetsImportedCount} imported", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(Modifier.weight(1f)) {
                                    MetricTile("AWAITING RECON", "${monitoring.assetsAwaitingReconciliation}")
                                    Text("${monitoring.duplicateVersionsPreserved} versions kept", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    MetricTile("NFTS MATCHED", "${monitoring.nftsMatched}")
                                    Text("1:1:1 linked", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(Modifier.weight(1f)) {
                                    MetricTile("CONTRACTS", "${monitoring.contractsMatched}")
                                    Text("Base 8453/84532", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    MetricTile("AGENTS REG", "${monitoring.departmentAgentsRegistered}")
                                    Text("${monitoring.agentsOperational} active · ${monitoring.agentsAwaitingCredentials} await", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(Modifier.weight(1f)) {
                                    MetricTile("LIVE PROVIDERS", "${monitoring.liveProvidersConnected}/${monitoring.totalProvidersTracked}")
                                    Text("Honest status", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    MetricTile("SHARED TOOLS", "${monitoring.availableSharedTools}")
                                    Text("MCP/A2A ready", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(Modifier.weight(1f)) {
                                    MetricTile("PENDING APPROVAL", "${monitoring.pendingApprovals}")
                                    Text("Founder + MFA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    MetricTile("WORKFLOWS", "${monitoring.runningWorkflows} run")
                                    Text("${monitoring.completedWorkflows} done · ${monitoring.failedTasks} fail", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(Modifier.weight(1f)) {
                                    MetricTile("SECURITY ALERTS", "${monitoring.openSecurityAlerts}")
                                    Text(if (monitoring.auditChainValid) "Audit OK" else "CHECK", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                item {
                    TerminalCard {
                        Text("SYNCHRONIZATION & INTEGRITY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Text("Database Sync: Room SQLite schema v${monitoring.roomDatabaseVersion} (50 entities) + ${monitoring.keystoreStoresLoaded}/4 Keystore AES-256-GCM stores", style = MaterialTheme.typography.bodySmall)
                        Text("Blockchain Sync: ${monitoring.baseBlockNumber?.let { "Base 8453 Block #$it · ${monitoring.baseGasGwei} gwei" } ?: "Not polled yet — tap Sync All"}", style = MaterialTheme.typography.bodySmall)
                        Text("API Health: ${monitoring.apiHealthSummary}", style = MaterialTheme.typography.bodySmall)
                        Text("Event Bus: ${monitoring.eventBusCount} events · SHA-256 chain ${if (monitoring.eventBusChainValid) "VALID" else "TAMPERED"}", style = MaterialTheme.typography.bodySmall)
                        Text("Immutable Audit Ledger: ${monitoring.auditEntriesChained} chained records · ${if (monitoring.auditChainValid) "VALID" else "TAMPERED"}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                state.universalReconcileSummary?.let { sum ->
                    item {
                        TerminalCard {
                            Text("STRICTLY SEPARATED VALUATION TOTALS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            Text("Owner-Declared Valuations: ${formatUsd(sum.totalOwnerDeclaredUsd)}", style = MaterialTheme.typography.bodySmall)
                            Text("Independent Appraisals: ${formatUsd(sum.totalIndependentAppraisalUsd)}", style = MaterialTheme.typography.bodySmall)
                            Text("Market Observations: ${formatUsd(sum.totalMarketObservationUsd)}", style = MaterialTheme.typography.bodySmall)
                            Text("Exact Duplicates Skipped: ${sum.exactDuplicatesSkipped} · Distinct Versions Preserved: ${sum.versionVariantsPreserved}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            1 -> {
                item {
                    GoogleSheetsFourTabImporterCard(actions = actions)
                }
                items(state.universalReconciledAssets.take(80), key = { it.universalAssetId }) { rec ->
                    val tone = when (rec.status) {
                        ReconciliationStatus.MATCHED_NFT, ReconciliationStatus.MATCHED_CONTRACT -> StatusTone.SUCCESS
                        ReconciliationStatus.VERSION_VARIANT -> StatusTone.VOLT
                        ReconciliationStatus.AWAITING_RECONCILIATION -> StatusTone.WARNING
                        ReconciliationStatus.IMPORTED_VERIFIED -> StatusTone.NEUTRAL
                    }
                    TerminalCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(rec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${rec.universalAssetId} · ${rec.source.code} · ${rec.versionTag}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                            }
                            StatusPill(rec.status.label, tone)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text("${rec.category} · Account: ${rec.sourceAccountLabel} · ${rec.collateralStatus}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(rec.verificationNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            else -> {
                item {
                    var selectedEvent by rememberSaveable { mutableStateOf(NexusEventType.ASSET_MODIFIED.name) }
                    var summary by rememberSaveable { mutableStateOf("") }
                    var assetId by rememberSaveable { mutableStateOf("") }

                    TerminalCard {
                        Text("PUBLISH UNIVERSAL EVENT BUS SIGNAL", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexusEventType.entries.forEach { ev ->
                                FilterChip(selected = selectedEvent == ev.name, onClick = { selectedEvent = ev.name }, label = { Text(ev.label) }, modifier = Modifier.heightIn(min = 48.dp))
                            }
                        }
                        OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Event summary") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = assetId, onValueChange = { assetId = it }, label = { Text("Universal Asset ID (opt)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                if (summary.isNotBlank()) {
                                    actions.onPublishManualEvent(NexusEventType.valueOf(selectedEvent), "COMMAND_CENTER", summary, assetId.ifBlank { null })
                                    summary = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_emit_universal_event")
                        ) { Text("Broadcast & Notify Subscribed Agents") }
                    }
                }
                items(state.universalEventBus.asReversed().take(50), key = { it.eventId }) { ev ->
                    TerminalCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${ev.eventId} · ${ev.type.topic}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                            StatusPill("${ev.notifiedAgentCount} agents", StatusTone.VOLT)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(ev.summary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Depts: ${ev.notifiedDepartments.joinToString(",")} · SHA ${ev.eventHash.take(12)}… · ${formatTimestamp(ev.timestampMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleSheetsFourTabImporterCard(actions: UniversalPlatformUiActions) {
    var selectedTab by rememberSaveable { mutableStateOf(UniversalAssetSource.GOOGLE_SHEET_TAB_1.name) }
    var accountLabel by rememberSaveable { mutableStateOf("leonardggarcia42@gmail.com") }
    var csvText by rememberSaveable { mutableStateOf("") }

    TerminalCard {
        Text("IMPORT 4 GOOGLE SHEETS INVENTORY TABS (CSV / TSV)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("Paste rows directly from any of your 4 Google Sheets tabs. Exact duplicates are skipped while distinct song/file versions are preserved.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            UniversalAssetReconciliationEngine.GOOGLE_SHEET_TABS.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab.name,
                    onClick = { selectedTab = tab.name },
                    label = { Text(tab.code) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        OutlinedTextField(value = accountLabel, onValueChange = { accountLabel = it }, label = { Text("Source email / account label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = csvText,
            onValueChange = { csvText = it },
            label = { Text("CSV/TSV (header: title,category,serial,owner_valuation,version)") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("input_google_sheet_csv")
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    actions.onImportGoogleSheetCsv(UniversalAssetSource.valueOf(selectedTab), csvText, accountLabel)
                    csvText = ""
                },
                enabled = csvText.isNotBlank(),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_import_sheet_csv")
            ) { Text("Import Tab") }
            OutlinedButton(
                onClick = actions.onReconcileAllAssets,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Reconcile All") }
        }
    }
}
