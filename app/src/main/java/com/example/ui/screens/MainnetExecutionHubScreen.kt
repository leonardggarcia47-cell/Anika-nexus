package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AssetEntity
import com.example.data.local.TrackedTransactionEntity
import com.example.domain.AnikaConstants
import com.example.domain.BaseMainnetTransactionEngine
import com.example.domain.IpAccountingAndReconciliationEngine
import com.example.domain.IpCollateralPosition
import com.example.domain.MasterIpAccountingReport
import com.example.domain.TxStageOutcome
import com.example.domain.VaultCollateralState
import com.example.ui.MainnetExecutionUiState
import com.example.ui.SocUiActions
import com.example.ui.ToolCenterUiActions
import com.example.domain.NexusRole
import com.example.domain.PrivilegedAction
import com.example.domain.SmartContractTemplate
import com.example.ui.ROUTE_AI_STUDIO
import com.example.ui.components.AiLabAndSecurityTab
import com.example.ui.components.MasterCommandCenterTab
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.SecurityOperationsCenterTab
import com.example.ui.components.SmartContractFactoryTab
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.AssetPortfolioUiActions
import com.example.ui.CoinbaseFactoryUiActions
import com.example.ui.IfsConnectorUiActions
import com.example.ui.SunoIpTechUiActions
import com.example.ui.AiDeveloperWorkbenchUiActions
import com.example.ui.UniversalPlatformUiActions
import com.example.ui.components.CoinbaseContractFactoryTab
import com.example.ui.components.EducationAndMarineResearchTab
import com.example.ui.components.IfsConnectorTab
import com.example.ui.components.LiveIntegrationGatewayTab
import com.example.ui.components.MotionPictureAndDocsTab
import com.example.ui.components.UniversalAgentRuntimeTab
import com.example.ui.components.UniversalAssetPortfolioTab
import com.example.ui.components.UniversalLedgerAndTreasuryTab
import com.example.ui.components.UniversalMonitoringAndReconcileTab
import com.example.ui.components.UniversalToolCenterTab
import com.example.ui.components.WalletActivationTab
import com.example.ui.components.formatUsd
import com.example.util.DriveDocumentCategory
import java.math.BigDecimal
import java.util.Locale

@Composable
fun MainnetExecutionHubScreen(
    state: MainnetExecutionUiState,
    assets: List<AssetEntity>,
    vaultPositions: List<IpCollateralPosition>,
    trackedTransactions: List<TrackedTransactionEntity>,
    walletAddress: String,
    onNavigateBack: () -> Unit,
    onOpenWeb3BrowserDrive: () -> Unit,
    onRecomputeReport: () -> Unit,
    onInspectBaseMainnet: () -> Unit,
    onRecordAppraisal: (Long, String, String, String, String) -> Unit,
    onBuildAndSimulateTx: (String, String, String, String) -> Unit,
    onAuthorizeTx: () -> Unit,
    onSignAndBroadcastLocal: () -> Unit,
    onVerifyReceipt: (String) -> Unit,
    onRunMuseAudit: () -> Unit,
    onRunMuseReceiptSweep: () -> Unit,
    onSaveReportToDrive: (String, DriveDocumentCategory, String) -> Unit,
    onConnectEmbeddedKeystore: () -> Unit = {},
    onGenerateSealedKeystore: () -> Unit = {},
    onConnectExternalAddress: (String) -> Unit = {},
    onVerifyEmbeddedOwnership: () -> Unit = {},
    onVerifyExternalSignature: (String) -> Unit = {},
    onDisconnectWallet: () -> Unit = {},
    onNavigateRoute: (String) -> Unit = {},
    onAnalyzeContractTemplate: (SmartContractTemplate, String) -> Unit = { _, _ -> },
    onStageContractManifest: (SmartContractTemplate, String, Boolean) -> Unit = { _, _, _ -> },
    onPostJournalEntry: (String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onComputeRoyaltySplit: (String, String) -> Unit = { _, _ -> },
    onSchedulePayout: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onSelectRbacRole: (NexusRole) -> Unit = {},
    onToggleMfa: (Boolean) -> Unit = {},
    onDispatchAgentHandoff: (String, String, String, PrivilegedAction) -> Unit = { _, _, _, _ -> },
    onSpeedUpPendingTx: (String) -> Unit = {},
    onCancelPendingTx: (String) -> Unit = {},
    onRunMuseMissingDocsAudit: () -> Unit = {},
    onQueueUpgradeTimelock: (String, String, String) -> Unit = { _, _, _ -> },
    onRouteScheduledPayout: (String) -> Unit = {},
    onStageTokenIssuance: (String, String, String, String, String, Boolean, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onStageTokenRedemption: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onCreateCustomAgent: (String, String, String) -> Unit = { _, _, _ -> },
    onAddDevTask: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onAdvanceDevTask: (String) -> Unit = {},
    onExportRecoverySnapshot: () -> Unit = {},
    onRestoreRecoverySnapshot: () -> Unit = {},
    socActions: SocUiActions = SocUiActions(),
    toolCenterActions: ToolCenterUiActions = ToolCenterUiActions(),
    portfolioActions: AssetPortfolioUiActions = AssetPortfolioUiActions(),
    ifsActions: IfsConnectorUiActions = IfsConnectorUiActions(),
    cdpFactoryActions: CoinbaseFactoryUiActions = CoinbaseFactoryUiActions(),
    universalActions: UniversalPlatformUiActions = UniversalPlatformUiActions(),
    sunoIpActions: SunoIpTechUiActions = SunoIpTechUiActions(),
    aiDevActions: AiDeveloperWorkbenchUiActions = AiDeveloperWorkbenchUiActions()
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        "Command Center",
        "Wallet Activation",
        "IP Accounting",
        "Vault Reconcile",
        "10-Step Tx Engine",
        "Contract Factory",
        "Ledger & Treasury",
        "AI Lab & Security",
        "Meta Muse Agent",
        "Security SOC",
        "Tool Center",
        "Asset Portfolio",
        "IFS Connector",
        "Coinbase Factory",
        "Agent Network",
        "Live Gateway",
        "Motion Picture",
        "Docs & E-Sign",
        "Education",
        "Marine Research",
        "Monitoring & Bus",
        "AI Dev & Base Engineering"
    )

    LaunchedEffect(assets.size, vaultPositions.size, trackedTransactions.size, walletAddress) {
        onRecomputeReport()
        universalActions.onReconcileAllAssets()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("mainnet_execution_hub_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.size(48.dp).testTag("btn_mainnet_hub_back")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "BASE MAINNET EXECUTION & IP ACCOUNTING",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Chain 8453 · Policy: 0.05 ETH/tx · 0.10 ETH/day · Non-Autonomous",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onOpenWeb3BrowserDrive,
                modifier = Modifier.size(48.dp).testTag("btn_open_web3_browser_from_hub")
            ) {
                Icon(Icons.Filled.Language, contentDescription = "Open Web3 Browser and Encrypted Drive", tint = MaterialTheme.colorScheme.primary)
            }
        }

        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("tab_mainnet_hub_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> MasterCommandCenterTab(
                state = state,
                trackedTransactions = trackedTransactions,
                onSelectHubTab = { idx -> selectedTab = idx.coerceIn(0, tabs.lastIndex) },
                onNavigateRoute = onNavigateRoute,
                onRefreshMainnet = onInspectBaseMainnet
            )
            1 -> WalletActivationTab(
                state = state,
                onConnectEmbeddedKeystore = onConnectEmbeddedKeystore,
                onGenerateSealedKeystore = onGenerateSealedKeystore,
                onConnectExternalAddress = onConnectExternalAddress,
                onVerifyEmbeddedOwnership = onVerifyEmbeddedOwnership,
                onVerifyExternalSignature = onVerifyExternalSignature,
                onVerifyChainAndBalance = onInspectBaseMainnet,
                onDisconnectWallet = onDisconnectWallet
            )
            2 -> IpAccountingTab(
                report = state.masterReport,
                onRecompute = onRecomputeReport,
                onRecordAppraisal = onRecordAppraisal,
                onSaveReportToDrive = onSaveReportToDrive
            )
            3 -> VaultReconciliationTab(
                report = state.masterReport,
                onSaveReportToDrive = onSaveReportToDrive
            )
            4 -> TenStepTxEngineTab(
                state = state,
                trackedTransactions = trackedTransactions,
                onInspectBaseMainnet = onInspectBaseMainnet,
                onBuildAndSimulate = onBuildAndSimulateTx,
                onAuthorize = onAuthorizeTx,
                onSignAndBroadcastLocal = onSignAndBroadcastLocal,
                onVerifyReceipt = onVerifyReceipt,
                onSpeedUpPendingTx = onSpeedUpPendingTx,
                onCancelPendingTx = onCancelPendingTx
            )
            5 -> SmartContractFactoryTab(
                state = state,
                onAnalyzeTemplate = onAnalyzeContractTemplate,
                onStageManifest = onStageContractManifest,
                onQueueUpgradeTimelock = onQueueUpgradeTimelock
            )
            6 -> UniversalLedgerAndTreasuryTab(
                state = state,
                onPostJournalEntry = onPostJournalEntry,
                onComputeRoyaltySplit = onComputeRoyaltySplit,
                onSchedulePayout = onSchedulePayout,
                onRouteScheduledPayout = { id ->
                    onRouteScheduledPayout(id)
                    selectedTab = 4
                },
                onStageTokenIssuance = onStageTokenIssuance,
                onStageTokenRedemption = onStageTokenRedemption
            )
            7 -> AiLabAndSecurityTab(
                state = state,
                onSelectRole = onSelectRbacRole,
                onToggleMfa = onToggleMfa,
                onDispatchHandoff = onDispatchAgentHandoff,
                onCreateCustomAgent = onCreateCustomAgent,
                onAddDevTask = onAddDevTask,
                onAdvanceDevTask = onAdvanceDevTask,
                onExportRecoverySnapshot = onExportRecoverySnapshot,
                onRestoreRecoverySnapshot = onRestoreRecoverySnapshot,
                onOpenAiStudio = { onNavigateRoute(ROUTE_AI_STUDIO) }
            )
            8 -> MetaMuseAgentTab(
                state = state,
                onInspectBaseMainnet = onInspectBaseMainnet,
                onRunMuseAudit = onRunMuseAudit,
                onRunMuseReceiptSweep = onRunMuseReceiptSweep,
                onRunMuseMissingDocsAudit = onRunMuseMissingDocsAudit,
                onStageSampleSimulation = {
                    selectedTab = 4
                    onBuildAndSimulateTx(
                        AnikaConstants.GARCIA_CONTRACT_ADDRESS,
                        "0",
                        "0x",
                        "Meta Muse read-only zero-ETH Base Mainnet simulation"
                    )
                },
                onOpenWeb3BrowserDrive = onOpenWeb3BrowserDrive
            )
            9 -> SecurityOperationsCenterTab(
                state = state,
                actions = socActions
            )
            10 -> UniversalToolCenterTab(
                state = state,
                actions = toolCenterActions,
                onAnalyzeContractTemplate = onAnalyzeContractTemplate,
                onStageContractManifest = onStageContractManifest,
                onInspectNftContract = socActions.onInspectNftContract
            )
            11 -> UniversalAssetPortfolioTab(
                state = state,
                roomAssets = assets,
                defaultOwnerWallet = walletAddress,
                actions = portfolioActions,
                onSaveReportToDrive = onSaveReportToDrive,
                sunoIpActions = sunoIpActions
            )
            12 -> IfsConnectorTab(
                state = state,
                actions = ifsActions,
                onOpenPortfolioTab = { selectedTab = 11 },
                onSaveReportToDrive = onSaveReportToDrive
            )
            13 -> CoinbaseContractFactoryTab(
                state = state,
                defaultWalletAddress = walletAddress,
                actions = cdpFactoryActions,
                onOpenPortfolioTab = { selectedTab = 11 },
                onSaveReportToDrive = onSaveReportToDrive
            )
            14 -> UniversalAgentRuntimeTab(
                state = state,
                actions = universalActions
            )
            15 -> LiveIntegrationGatewayTab(
                state = state,
                actions = universalActions
            )
            16 -> MotionPictureAndDocsTab(
                state = state,
                initialMode = 0,
                actions = universalActions
            )
            17 -> MotionPictureAndDocsTab(
                state = state,
                initialMode = 1,
                actions = universalActions
            )
            18 -> EducationAndMarineResearchTab(
                state = state,
                initialFilter = "EDUCATION",
                actions = universalActions
            )
            19 -> EducationAndMarineResearchTab(
                state = state,
                initialFilter = "MARINE",
                actions = universalActions
            )
            20 -> UniversalMonitoringAndReconcileTab(
                state = state,
                actions = universalActions,
                onRefreshMainnet = onInspectBaseMainnet
            )
            21 -> AiDeveloperAndBaseEngineeringScreen(
                state = state,
                actions = aiDevActions,
                onNavigateBack = { selectedTab = 0 }
            )
        }
    }
}

@Composable
private fun IpAccountingTab(
    report: MasterIpAccountingReport?,
    onRecompute: () -> Unit,
    onRecordAppraisal: (Long, String, String, String, String) -> Unit,
    onSaveReportToDrive: (String, DriveDocumentCategory, String) -> Unit
) {
    val context = LocalContext.current
    var appraisalAssetIdInput by rememberSaveable { mutableStateOf("") }
    var appraisalUsdInput by rememberSaveable { mutableStateOf("") }
    var appraiserNameInput by rememberSaveable { mutableStateOf("") }
    var showAllRecords by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_content_ip_accounting"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "MASTER IP ASSET ACCOUNTING",
                subtitle = "Owner-defined values strictly separated from independent appraisals. Zero assets omitted or merged.",
                trailing = {
                    IconButton(onClick = onRecompute, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh IP accounting")
                    }
                }
            )
        }
        if (report == null) {
            item { Text("Computing IP accounting report…") }
            return@LazyColumn
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile("ASSETS", report.totalAssets.toString(), modifier = Modifier.weight(1f))
                MetricTile("ANCHORED", report.totalAnchored.toString(), modifier = Modifier.weight(1f))
                MetricTile("OWNER VAL*", formatUsd(report.totalOwnerDefinedUsd), modifier = Modifier.weight(1f))
                MetricTile("APPRAISED", formatUsd(report.totalIndependentAppraisedUsd), modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "*Owner-defined (self-reported) total is kept separate from ${report.independentAppraisedAssetCount} independently appraised asset(s). Duplicates flagged: ${report.duplicates.size}.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            TerminalCard(highlightBorder = true) {
                Text("MUSIC CATALOG ACCOUNTING (SUNO & GARCIA SOUNDS)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                val m = report.musicReport
                Text(
                    text = "Bundled Public Suno: ${m.bundledPublicSunoCount} tracks · Registered in Vault DB: ${m.registeredMusicAssetCount} (${m.sunoTaggedAssetCount} Suno-tagged, ${m.customOrOtherMusicCount} other)\n" +
                        "Anchored on Base 8453: ${m.anchoredMusicCount} · On-Chain Locked: ${m.lockedCollateralMusicCount} · Duplicate Groups: ${m.duplicateMusicGroupsCount}\n" +
                        "Owner-Defined Total: ${formatUsd(m.totalMusicOwnerDefinedUsd)} · Independent Appraised: ${formatUsd(m.totalMusicIndependentAppraisedUsd)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            TerminalCard {
                Text("CATEGORY TOTALS (${report.categoryTotals.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                if (report.categoryTotals.isEmpty()) {
                    Text("No assets registered yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    report.categoryTotals.forEach { cat ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${cat.category.label} (${cat.assetCount})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("Owner ${formatUsd(cat.ownerDefinedTotalUsd)} | Indep ${formatUsd(cat.independentAppraisedTotalUsd)}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val md = IpAccountingAndReconciliationEngine.exportMarkdownReport(report)
                            copyClip(context, "IP Accounting Report (MD)", md)
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_copy_ip_report_md")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy report", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy MD", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            val json = IpAccountingAndReconciliationEngine.exportJsonReport(report)
                            onSaveReportToDrive("IP Accounting Snapshot (${report.totalAssets})", DriveDocumentCategory.VALUATION_RECORD, json)
                            Toast.makeText(context, "Saved encrypted snapshot to Drive", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_save_ip_report_drive")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = "Encrypt to drive", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Encrypted", maxLines = 1)
                    }
                }
            }
        }
        item {
            TerminalCard {
                Text("ATTACH INDEPENDENT APPRAISAL (PRESERVES OWNER VALUE)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = appraisalAssetIdInput,
                        onValueChange = { appraisalAssetIdInput = it },
                        label = { Text("Asset #ID") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                    OutlinedTextField(
                        value = appraisalUsdInput,
                        onValueChange = { appraisalUsdInput = it },
                        label = { Text("Appraised ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.1f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = appraiserNameInput,
                        onValueChange = { appraiserNameInput = it },
                        label = { Text("Independent Appraiser / Firm") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val id = appraisalAssetIdInput.trim().toLongOrNull() ?: return@Button
                            onRecordAppraisal(id, appraisalUsdInput, appraiserNameInput, "2026-12-06", "")
                            appraisalUsdInput = ""
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_attach_appraisal")
                    ) { Text("Save") }
                }
            }
        }
        if (report.duplicates.isNotEmpty()) {
            item {
                TerminalCard {
                    Text("FLAGGED DUPLICATE CANDIDATES (${report.duplicates.size} — NONE MERGED)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(4.dp))
                    report.duplicates.take(15).forEach { grp ->
                        Text(
                            text = "[${grp.reason}] IDs ${grp.assetRowIds.joinToString(", ")} · ${grp.titles.firstOrNull().orEmpty().take(36)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
        val visible = if (showAllRecords) report.records else report.records.take(30)
        items(visible, key = { it.rowId }) { rec ->
            TerminalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("#${rec.rowId} ${rec.title}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    StatusPill(
                        label = if (rec.isAnchoredOnChain) "ANCHORED" else "LOCAL",
                        tone = if (rec.isAnchoredOnChain) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Text(
                    text = "${rec.classifiedCategory.label} · ${rec.tokenSymbol} · recordId ${rec.recordIdHex.take(14)}…",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Owner-Defined: ${formatUsd(rec.ownerDefinedValuationUsd)} | Independent: ${rec.independentAppraisalUsd?.let { formatUsd(it) } ?: "Unappraised"}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Ownership: ${rec.ownerWalletAddress.take(12)}… | Collateral: ${rec.collateralState.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (report.records.size > 30) {
            item {
                OutlinedButton(
                    onClick = { showAllRecords = !showAllRecords },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(if (showAllRecords) "Show First 30" else "Show All ${report.records.size} Identifiable Records")
                }
            }
        }
    }
}

@Composable
private fun VaultReconciliationTab(
    report: MasterIpAccountingReport?,
    onSaveReportToDrive: (String, DriveDocumentCategory, String) -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_content_vault_reconcile"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "IP-TO-VAULT RECONCILIATION",
                subtitle = "Collateral status tracked independently from asset ownership & provenance."
            )
        }
        val v = report?.vaultReport
        if (v == null) {
            item { Text("Loading vault reconciliation…") }
            return@LazyColumn
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile("REGISTRY", v.totalRegistryAssets.toString(), modifier = Modifier.weight(1f))
                MetricTile("ON-CHAIN", v.activeLockedPositions.toString(), modifier = Modifier.weight(1f))
                MetricTile("AVAILABLE", v.unencumberedAssetsCount.toString(), modifier = Modifier.weight(1f))
                MetricTile("FLAGS", v.discrepancies.size.toString(), modifier = Modifier.weight(1f))
            }
        }
        item {
            TerminalCard(highlightBorder = true) {
                Text("RECONCILIATION TOTALS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Receipt-Verified Anchored: ${v.anchoredWithReceiptCount} · Pending Base Txs: ${v.pendingOnChainTxCount}\n" +
                        "On-Chain Locked Collateral: ${formatUsd(v.lockedCollateralValuationUsd)} · Active Debt: ${formatUsd(v.totalOutstandingDebtUsd)}\n" +
                        "Liquidated Positions: ${v.liquidatedPositions} · Orphan Vault Positions: ${v.orphanVaultPositions.size}",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val md = IpAccountingAndReconciliationEngine.exportMarkdownReport(report)
                        onSaveReportToDrive("Vault Reconciliation (${v.discrepancies.size} flags)", DriveDocumentCategory.IP_DOCUMENT, md)
                        Toast.makeText(context, "Saved vault reconciliation to Encrypted Drive", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_vault_reconcile_drive")
                ) {
                    Icon(Icons.Filled.Folder, contentDescription = "Save report", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Archive Signed Reconciliation to Encrypted Drive")
                }
            }
        }
        if (v.discrepancies.isEmpty()) {
            item {
                TerminalCard {
                    Text("Zero discrepancies flagged between IP Registry and Vault.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            items(v.discrepancies.take(50)) { d ->
                TerminalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(d.code, style = MaterialTheme.typography.labelLarge, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        StatusPill(
                            label = d.severity,
                            tone = when (d.severity) {
                                "ERROR" -> StatusTone.ERROR
                                "WARN" -> StatusTone.WARNING
                                else -> StatusTone.VOLT
                            }
                        )
                    }
                    Text(d.subject, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text(d.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun TenStepTxEngineTab(
    state: MainnetExecutionUiState,
    trackedTransactions: List<TrackedTransactionEntity>,
    onInspectBaseMainnet: () -> Unit,
    onBuildAndSimulate: (String, String, String, String) -> Unit,
    onAuthorize: () -> Unit,
    onSignAndBroadcastLocal: () -> Unit,
    onVerifyReceipt: (String) -> Unit,
    onSpeedUpPendingTx: (String) -> Unit,
    onCancelPendingTx: (String) -> Unit
) {
    val context = LocalContext.current
    var toInput by rememberSaveable { mutableStateOf(AnikaConstants.GARCIA_CONTRACT_ADDRESS) }
    var valueEthInput by rememberSaveable { mutableStateOf("0.0") }
    var calldataInput by rememberSaveable { mutableStateOf("0x") }
    var noteInput by rememberSaveable { mutableStateOf("") }
    var confirmChecked by rememberSaveable { mutableStateOf(false) }
    var externalTxHashInput by rememberSaveable { mutableStateOf("") }

    val spent24h = remember(state.spendHistory) {
        BaseMainnetTransactionEngine.computeRolling24hSpendEth(state.spendHistory)
    }
    val dailyRatio = (spent24h.toFloat() / BaseMainnetTransactionEngine.MAX_DAILY_ETH.toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_content_tx_engine"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Wallet", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("BASE MAINNET WALLET & POLICY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    StatusPill(
                        label = if (state.hasLocalKeystoreSigner) "KEYSTORE READY" else "EXTERNAL WALLET",
                        tone = if (state.hasLocalKeystoreSigner) StatusTone.SUCCESS else StatusTone.VOLT
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Address: ${state.activeWalletAddress}\nPrivate keys & seed phrases are NEVER displayed or exported.",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.walletSnapshot?.let { ws ->
                    Text(
                        text = "Balance: ${ws.ethBalance.stripTrailingZeros().toPlainString()} ETH · Nonce: ${ws.transactionCount} · Block #${ws.latestBlockNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Rolling 24h Spend: ${spent24h.stripTrailingZeros().toPlainString()} / ${BaseMainnetTransactionEngine.MAX_DAILY_ETH} ETH (Max ${BaseMainnetTransactionEngine.MAX_PER_TX_ETH} ETH/tx)",
                    style = MaterialTheme.typography.labelSmall
                )
                LinearProgressIndicator(progress = { dailyRatio }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                OutlinedButton(
                    onClick = onInspectBaseMainnet,
                    enabled = !state.isRefreshingChain,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_tx_refresh_mainnet")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh RPC", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (state.isRefreshingChain) "Syncing Base 8453…" else "Verify Base Mainnet RPC & Balance")
                }
            }
        }

        item {
            TerminalCard {
                Text("1–4. BUILD, VALIDATE, SIMULATE & CHECK POLICY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = toInput,
                    onValueChange = { toInput = it },
                    label = { Text("Recipient / Contract (0x…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_tx_to")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = valueEthInput,
                        onValueChange = { valueEthInput = it },
                        label = { Text("Value (ETH <= 0.05)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_tx_value_eth")
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Memo") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = calldataInput,
                    onValueChange = { calldataInput = it },
                    label = { Text("Calldata Hex (0x for ETH transfer)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_tx_calldata")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        confirmChecked = false
                        onBuildAndSimulate(toInput, valueEthInput, calldataInput, noteInput)
                    },
                    enabled = !state.isRunningPipelineStep,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_tx_simulate")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Simulate transaction", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (state.isRunningPipelineStep) "Simulating on Base 8453…" else "Run Steps 1–4: Build & Simulate")
                }
            }
        }

        item {
            TerminalCard {
                Text("5–7. EXPLICIT AUTHORIZATION, SIGN & BROADCAST", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                state.pipeline.authorizationPrompt?.let { prompt ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(prompt, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = confirmChecked,
                        onCheckedChange = { confirmChecked = it },
                        modifier = Modifier.testTag("chk_tx_explicit_auth")
                    )
                    Text("I reviewed recipient, ETH value, calldata, and policy limits and explicitly authorize signing.", style = MaterialTheme.typography.labelSmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onAuthorize,
                        enabled = confirmChecked && !state.pipeline.userAuthorized && state.pipeline.policyVerdict?.allowed == true,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_tx_authorize")
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = "Authorize", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (state.pipeline.userAuthorized) "Authorized" else "5. Authorize", maxLines = 1)
                    }
                    Button(
                        onClick = onSignAndBroadcastLocal,
                        enabled = state.pipeline.userAuthorized && !state.isRunningPipelineStep,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_tx_sign_broadcast")
                    ) {
                        Text("6–7. Sign & Send", maxLines = 1)
                    }
                }
                state.pipeline.eip681ExternalUri?.let { uri ->
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) }
                                .onFailure { copyClip(context, "EIP-681 URI", uri) }
                        },
                        enabled = state.pipeline.userAuthorized,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open external wallet", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign in External Wallet (Coinbase / MetaMask EIP-681)")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(6.dp))
                Text("8–10. VERIFY ACTUAL BASE MAINNET RECEIPT", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = externalTxHashInput,
                        onValueChange = { externalTxHashInput = it },
                        label = { Text("0x Tx Hash (66 chars)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_receipt_tx_hash")
                    )
                    OutlinedButton(
                        onClick = { onVerifyReceipt(externalTxHashInput.ifBlank { state.pipeline.broadcastTxHash.orEmpty() }) },
                        enabled = !state.isRunningPipelineStep,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_verify_receipt")
                    ) { Text("Verify") }
                }
                state.pipelineBanner?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                state.pipelineError?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        item {
            TerminalCard {
                Text("10-STEP PIPELINE STATUS (${state.pipeline.finalStatus.label})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                state.pipeline.stages.forEach { st ->
                    val tone = when (st.outcome) {
                        TxStageOutcome.PASSED, TxStageOutcome.CONFIRMED -> StatusTone.SUCCESS
                        TxStageOutcome.AWAITING_AUTH, TxStageOutcome.PENDING_RECEIPT, TxStageOutcome.IN_PROGRESS -> StatusTone.WARNING
                        TxStageOutcome.BLOCKED_POLICY, TxStageOutcome.REVERTED, TxStageOutcome.FAILED -> StatusTone.ERROR
                        TxStageOutcome.NOT_STARTED -> StatusTone.VOLT
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${st.stage.stepNumber}. ${st.stage.label}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            if (st.detail.isNotBlank()) {
                                Text(st.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        StatusPill(label = st.outcome.label, tone = tone)
                    }
                }
            }
        }

        if (state.pendingNonceEntries.isNotEmpty()) {
            item {
                TerminalCard(highlightBorder = true) {
                    Text("NONCE RECOVERY · PENDING BROADCASTS (${state.pendingNonceEntries.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    state.pendingNonceEntries.forEach { entry ->
                        Text(
                            text = "Nonce ${entry.nonce} · ${entry.txHash.take(14)}… · ${entry.valueEth.stripTrailingZeros().toPlainString()} ETH",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onSpeedUpPendingTx(entry.txHash) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Speed-Up (+15%)", maxLines = 1) }
                            OutlinedButton(
                                onClick = { onCancelPendingTx(entry.txHash) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Cancel (0 ETH)", maxLines = 1) }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }

        item {
            TerminalCard {
                Text("RECENT PERMANENT ACTIVITY LEDGER (${trackedTransactions.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                if (trackedTransactions.isEmpty()) {
                    Text("No Base Mainnet transactions recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    trackedTransactions.take(10).forEach { tx ->
                        Text(
                            text = "[${tx.status}] ${tx.txHash.take(14)}… · blk ${tx.receiptBlock ?: "pending"} · ${tx.note.take(28)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaMuseAgentTab(
    state: MainnetExecutionUiState,
    onInspectBaseMainnet: () -> Unit,
    onRunMuseAudit: () -> Unit,
    onRunMuseReceiptSweep: () -> Unit,
    onRunMuseMissingDocsAudit: () -> Unit,
    onStageSampleSimulation: () -> Unit,
    onOpenWeb3BrowserDrive: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_content_meta_muse_agent"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "META MUSE EXECUTION AGENT",
                subtitle = "Inspects Base 8453, audits IP, reconciles vault & prepares simulations. Zero autonomous spending.",
                trailing = {
                    StatusPill(
                        label = if (state.museAuditChainValid) "CHAIN INTACT" else "TAMPER ALERT",
                        tone = if (state.museAuditChainValid) StatusTone.SUCCESS else StatusTone.ERROR
                    )
                }
            )
        }
        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = "Meta Muse", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AGENT ACTIONS (POLICY-GATED)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onInspectBaseMainnet,
                        enabled = !state.isRefreshingChain,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_muse_inspect_chain")
                    ) { Text("Inspect Base 8453", maxLines = 1) }
                    Button(
                        onClick = onRunMuseAudit,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_muse_audit_ip")
                    ) { Text("Audit IP & Vault", maxLines = 1) }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onStageSampleSimulation,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_muse_prepare_tx")
                    ) { Text("Prepare & Simulate Tx", maxLines = 1) }
                    OutlinedButton(
                        onClick = onRunMuseReceiptSweep,
                        enabled = !state.museAgentBusy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_muse_verify_receipts")
                    ) { Text("Verify Receipts", maxLines = 1) }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onRunMuseMissingDocsAudit,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_muse_doc_gaps")
                    ) { Text("Check Missing Docs", maxLines = 1) }
                    OutlinedButton(
                        onClick = onOpenWeb3BrowserDrive,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = "Open Browser and Drive", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Browser & Drive", maxLines = 1)
                    }
                }
                state.museLastReport?.let { rep ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(rep, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            TerminalCard {
                Text("HONEST STATUS MATRIX", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                val rows = listOf(
                    "AnikaIPCatalog Target (0x94f1…4bF)" to "CONFIGURED",
                    "AnikaIPLiquidatorConnector.sol" to "PENDING DEPLOY",
                    "10-Step Tx Engine (0.05/0.10 ETH)" to "IMPLEMENTED",
                    "Master IP Accounting & Deduplication" to "IMPLEMENTED",
                    "Vault Reconciliation & Discrepancies" to "IMPLEMENTED",
                    "Web3 DApp Browser + Encrypted Drive" to "IMPLEMENTED",
                    "Hardware Wallet / Autonomous Spend" to "BLOCKED BY POLICY"
                )
                rows.forEach { (name, status) ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Text(status, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item {
            TerminalCard {
                Text("IMMUTABLE SHA-256 CHAINED AUDIT TRAIL (${state.museAuditTrail.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                state.museAuditTrail.take(20).forEach { entry ->
                    Text(
                        text = "#${entry.sequence} [${entry.classification}] ${entry.action}: ${entry.summary}\n  hash=${entry.entryHash.take(18)}… prev=${entry.previousHash.take(12)}…",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

private fun copyClip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}
