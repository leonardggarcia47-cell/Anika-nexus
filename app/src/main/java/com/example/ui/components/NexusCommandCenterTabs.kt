package com.example.ui.components

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackedTransactionEntity
import com.example.domain.AnikaConstants
import com.example.domain.CommandCenterSectionTile
import com.example.domain.DAppTransactionAndContractTools
import com.example.domain.ImplementationBucket
import com.example.domain.MuseDevTaskStatus
import com.example.domain.NexusRole
import com.example.domain.NexusSecurityAndAgentEngine
import com.example.domain.PrivilegedAction
import com.example.domain.SecurityFindingSeverity
import com.example.domain.SmartContractFactoryEngine
import com.example.domain.SmartContractTemplate
import com.example.domain.UniversalDoubleEntryLedgerEngine
import com.example.ui.MainnetExecutionUiState
import com.example.ui.ROUTE_AI_STUDIO
import com.example.ui.ROUTE_BASE_DEV
import com.example.ui.ROUTE_FINANCE_DEPT
import com.example.ui.ROUTE_FINANCIAL_INSTRUMENTS
import com.example.ui.ROUTE_GARCIA_SOUNDS
import com.example.ui.ROUTE_REGISTRY
import com.example.ui.ROUTE_SUNO
import com.example.ui.ROUTE_WEB3_BROWSER_DRIVE
import com.example.ui.ROUTE_WORKBENCH
import com.example.wallet.WalletActivationStatus
import java.math.BigDecimal
import java.util.Locale

/**
 * Phase 12 — Master Operations Command Center Tab.
 * Surfaces all 14 unified system sections backed strictly by live backend/Room/RPC state,
 * plus the honest live A/B/C/D/E implementation status matrix.
 */
@Composable
fun MasterCommandCenterTab(
    state: MainnetExecutionUiState,
    trackedTransactions: List<TrackedTransactionEntity>,
    onSelectHubTab: (Int) -> Unit,
    onNavigateRoute: (String) -> Unit,
    onRefreshMainnet: () -> Unit
) {
    val report = state.masterReport
    val statements = UniversalDoubleEntryLedgerEngine.buildFinancialStatements(state.universalJournalEntries)
    val confirmedTxCount = trackedTransactions.count { it.status.equals("CONFIRMED", ignoreCase = true) }
    val pendingTxCount = trackedTransactions.count { it.status.equals("PENDING", ignoreCase = true) }
    val liveBlock = state.networkStatus?.blockNumber
    val missingDocsCount = report?.records?.count { r ->
        state.driveDocuments.none { it.ipRecordId.equals(r.recordIdHex, ignoreCase = true) }
    } ?: 0

    val liveProviderCount = state.universalGatewayProviders.count {
        it.status == com.example.domain.GatewayConnectionStatus.CONNECTED_LIVE
    }
    val totalProviders = state.universalGatewayProviders.size
    val reconciledCount = state.universalReconciledAssets.size.takeIf { it > 0 } ?: (state.portfolioAssets.size + (report?.totalAssets ?: 0))
    val allDeptAgents = com.example.domain.UniversalDepartmentRegistry.ALL_AGENTS.size
    val liveConnectedIds = state.universalGatewayProviders
        .filter { it.status == com.example.domain.GatewayConnectionStatus.CONNECTED_LIVE }
        .map { it.providerId }
        .toSet()
    val operationalAgents = com.example.domain.UniversalDepartmentRegistry.ALL_AGENTS.count {
        it.runtimeStatus(liveConnectedIds, state.socEmergencyPauseActive) == com.example.domain.AgentRuntimeStatus.OPERATIONAL
    }

    // Canonical 18 Unified Workspaces (Master Implementation Directive §19)
    val sections = listOf(
        CommandCenterSectionTile(
            1,
            "1. Asset Portfolio",
            "$reconciledCount unified",
            "${state.portfolioAssets.size} 1:1:1 · ${state.portfolioAssets.count { it.nftLink.status == com.example.domain.NftLinkStatus.MINTED_VERIFIED || it.nftLink.status == com.example.domain.NftLinkStatus.TRANSFERRED }} NFTs",
            "1:1:1",
            "tab:11"
        ),
        CommandCenterSectionTile(
            2,
            "2. Agent Network",
            "$allDeptAgents agents",
            "$operationalAgents active · 8 depts",
            "A2A/MCP",
            "tab:14"
        ),
        CommandCenterSectionTile(
            3,
            "3. Live Gateway",
            "$liveProviderCount/$totalProviders live",
            "13 protocols · Keystore",
            "HTTPS",
            "tab:15"
        ),
        CommandCenterSectionTile(
            4,
            "4. ANIKA Capital",
            "${report?.totalAssets ?: 0} IP recs",
            "Vaults & instruments",
            "CAPITAL",
            "route:$ROUTE_FINANCIAL_INSTRUMENTS"
        ),
        CommandCenterSectionTile(
            5,
            "5. IP-Liquidator",
            "${report?.vaultReport?.activeLockedPositions ?: 0} locked",
            "$${fmt2(report?.vaultReport?.totalOutstandingDebtUsd ?: 0.0)} debt",
            "LTV",
            "tab:3"
        ),
        CommandCenterSectionTile(
            6,
            "6. CDP Factory",
            "${state.cdpDeployments.size} staged",
            "${formatUsd(state.cdpFactoryConfig.remainingCreditsUsd)} sponsor",
            "ERC-4337",
            "tab:13"
        ),
        CommandCenterSectionTile(
            7,
            "7. Base Wallet",
            state.walletActivation.status.label,
            liveBlock?.let { "Block #$it" } ?: AnikaConstants.PRIMARY_IDENTITY_ENS,
            if (state.walletActivation.status == WalletActivationStatus.CONNECTED_VERIFIED) "OK" else "AUTH",
            "tab:1"
        ),
        CommandCenterSectionTile(
            8,
            "8. NFT Studio",
            "${SmartContractFactoryEngine.TEMPLATES.size} templates",
            "${state.deploymentManifests.size} staged manifests",
            "ERC-721",
            "tab:5"
        ),
        CommandCenterSectionTile(
            9,
            "9. Treasury",
            "$${statements.totalAssets.toPlainString()}",
            "${statements.settledEntryCount} settled · 0.05/0.10",
            if (statements.isBalanceSheetBalanced) "BALANCED" else "CHECK",
            "tab:6"
        ),
        CommandCenterSectionTile(
            10,
            "10. Music & Media",
            "${com.example.domain.SunoCatalog.tracks.size} masters",
            "Garcia Sounds · Suno",
            "AUDIO",
            "route:$ROUTE_GARCIA_SOUNDS"
        ),
        CommandCenterSectionTile(
            11,
            "11. Motion Picture",
            "${state.universalMotionPictures.size} projects",
            "Scripts · scenes · sync",
            "FILM",
            "tab:16"
        ),
        CommandCenterSectionTile(
            12,
            "12. Enterprise Ops",
            "${state.ifsAssetMappings.size} IFS sync",
            if (state.ifsAuthConfig.isCompleteForFutureActivation()) "Staged · Sandbox" else "Awaiting creds",
            "ODATA",
            "tab:12"
        ),
        CommandCenterSectionTile(
            13,
            "13. Docs & E-Sign",
            "${state.universalDocEnvelopes.size} envelopes",
            "${state.driveDocuments.size} Drive files",
            "SHA-256",
            "tab:17"
        ),
        CommandCenterSectionTile(
            14,
            "14. Education",
            "${state.universalMarineResearch.count { it.category.name !in setOf("GIANT_CLAM_BIOLOGY", "PEARL_FORMATION", "MARINE_CONSERVATION") }} grants/edu",
            "Nonprofit & curriculum",
            "EDU",
            "tab:18"
        ),
        CommandCenterSectionTile(
            15,
            "15. Marine Research",
            "${state.universalMarineResearch.count { it.category.name in setOf("GIANT_CLAM_BIOLOGY", "PEARL_FORMATION", "MARINE_CONSERVATION") }} studies",
            "Giant clam & pearl lab",
            "OCEAN",
            "tab:19"
        ),
        CommandCenterSectionTile(
            16,
            "16. Security & Admin",
            if (state.socEmergencyPauseActive) "PAUSED" else "${state.socVulnerabilities.count { it.status.name != "RESOLVED" }} open",
            "${state.socTestHistory.size} scans · ${if (state.mfaVerified) "MFA ON" else "MFA OFF"}",
            if (state.socEmergencyPauseActive) "HALT" else "SOC",
            "tab:9"
        ),
        CommandCenterSectionTile(
            17,
            "17. Tool Registry",
            "${com.example.domain.UniversalDevToolCenterEngine.TOOL_REGISTRY.size} tools",
            "${state.tcToolLogs.size} logs · Gemini",
            "SHARED",
            "tab:10"
        ),
        CommandCenterSectionTile(
            18,
            "18. Monitoring",
            "${state.universalEventBus.size} events",
            "$confirmedTxCount tx ok · $pendingTxCount pend",
            "LIVE",
            "tab:20"
        )
    )

    val liveReport = NexusSecurityAndAgentEngine.buildLiveImplementationReport(
        walletVerified = state.walletActivation.status == WalletActivationStatus.CONNECTED_VERIFIED,
        rpcBlockNumber = liveBlock,
        assetCount = report?.totalAssets ?: 0,
        driveDocCount = state.driveDocuments.size,
        ledgerSettledCount = statements.settledEntryCount,
        confirmedTxCount = confirmedTxCount
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_content_command_center"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "ANIKA NEXUS COMMAND CENTER",
                subtitle = "18 Workspaces · ${AnikaConstants.PRIMARY_IDENTITY_ENS} · Base 8453 & Sepolia 84532",
                trailing = {
                    OutlinedButton(
                        onClick = onRefreshMainnet,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_cmd_refresh_rpc")
                    ) { Text("Sync RPC") }
                }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(onClick = { onSelectHubTab(4) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("10-Step Tx") }
                OutlinedButton(onClick = { onSelectHubTab(2) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("IP Accounting") }
                OutlinedButton(onClick = { onSelectHubTab(8) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Meta Muse Audit") }
                OutlinedButton(onClick = { onNavigateRoute(ROUTE_WEB3_BROWSER_DRIVE) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Browser & Drive") }
                OutlinedButton(onClick = { onNavigateRoute(ROUTE_SUNO) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Suno 44") }
                OutlinedButton(onClick = { onNavigateRoute(ROUTE_AI_STUDIO) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("AI Studio") }
                OutlinedButton(onClick = { onNavigateRoute(ROUTE_FINANCE_DEPT) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Finance Dept") }
            }
        }

        items(sections.chunked(2)) { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { tile ->
                    TerminalCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (tile.targetTabOrRoute.startsWith("tab:")) {
                                    tile.targetTabOrRoute.removePrefix("tab:").toIntOrNull()?.let(onSelectHubTab)
                                } else {
                                    onNavigateRoute(tile.targetTabOrRoute.removePrefix("route:"))
                                }
                            }
                            .testTag("cmd_tile_${tile.index}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = tile.statusBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tile.metricPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tile.metricSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Direct Existing Module Deep-Links (zero duplication)
        item {
            TerminalCard {
                Text("INTEGRATED NEXUS MODULES", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(onClick = { onNavigateRoute(ROUTE_REGISTRY) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Asset Registry") }
                    OutlinedButton(onClick = { onNavigateRoute(ROUTE_WORKBENCH) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Liquidator Workbench") }
                    OutlinedButton(onClick = { onNavigateRoute(ROUTE_FINANCE_DEPT) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Finance Dept") }
                    OutlinedButton(onClick = { onNavigateRoute(ROUTE_BASE_DEV) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Base Dev IDE") }
                }
            }
        }

        // Honest Live A/B/C/D/E Implementation Status Report
        item {
            TerminalCard(highlightBorder = true) {
                Text(
                    text = "LIVE IMPLEMENTATION STATUS (A–E)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                liveReport.forEach { item ->
                    val tone = when (item.bucket) {
                        ImplementationBucket.A_IMPLEMENTED_TESTED -> StatusTone.SUCCESS
                        ImplementationBucket.B_IMPLEMENTED_UNVERIFIED,
                        ImplementationBucket.C_AWAITING_EXTERNAL_AUTH -> StatusTone.WARNING
                        ImplementationBucket.D_NOT_YET_IMPLEMENTED -> StatusTone.NEUTRAL
                        ImplementationBucket.E_BLOCKED_INFRA -> StatusTone.ERROR
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "[${item.bucket.code}] ${item.phase}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(label = item.bucket.label.take(22), tone = tone)
                    }
                    Text(item.feature, style = MaterialTheme.typography.bodySmall)
                    Text(
                        item.evidence,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}

/**
 * Phase 7 — ANIKA Smart Contract Factory Tab.
 */
@Composable
fun SmartContractFactoryTab(
    state: MainnetExecutionUiState,
    onAnalyzeTemplate: (SmartContractTemplate, String) -> Unit,
    onStageManifest: (SmartContractTemplate, String, Boolean) -> Unit,
    onQueueUpgradeTimelock: (String, String, String) -> Unit = { _, _, _ -> }
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedId by rememberSaveable { mutableStateOf(SmartContractFactoryEngine.TEMPLATES.first().id) }
    val selected = SmartContractFactoryEngine.TEMPLATES.first { it.id == selectedId }
    var sourceDraft by rememberSaveable(selectedId) { mutableStateOf(selected.soliditySource) }
    var explicitAuth by rememberSaveable(selectedId) { mutableStateOf(false) }
    var upgradeTarget by rememberSaveable { mutableStateOf(AnikaConstants.GARCIA_CONTRACT_ADDRESS) }
    var upgradeDesc by rememberSaveable { mutableStateOf("Parameter review & verification update") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_content_contract_factory"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "PHASE 7 · SMART CONTRACT FACTORY",
                subtitle = "10 Solidity 0.8.23 Templates · Static Security Gate · Base 8453 Manifests"
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmartContractFactoryEngine.TEMPLATES.forEach { tpl ->
                    FilterChip(
                        selected = tpl.id == selectedId,
                        onClick = { selectedId = tpl.id },
                        label = { Text(tpl.type.standard) }
                    )
                }
            }
        }
        item {
            TerminalCard(highlightBorder = true) {
                Text("${selected.name} v${selected.version}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(selected.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Constructor: ${selected.constructorArgsHint}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = sourceDraft,
                    onValueChange = { sourceDraft = it },
                    label = { Text("Solidity Source (${selected.compilerPragma})") },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth().testTag("input_factory_source")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = explicitAuth,
                        onCheckedChange = { explicitAuth = it },
                        modifier = Modifier.testTag("chk_factory_authorize")
                    )
                    Text("Explicit Founder authorization to stage Base 8453 deployment manifest", style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onAnalyzeTemplate(selected, sourceDraft) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_factory_scan")
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = "Scan Solidity", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Security Scan", maxLines = 1)
                    }
                    Button(
                        onClick = { onStageManifest(selected, sourceDraft, explicitAuth) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_factory_stage")
                    ) {
                        Icon(Icons.Filled.Code, contentDescription = "Stage Manifest", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Stage Manifest", maxLines = 1)
                    }
                }
                state.factoryStatusMessage?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        state.lastSecurityReport?.let { rep ->
            item {
                TerminalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("SECURITY SCAN: ${rep.contractName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusPill(
                            label = if (rep.passedDeploymentGate) "GATE PASS" else "${rep.highCount} HIGH BLOCK",
                            tone = if (rep.passedDeploymentGate) StatusTone.SUCCESS else StatusTone.ERROR
                        )
                    }
                    Text("SHA-256: ${rep.sourceSha256.take(26)}…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    if (rep.findings.isEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("0 findings — passes static deployment rules.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        rep.findings.forEach { f ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "[${f.ruleId} · ${f.severity.label}] ${f.detail}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (f.severity == SecurityFindingSeverity.HIGH) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        items(state.deploymentManifests, key = { it.manifestId }) { m ->
            val foundryCli = DAppTransactionAndContractTools.buildFoundryCommands(m)
            TerminalCard {
                Text("${m.manifestId} · ${m.contractName} v${m.version}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "Chain ${m.chainId} · ${m.status} · Deployer ${m.deployerWallet.take(12)}… · SHA ${m.sourceSha256.take(14)}…",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("Foundry CLI", foundryCli))
                        android.widget.Toast.makeText(context, "Copied Foundry + BaseScan verify commands", android.widget.Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Copy Foundry Deploy & BaseScan Verify CLI") }
            }
        }
        item {
            TerminalCard {
                Text("24-HOUR UPGRADE TIMELOCK QUEUE (${state.upgradeTimelocks.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = upgradeTarget, onValueChange = { upgradeTarget = it }, label = { Text("Target Contract 0x") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(value = upgradeDesc, onValueChange = { upgradeDesc = it }, label = { Text("Upgrade Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { onQueueUpgradeTimelock(selected.name, upgradeTarget, upgradeDesc) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_queue_upgrade_timelock")
                ) { Text("Queue 24h Timelock Operation") }
                state.upgradeTimelocks.take(5).forEach { tl ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("${tl.operationId} · ${tl.contractName}: ${tl.description}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

/**
 * Phases 6 & 10 — Universal Double-Entry Financial Ledger & Treasury Tab.
 */
@Composable
fun UniversalLedgerAndTreasuryTab(
    state: MainnetExecutionUiState,
    onPostJournalEntry: (String, String, String, String, String, String) -> Unit,
    onComputeRoyaltySplit: (String, String) -> Unit,
    onSchedulePayout: (String, String, String, String) -> Unit,
    onRouteScheduledPayout: (String) -> Unit = {},
    onStageTokenIssuance: (String, String, String, String, String, Boolean, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onStageTokenRedemption: (String, String, Boolean) -> Unit = { _, _, _ -> }
) {
    val stmt = UniversalDoubleEntryLedgerEngine.buildFinancialStatements(state.universalJournalEntries)
    var refInput by rememberSaveable { mutableStateOf("ROY-${System.currentTimeMillis() % 1000}") }
    var descInput by rememberSaveable { mutableStateOf("Streaming royalty deposit") }
    var debitAcct by rememberSaveable { mutableStateOf("1020") }
    var creditAcct by rememberSaveable { mutableStateOf("4010") }
    var amtInput by rememberSaveable { mutableStateOf("250.00") }
    var txHashInput by rememberSaveable { mutableStateOf("") }

    var payoutName by rememberSaveable { mutableStateOf("Creator Royalty Split") }
    var payoutAddr by rememberSaveable { mutableStateOf(AnikaConstants.FOUNDER_WALLET_ADDRESS) }
    var payoutEth by rememberSaveable { mutableStateOf("0.01") }
    var payoutMemo by rememberSaveable { mutableStateOf("Manual-approval payout") }

    val firstRecordId = state.masterReport?.records?.firstOrNull()?.recordIdHex.orEmpty()
    var tokRecordId by rememberSaveable(firstRecordId) { mutableStateOf(firstRecordId) }
    var tokSymbol by rememberSaveable { mutableStateOf("GSND") }
    var tokSupply by rememberSaveable { mutableStateOf("1000") }
    var tokValUsd by rememberSaveable { mutableStateOf("10000") }
    var tokAuth by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_content_universal_ledger"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "PHASES 6 & 10 · DOUBLE-ENTRY LEDGER & TREASURY",
                subtitle = "16-Account CoA · Unconfirmed Txs Never Settled · Zero Auto-Withdrawals",
                trailing = {
                    StatusPill(
                        label = if (stmt.isBalanceSheetBalanced) "A = L + E OK" else "UNBALANCED",
                        tone = if (stmt.isBalanceSheetBalanced) StatusTone.SUCCESS else StatusTone.ERROR
                    )
                }
            )
        }
        item {
            TerminalCard(highlightBorder = true) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("ASSETS (SETTLED)", "$${stmt.totalAssets}", Modifier.weight(1f))
                    MetricTile("LIABILITIES", "$${stmt.totalLiabilities}", Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("EQUITY + NET INC", "$${stmt.totalEquityWithNetIncome}", Modifier.weight(1f))
                    MetricTile("PENDING UNSETTLED", "$${stmt.pendingUnsettledVolume}", Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Settled entries: ${stmt.settledEntryCount} · Pending (excluded from totals): ${stmt.pendingUnsettledCount} · Reversed: ${stmt.reversedCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            TerminalCard {
                Text("POST BALANCED JOURNAL ENTRY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = refInput, onValueChange = { refInput = it }, label = { Text("Reference Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(value = descInput, onValueChange = { descInput = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = debitAcct, onValueChange = { debitAcct = it }, label = { Text("DR Acct") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = creditAcct, onValueChange = { creditAcct = it }, label = { Text("CR Acct") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = amtInput, onValueChange = { amtInput = it }, label = { Text("USD") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = txHashInput,
                    onValueChange = { txHashInput = it },
                    label = { Text("Base Tx Hash (blank = off-chain, 0x… = PENDING until receipt)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onPostJournalEntry(refInput, descInput, debitAcct, creditAcct, amtInput, txHashInput) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_ledger_post")
                    ) {
                        Icon(Icons.Filled.AccountBalance, contentDescription = "Post entry", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Post Entry", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onComputeRoyaltySplit(refInput, amtInput) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_royalty_split")
                    ) {
                        Text("70/20/10 Split", maxLines = 1)
                    }
                }
                state.ledgerStatusMessage?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        state.lastRoyaltyPlan?.let { plan ->
            item {
                TerminalCard {
                    Text("ROYALTY WATERFALL (${plan.referenceId} · $${plan.grossRevenueUsd})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    plan.lines.forEach { l ->
                        Text(
                            text = "${l.stakeholderName} (${l.shareBps / 100.0}%): $${l.payoutUsd} → ${l.walletAddress.take(10)}…",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text("Total allocated: $${plan.totalDistributedUsd} (zero rounding drift)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            TerminalCard {
                Text("SCHEDULE TREASURY PAYOUT (MANUAL APPROVAL ONLY)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = payoutName, onValueChange = { payoutName = it }, label = { Text("Recipient Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(value = payoutAddr, onValueChange = { payoutAddr = it }, label = { Text("Recipient 0x Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = payoutEth, onValueChange = { payoutEth = it }, label = { Text("ETH (≤0.05)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = payoutMemo, onValueChange = { payoutMemo = it }, label = { Text("Memo") }, singleLine = true, modifier = Modifier.weight(2f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onSchedulePayout(payoutName, payoutAddr, payoutEth, payoutMemo) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_schedule_payout")
                ) {
                    Text("Queue Payout (No Automatic Withdrawal)")
                }
                if (state.scheduledPayouts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    state.scheduledPayouts.take(5).forEach { p ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${p.scheduleId} · ${p.amountEth} ETH → ${p.recipientName}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { onRouteScheduledPayout(p.scheduleId) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Simulate", maxLines = 1) }
                        }
                    }
                }
            }
        }
        item {
            TerminalCard {
                Text("PHASE 5 · IP TOKEN ISSUANCE & REDEMPTION (${state.tokenIssuances.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Requires reconciled IP Registry bytes32 recordId + explicit Founder authorization.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = tokRecordId, onValueChange = { tokRecordId = it }, label = { Text("Registry bytes32 recordId") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = tokSymbol, onValueChange = { tokSymbol = it }, label = { Text("Symbol") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = tokSupply, onValueChange = { tokSupply = it }, label = { Text("Supply") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = tokValUsd, onValueChange = { tokValUsd = it }, label = { Text("Val USD") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = tokAuth, onCheckedChange = { tokAuth = it })
                    Text("Explicit authorization to stage issuance/redemption", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = { onStageTokenIssuance(tokRecordId, tokSymbol, "ERC-20", tokSupply, tokValUsd, false, tokAuth) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_stage_token_issuance")
                ) { Text("Stage IP Token Issuance (PENDING_ONCHAIN_MINT)") }
                state.tokenIssuances.take(4).forEach { iss ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${iss.issuanceId} · ${iss.totalSupply} ${iss.tokenSymbol} ($${iss.backingValuationUsd})",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { onStageTokenRedemption(iss.issuanceId, "10", tokAuth) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Redeem 10", maxLines = 1) }
                    }
                }
            }
        }
        if (stmt.trialBalance.isNotEmpty()) {
            item {
                TerminalCard {
                    Text("TRIAL BALANCE (SETTLED ACCOUNTS)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    stmt.trialBalance.forEach { row ->
                        Text(
                            "${row.account.code} ${row.account.name.take(22)}: DR $${row.debitTotal} | CR $${row.creditTotal} | Net $${row.netBalance}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
        items(state.universalJournalEntries.reversed().take(20), key = { it.entryId }) { je ->
            TerminalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${je.entryId} · ${je.referenceCode}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    StatusPill(
                        label = je.settlementStatus.label,
                        tone = if (je.settlementStatus.name.startsWith("SETTLED")) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Text(je.description, style = MaterialTheme.typography.bodySmall)
                Text("DR $${je.totalDebits} = CR $${je.totalCredits} · Hash ${je.entryHash.take(14)}…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

/**
 * Phases 9 & 11 — Nexus AI Development Lab & Security RBAC Tab.
 */
@Composable
fun AiLabAndSecurityTab(
    state: MainnetExecutionUiState,
    onSelectRole: (NexusRole) -> Unit,
    onToggleMfa: (Boolean) -> Unit,
    onDispatchHandoff: (String, String, String, PrivilegedAction) -> Unit,
    onCreateCustomAgent: (String, String, String) -> Unit = { _, _, _ -> },
    onAddDevTask: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onAdvanceDevTask: (String) -> Unit = {},
    onExportRecoverySnapshot: () -> Unit = {},
    onRestoreRecoverySnapshot: () -> Unit = {},
    onOpenAiStudio: () -> Unit
) {
    var taskTitle by rememberSaveable { mutableStateOf("Scan IP registry for missing ownership deeds") }
    var selectedAction by rememberSaveable { mutableStateOf(PrivilegedAction.AUDIT_IP_REGISTRY) }
    var newAgentName by rememberSaveable { mutableStateOf("") }
    var newAgentModel by rememberSaveable { mutableStateOf("Gemini (Firebase AI Logic)") }
    var newAgentTools by rememberSaveable { mutableStateOf("ip_reconciler, ledger_auditor") }
    var newDevTaskTitle by rememberSaveable { mutableStateOf("") }
    var newDevTaskNeedsApproval by rememberSaveable { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_content_ai_lab_security"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "PHASES 9 & 11 · AI DEV LAB & SECURITY RBAC",
                subtitle = "Auditable Agent Identities · Role Matrix · Rate Limiter · Approval Queue",
                trailing = {
                    OutlinedButton(onClick = onOpenAiStudio, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("AI Studio")
                    }
                }
            )
        }
        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Shield, contentDescription = "RBAC Role", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("ACTIVE RBAC ROLE & MFA POLICY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NexusRole.entries.forEach { role ->
                        FilterChip(
                            selected = state.activeRole == role,
                            onClick = { onSelectRole(role) },
                            label = { Text(role.label) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = state.mfaVerified, onCheckedChange = onToggleMfa)
                    Text("MFA / Device-lock verified for privileged operations", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    text = "Bridge rate-limit quota remaining (60s window): ${state.rateLimitRemaining} requests.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            TerminalCard {
                Text("AGENT-TO-AGENT HANDOFF DISPATCH", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = taskTitle,
                    onValueChange = { taskTitle = it },
                    label = { Text("Task Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        PrivilegedAction.AUDIT_IP_REGISTRY,
                        PrivilegedAction.SIMULATE_TRANSACTION,
                        PrivilegedAction.STAGE_CONTRACT_MANIFEST,
                        PrivilegedAction.BROADCAST_MAINNET_TX,
                        PrivilegedAction.DEPLOY_OR_UPGRADE_CONTRACT
                    ).forEach { act ->
                        FilterChip(
                            selected = selectedAction == act,
                            onClick = { selectedAction = act },
                            label = { Text(act.label.take(20)) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        onDispatchHandoff("agent-meta-muse-ops", "agent-contract-sentinel", taskTitle, selectedAction)
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_dispatch_agent_handoff")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = "Dispatch handoff", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Dispatch & Enforce Permission Check")
                }
            }
        }
        item {
            TerminalCard {
                Text("CREATE NON-CUSTODIAL AI AGENT", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(value = newAgentName, onValueChange = { newAgentName = it }, label = { Text("Agent Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(value = newAgentModel, onValueChange = { newAgentModel = it }, label = { Text("Model Binding") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(value = newAgentTools, onValueChange = { newAgentTools = it }, label = { Text("Permitted Tools (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        onCreateCustomAgent(newAgentName, newAgentModel, newAgentTools)
                        newAgentName = ""
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_create_ai_agent")
                ) { Text("Register Agent (SHA-256 Identity)") }
            }
        }
        item {
            TerminalCard {
                Text("PHASE 11 · ENCRYPTED DISASTER RECOVERY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Exports SHA-256-sealed operational snapshots (ledger, manifests, payouts, agents, permissions) to AES-256-GCM Nexus Drive. Never exports private keys.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onExportRecoverySnapshot,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_recovery")
                    ) { Text("Export Backup", maxLines = 1) }
                    OutlinedButton(
                        onClick = onRestoreRecoverySnapshot,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_restore_recovery")
                    ) { Text("Verify & Restore", maxLines = 1) }
                }
                state.recoveryStatusMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            TerminalCard {
                Text("PHASE 8 · META MUSE DEV TASK TRACKER (${state.devTasks.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(value = newDevTaskTitle, onValueChange = { newDevTaskTitle = it }, label = { Text("New Development / Ops Task") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = newDevTaskNeedsApproval, onCheckedChange = { newDevTaskNeedsApproval = it })
                        Text("Requires Founder approval", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            if (newDevTaskTitle.isNotBlank()) {
                                onAddDevTask(newDevTaskTitle, "Nexus", newDevTaskNeedsApproval)
                                newDevTaskTitle = ""
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Add") }
                }
                state.devTasks.take(8).forEach { dt ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onAdvanceDevTask(dt.taskId) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${dt.taskId} · ${dt.title}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        StatusPill(
                            label = dt.status.label,
                            tone = when (dt.status) {
                                MuseDevTaskStatus.DONE -> StatusTone.SUCCESS
                                MuseDevTaskStatus.AWAITING_APPROVAL -> StatusTone.WARNING
                                else -> StatusTone.VOLT
                            }
                        )
                    }
                }
            }
        }
        items(state.aiAgents, key = { it.agentId }) { ag ->
            TerminalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(ag.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    StatusPill(label = ag.role.label.take(18), tone = StatusTone.VOLT)
                }
                Text("Model: ${ag.modelBinding} · Tools: ${ag.permittedTools.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("ID Hash: ${ag.identityFingerprintSha256.take(24)}… · Runs: ${ag.runsCompleted}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
            }
        }
        items(state.agentHandoffs.take(10), key = { it.handoffId }) { h ->
            TerminalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${h.handoffId}: ${h.taskTitle}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    StatusPill(
                        label = h.status,
                        tone = if (h.status == "COMPLETED") StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Text("${h.fromAgentId} → ${h.toAgentId} · ${h.requestedAction.label}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

private fun fmt2(v: Double): String = String.format(Locale.US, "%,.2f", if (v.isFinite()) v else 0.0)
