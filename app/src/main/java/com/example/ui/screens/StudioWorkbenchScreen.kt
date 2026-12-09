package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AssetEntity
import com.example.domain.AbiEncodedPayload
import com.example.domain.AdvisoryValuationResult
import com.example.domain.AudioConversionResult
import com.example.domain.BaseL2FeeEstimate
import com.example.domain.BaseL2GasOperation
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.BuildProvenanceSnapshot
import com.example.domain.DeviceHardwareSnapshot
import com.example.domain.GarciaSoundsAudioEngine
import com.example.domain.Gsmc2CalldataAction
import com.example.domain.HardwareLabSnapshot
import com.example.domain.InternalStorageToolsEngine
import com.example.domain.IpLiquidatorAssetClass
import com.example.domain.LiquidatorGoal
import com.example.domain.LiquidatorPledge
import com.example.domain.LoanCurrency
import com.example.domain.PcmMasterSizeEstimate
import com.example.domain.StudioWorkbenchEngine
import com.example.domain.TokenizationMetadataRecord
import com.example.domain.WavDspInspectionReport
import com.example.ui.AnikaUiState
import com.example.ui.components.IpLiquidatorConnectorSection
import com.example.ui.components.IpLiquidatorConnectorUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatUsd
import java.math.BigDecimal
import java.util.Locale

data class StudioWorkbenchUiState(
    val selectedClass: IpLiquidatorAssetClass = IpLiquidatorAssetClass.MUSIC,
    val valuationResult: AdvisoryValuationResult? = null,
    val valuationError: String? = null,
    val goals: List<LiquidatorGoal> = emptyList(),
    val pledges: List<LiquidatorPledge> = emptyList(),
    val tokenizationRecords: List<TokenizationMetadataRecord> = emptyList(),
    val liquidatorMessage: String? = null,
    val liquidatorError: String? = null,
    val isInspectingWav: Boolean = false,
    val wavDspReport: WavDspInspectionReport? = null,
    val wavDspError: String? = null,
    val selectedGasOp: BaseL2GasOperation = BaseL2GasOperation.GSMC2_ISSUE,
    val gasFeeEstimate: BaseL2FeeEstimate? = null,
    val selectedGsmc2Action: Gsmc2CalldataAction = Gsmc2CalldataAction.ISSUE,
    val gsmc2EncodedPayload: AbiEncodedPayload? = null,
    val gsmc2Error: String? = null,
    val isScanningDevice: Boolean = false,
    val hardwareSnapshot: DeviceHardwareSnapshot? = null,
    val isScanningBuild: Boolean = false,
    val buildProvenance: BuildProvenanceSnapshot? = null,
    val isScanningHardwareLab: Boolean = false,
    val hardwareLabSnapshot: HardwareLabSnapshot? = null,
    val connector: IpLiquidatorConnectorUiState = IpLiquidatorConnectorUiState()
)

@Composable
fun StudioWorkbenchScreen(
    uiState: AnikaUiState,
    workbenchState: StudioWorkbenchUiState,
    activeNetwork: BaseNetworkEnvironment,
    liveGasGwei: BigDecimal?,
    localWavExports: List<AudioConversionResult>,
    onNavigateBack: () -> Unit,
    onSelectLiquidatorClass: (IpLiquidatorAssetClass) -> Unit,
    onCalculateValuation: (
        trailingRoyalties: String,
        streams: String,
        monthlyRevenue: String,
        spotPrice: String,
        quantity: String,
        ownerEstimate: String
    ) -> Unit,
    onCreateGoal: (name: String, targetUsd: String) -> Unit,
    onRecordPledge: (asset: AssetEntity, goal: LiquidatorGoal, amountUsd: String) -> Unit,
    onRecordTokenizationMetadata: (asset: AssetEntity, networkLabel: String, tokenId: String, txHash: String) -> Unit,
    onResetLiquidatorSession: () -> Unit,
    onInspectLocalWav: (path: String) -> Unit,
    onInspectSafWavUri: (Uri) -> Unit,
    onEstimateBaseL2Gas: (op: BaseL2GasOperation, gasPriceGwei: String, ethUsd: String, calldataBytes: String) -> Unit,
    onSelectGsmc2Action: (Gsmc2CalldataAction) -> Unit,
    onEncodeGsmc2Calldata: (arg1: String, arg2: String, arg3: String) -> Unit,
    onRefreshDeviceTelemetry: () -> Unit,
    rpcLatencyMs: Long? = null,
    onRefreshBuildProvenance: () -> Unit = {},
    onRefreshHardwareLab: () -> Unit = {},
    onUpdateConnectorAddress: (String) -> Unit = {},
    onSelectConnectorCurrency: (LoanCurrency) -> Unit = {},
    onVerifyAssetOnBaseCatalog: (AssetEntity) -> Unit = {},
    onLockConnectorCollateral: (AssetEntity, String, String) -> Unit = { _, _, _ -> },
    onDrawConnectorLoan: (String, String) -> Unit = { _, _ -> },
    onRepayConnectorLoan: (String, String) -> Unit = { _, _ -> },
    onReleaseConnectorCollateral: (String) -> Unit = {},
    onLiquidateConnectorCollateral: (String, String) -> Unit = { _, _ -> },
    onCaptureConnectorReceiptTx: (String, Long?, String) -> Unit = { _, _, _ -> },
    onSyncPublicSunoCatalog: () -> Unit = {},
    onBulkImportSunoCatalog: (String, String) -> Unit = { _, _ -> },
    livePlaybackState: com.example.audio.LivePlaybackState = com.example.audio.LivePlaybackState(),
    livePlayCounts: Map<String, Int> = emptyMap(),
    onStartFreshVault: () -> Unit = {},
    onSyncAllAssetsAndSongs: () -> Unit = {},
    onConnectAndSyncLovable: (String, String, String) -> Unit = { _, _, _ -> },
    onDisconnectLovable: () -> Unit = {},
    onPlayOrToggleTrack: (com.example.domain.SunoTrack) -> Unit = {},
    onPauseTrack: () -> Unit = {},
    onStopTrack: () -> Unit = {},
    onUnlockAllVaultPositions: () -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        "IP-Liquidator",
        "Audio DSP Lab",
        "Base & GSMC2",
        "Device & Audit",
        "ISRC & Release",
        "Sync Quote",
        "Ops & SLA",
        "Build Infra",
        "Attestor & QA",
        "Hardware Lab",
        "Mastering & LUFS",
        "Legal Contracts",
        "EVM Deploy & Opcode",
        "Master QC Gate",
        "Format & Transcode",
        "Base Gas & L1 Data"
    )

    LaunchedEffect(Unit) {
        if (workbenchState.hardwareSnapshot == null && !workbenchState.isScanningDevice) {
            onRefreshDeviceTelemetry()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("studio_workbench_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_workbench_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back from Studio Workbench",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ANIKA STUDIO WORKBENCH",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "10 Studio, Hardware Lab, Release, Base & Build Engineering Tools",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(label = "10 TOOLS", tone = StatusTone.VOLT)
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 12.dp,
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
                    modifier = Modifier.testTag("workbench_subtab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> IpLiquidatorTab(
                assets = uiState.assets,
                state = workbenchState,
                activeNetwork = activeNetwork,
                connectedWalletAddress = uiState.chain.activeWalletAddress,
                onSelectClass = onSelectLiquidatorClass,
                onCalculateValuation = onCalculateValuation,
                onCreateGoal = onCreateGoal,
                onRecordPledge = onRecordPledge,
                onRecordTokenization = onRecordTokenizationMetadata,
                onResetSession = onResetLiquidatorSession,
                onUpdateConnectorAddress = onUpdateConnectorAddress,
                onSelectConnectorCurrency = onSelectConnectorCurrency,
                onVerifyAssetOnBaseCatalog = onVerifyAssetOnBaseCatalog,
                onLockConnectorCollateral = onLockConnectorCollateral,
                onDrawConnectorLoan = onDrawConnectorLoan,
                onRepayConnectorLoan = onRepayConnectorLoan,
                onReleaseConnectorCollateral = onReleaseConnectorCollateral,
                onLiquidateConnectorCollateral = onLiquidateConnectorCollateral,
                onCaptureConnectorReceiptTx = onCaptureConnectorReceiptTx,
                onSyncPublicSunoCatalog = onSyncPublicSunoCatalog,
                onBulkImportSunoCatalog = onBulkImportSunoCatalog,
                trackedTransactions = uiState.transactions,
                livePlaybackState = livePlaybackState,
                livePlayCounts = livePlayCounts,
                onStartFreshVault = onStartFreshVault,
                onSyncAllAssetsAndSongs = onSyncAllAssetsAndSongs,
                onConnectAndSyncLovable = onConnectAndSyncLovable,
                onDisconnectLovable = onDisconnectLovable,
                onPlayOrToggleTrack = onPlayOrToggleTrack,
                onPauseTrack = onPauseTrack,
                onStopTrack = onStopTrack,
                onUnlockAllVaultPositions = onUnlockAllVaultPositions
            )
            1 -> AudioDspLabTab(
                state = workbenchState,
                localWavExports = localWavExports,
                onInspectLocalWav = onInspectLocalWav,
                onInspectSafWavUri = onInspectSafWavUri
            )
            2 -> BaseAndGsmc2Tab(
                state = workbenchState,
                activeNetwork = activeNetwork,
                liveGasGwei = liveGasGwei,
                onEstimateGas = onEstimateBaseL2Gas,
                onSelectAction = onSelectGsmc2Action,
                onEncodeCalldata = onEncodeGsmc2Calldata
            )
            3 -> DeviceAndAuditTab(
                uiState = uiState,
                state = workbenchState,
                activeNetwork = activeNetwork,
                onRefreshDeviceTelemetry = onRefreshDeviceTelemetry
            )
            4 -> IsrcAndReleaseTab(
                localWavExportsCount = localWavExports.size
            )
            5 -> SyncLicensingQuoteTab()
            6 -> OpsRunbookAndSlaTab(
                uiState = uiState,
                activeNetwork = activeNetwork,
                rpcLatencyMs = rpcLatencyMs
            )
            7 -> BuildInfraTab(
                snapshot = workbenchState.buildProvenance,
                isScanning = workbenchState.isScanningBuild,
                onRefreshProvenance = onRefreshBuildProvenance
            )
            8 -> CryptoAttestorAndBatchQaTab()
            9 -> HardwareLabTab(
                snapshot = workbenchState.hardwareLabSnapshot,
                buildProvenance = workbenchState.buildProvenance,
                isScanning = workbenchState.isScanningHardwareLab,
                onRefreshHardwareLab = onRefreshHardwareLab
            )
            10 -> AudioMasteringAndLufsTab()
            11 -> LegalContractsTab()
            12 -> ContractOpcodeAndDeployTab()
            13 -> MasterQcGateTab()
            14 -> FormatAndTranscodeTab()
            15 -> BaseGasAndL1DataTab()
        }
    }
}

@Composable
private fun IpLiquidatorTab(
    assets: List<AssetEntity>,
    state: StudioWorkbenchUiState,
    activeNetwork: BaseNetworkEnvironment,
    connectedWalletAddress: String?,
    onSelectClass: (IpLiquidatorAssetClass) -> Unit,
    onCalculateValuation: (String, String, String, String, String, String) -> Unit,
    onCreateGoal: (String, String) -> Unit,
    onRecordPledge: (AssetEntity, LiquidatorGoal, String) -> Unit,
    onRecordTokenization: (AssetEntity, String, String, String) -> Unit,
    onResetSession: () -> Unit,
    onUpdateConnectorAddress: (String) -> Unit,
    onSelectConnectorCurrency: (LoanCurrency) -> Unit,
    onVerifyAssetOnBaseCatalog: (AssetEntity) -> Unit,
    onLockConnectorCollateral: (AssetEntity, String, String) -> Unit,
    onDrawConnectorLoan: (String, String) -> Unit,
    onRepayConnectorLoan: (String, String) -> Unit,
    onReleaseConnectorCollateral: (String) -> Unit,
    onLiquidateConnectorCollateral: (String, String) -> Unit,
    onCaptureConnectorReceiptTx: (String, Long?, String) -> Unit,
    onSyncPublicSunoCatalog: () -> Unit,
    onBulkImportSunoCatalog: (String, String) -> Unit,
    trackedTransactions: List<com.example.data.local.TrackedTransactionEntity>,
    livePlaybackState: com.example.audio.LivePlaybackState,
    livePlayCounts: Map<String, Int>,
    onStartFreshVault: () -> Unit,
    onSyncAllAssetsAndSongs: () -> Unit,
    onConnectAndSyncLovable: (String, String, String) -> Unit,
    onDisconnectLovable: () -> Unit,
    onPlayOrToggleTrack: (com.example.domain.SunoTrack) -> Unit,
    onPauseTrack: () -> Unit,
    onStopTrack: () -> Unit,
    onUnlockAllVaultPositions: () -> Unit = {}
) {
    val context = LocalContext.current
    var royaltiesInput by rememberSaveable { mutableStateOf("12000") }
    var streamsInput by rememberSaveable { mutableStateOf("") }
    var monthlyRevInput by rememberSaveable { mutableStateOf("1500") }
    var spotPriceInput by rememberSaveable { mutableStateOf("3200") }
    var quantityInput by rememberSaveable { mutableStateOf("2.5") }
    var ownerEstInput by rememberSaveable { mutableStateOf("50000") }

    var goalNameInput by rememberSaveable { mutableStateOf("") }
    var goalTargetInput by rememberSaveable { mutableStateOf("25000") }
    var selectedAssetId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var pledgeAmountInput by rememberSaveable { mutableStateOf("5000") }

    var tokenIdInput by rememberSaveable { mutableStateOf("1") }
    var txHashInput by rememberSaveable { mutableStateOf("0x") }

    val totalAssetVal = remember(assets) { assets.sumOf { it.valuationUsd } }
    val maxRefCapacity = remember(assets) {
        assets.sumOf { it.valuationUsd * StudioWorkbenchEngine.inferAssetClass(it.category).ltvCapRatio }
    }
    val totalPledged = remember(state.pledges) { state.pledges.sumOf { it.amountUsd } }

    val selectedAsset = remember(assets, selectedAssetId) {
        assets.firstOrNull { it.id == selectedAssetId } ?: assets.firstOrNull()
    }
    val selectedGoal = remember(state.goals, selectedGoalId) {
        state.goals.firstOrNull { it.id == selectedGoalId } ?: state.goals.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workbench_ip_liquidator_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "IP-LIQUIDATOR ADVISORY WORKBENCH",
                subtitle = "Self-reported valuation formulas, LTV class caps & pledge tracking (no custody or lending)",
                trailing = { StatusPill(label = "SELF-REPORTED", tone = StatusTone.WARNING) }
            )
        }

        // KPI Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(label = "ASSETS", value = assets.size.toString(), modifier = Modifier.weight(1f))
                MetricTile(label = "REF VALUE", value = formatUsd(totalAssetVal), modifier = Modifier.weight(1f))
                MetricTile(label = "MAX CAP*", value = formatUsd(maxRefCapacity), modifier = Modifier.weight(1f))
                MetricTile(label = "PLEDGED", value = formatUsd(totalPledged), modifier = Modifier.weight(1f))
            }
        }

        // Advisory Valuation Helper
        item {
            TerminalCard(highlightBorder = true) {
                Text(
                    text = "1. ADVISORY VALUATION HELPER",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Class LTV Caps: Music 40% · Software 45% · Crypto 65% · Patent 25% · Other 25%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IpLiquidatorAssetClass.entries.forEach { cls ->
                        FilterChip(
                            selected = state.selectedClass == cls,
                            onClick = { onSelectClass(cls) },
                            label = { Text("${cls.label} (${cls.ltvPercentLabel})") },
                            modifier = Modifier.testTag("chip_liq_class_${cls.id}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Formula: ${state.selectedClass.formulaDescription}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                when (state.selectedClass) {
                    IpLiquidatorAssetClass.MUSIC -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = royaltiesInput,
                                onValueChange = { royaltiesInput = it },
                                label = { Text("12m Royalties ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("input_liq_royalties")
                            )
                            OutlinedTextField(
                                value = streamsInput,
                                onValueChange = { streamsInput = it },
                                label = { Text("Or Streams") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("input_liq_streams")
                            )
                        }
                    }
                    IpLiquidatorAssetClass.SOFTWARE -> {
                        OutlinedTextField(
                            value = monthlyRevInput,
                            onValueChange = { monthlyRevInput = it },
                            label = { Text("Monthly Software Revenue ($)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("input_liq_monthly_rev")
                        )
                    }
                    IpLiquidatorAssetClass.CRYPTO -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = spotPriceInput,
                                onValueChange = { spotPriceInput = it },
                                label = { Text("Spot Price ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("input_liq_spot")
                            )
                            OutlinedTextField(
                                value = quantityInput,
                                onValueChange = { quantityInput = it },
                                label = { Text("Quantity") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("input_liq_qty")
                            )
                        }
                    }
                    IpLiquidatorAssetClass.PATENT,
                    IpLiquidatorAssetClass.OTHER -> {
                        OutlinedTextField(
                            value = ownerEstInput,
                            onValueChange = { ownerEstInput = it },
                            label = { Text("Owner Estimate ($)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("input_liq_owner_est")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onCalculateValuation(
                            royaltiesInput,
                            streamsInput,
                            monthlyRevInput,
                            spotPriceInput,
                            quantityInput,
                            ownerEstInput
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("btn_liq_calculate")
                ) {
                    Icon(Icons.Filled.Calculate, contentDescription = "Calculate advisory valuation", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("CALCULATE ADVISORY SUGGESTION")
                }

                if (!state.valuationError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(state.valuationError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                val valRes = state.valuationResult
                if (valRes != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    TerminalCard {
                        StatusPill(label = valRes.provenanceLabel, tone = StatusTone.VOLT)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Suggested Value: ${formatUsd(valRes.suggestedValueUsd)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Max Reference Cap (${valRes.assetClass.ltvPercentLabel}): ${formatUsd(valRes.maxReferenceCapacityUsd)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = valRes.formulaApplied,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Goals & Pledges
        item {
            TerminalCard {
                Text(
                    text = "2. ACQUISITION GOALS & CLASS-CAP PLEDGES",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = goalNameInput,
                        onValueChange = { goalNameInput = it },
                        label = { Text("Goal Name") },
                        placeholder = { Text("Studio build-out") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("input_liq_goal_name")
                    )
                    OutlinedTextField(
                        value = goalTargetInput,
                        onValueChange = { goalTargetInput = it },
                        label = { Text("Target ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_liq_goal_target")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        onCreateGoal(goalNameInput, goalTargetInput)
                        goalNameInput = ""
                    },
                    enabled = goalNameInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("btn_liq_create_goal")
                ) {
                    Text("CREATE ACQUISITION GOAL")
                }

                if (state.goals.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Goals (tap to select for pledge):", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.goals.forEach { goal ->
                            FilterChip(
                                selected = selectedGoal?.id == goal.id,
                                onClick = { selectedGoalId = goal.id },
                                label = { Text("${goal.name} (${formatUsd(goal.targetUsd)})") }
                            )
                        }
                    }
                }

                if (assets.isNotEmpty() && selectedGoal != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Select Registry Asset:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        assets.forEach { a ->
                            FilterChip(
                                selected = selectedAsset?.id == a.id,
                                onClick = { selectedAssetId = a.id },
                                label = { Text("${a.tokenSymbol} (${formatUsd(a.valuationUsd)})") }
                            )
                        }
                    }
                    if (selectedAsset != null) {
                        val cls = StudioWorkbenchEngine.inferAssetClass(selectedAsset.category)
                        val existingForAsset = state.pledges.filter { it.assetId == selectedAsset.id }.sumOf { it.amountUsd }
                        val remaining = StudioWorkbenchEngine.calculateRemainingCapacityUsd(
                            selectedAsset.valuationUsd,
                            cls,
                            existingForAsset
                        )
                        Text(
                            text = "${selectedAsset.title} -> ${cls.label} (${cls.ltvPercentLabel} cap) · Remaining capacity: ${formatUsd(remaining)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = pledgeAmountInput,
                                onValueChange = { pledgeAmountInput = it },
                                label = { Text("Pledge ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("input_liq_pledge_amount")
                            )
                            Button(
                                onClick = { onRecordPledge(selectedAsset, selectedGoal, pledgeAmountInput) },
                                modifier = Modifier.testTag("btn_liq_record_pledge")
                            ) {
                                Text("PLEDGE")
                            }
                        }
                    }
                } else if (assets.isEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Register an asset in the Registry tab first to record class-capped pledges.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!state.liquidatorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(state.liquidatorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (!state.liquidatorError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(state.liquidatorError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Tokenization Metadata & JSON Export
        item {
            TerminalCard {
                Text(
                    text = "3. TOKENIZATION METADATA & LEDGER EXPORT",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Records are labelled not-verified-by-app; no automatic minting occurs.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = tokenIdInput,
                        onValueChange = { tokenIdInput = it },
                        label = { Text("Token ID") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                    OutlinedTextField(
                        value = txHashInput,
                        onValueChange = { txHashInput = it },
                        label = { Text("Tx Hash") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val asset = selectedAsset ?: return@OutlinedButton
                            onRecordTokenization(asset, activeNetwork.networkName, tokenIdInput, txHashInput)
                        },
                        enabled = selectedAsset != null,
                        modifier = Modifier.weight(1f).testTag("btn_liq_record_token")
                    ) {
                        Text("Record Metadata")
                    }
                    Button(
                        onClick = {
                            val json = StudioWorkbenchEngine.exportLiquidatorLedgerJson(
                                goals = state.goals,
                                pledges = state.pledges,
                                tokenizations = state.tokenizationRecords
                            )
                            copyText(context, "IP-Liquidator Ledger JSON", json)
                        },
                        modifier = Modifier.weight(1f).testTag("btn_liq_copy_json")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy JSON export", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy JSON")
                    }
                }
                if (state.goals.isNotEmpty() || state.pledges.isNotEmpty() || state.tokenizationRecords.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onResetSession,
                        modifier = Modifier.fillMaxWidth().testTag("btn_liq_reset")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Clear workbench session", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Session Goals & Pledges (${state.goals.size} goals · ${state.pledges.size} pledges)")
                    }
                }
            }
        }

        // Base 8453 IP-LIQUIDATOR Connector, Double-Entry Loan Accounting & 1,000-Song Catalog Bulk Import
        item {
            IpLiquidatorConnectorSection(
                assets = assets,
                connectorState = state.connector,
                activeNetwork = activeNetwork,
                connectedWalletAddress = connectedWalletAddress,
                onUpdateConnectorAddress = onUpdateConnectorAddress,
                onSelectCurrency = onSelectConnectorCurrency,
                onVerifyOnChain = onVerifyAssetOnBaseCatalog,
                onLockCollateral = onLockConnectorCollateral,
                onDrawLoan = onDrawConnectorLoan,
                onRepayLoan = onRepayConnectorLoan,
                onReleaseCollateral = onReleaseConnectorCollateral,
                onLiquidateCollateral = onLiquidateConnectorCollateral,
                onCaptureReceiptTx = onCaptureConnectorReceiptTx,
                onSyncPublicSunoCatalog = onSyncPublicSunoCatalog,
                onBulkImportCatalog = onBulkImportSunoCatalog,
                trackedTransactions = trackedTransactions,
                livePlaybackState = livePlaybackState,
                livePlayCounts = livePlayCounts,
                onStartFreshVault = onStartFreshVault,
                onSyncAllAssetsAndSongs = onSyncAllAssetsAndSongs,
                onConnectAndSyncLovable = onConnectAndSyncLovable,
                onDisconnectLovable = onDisconnectLovable,
                onPlayOrToggleTrack = onPlayOrToggleTrack,
                onPauseTrack = onPauseTrack,
                onStopTrack = onStopTrack,
                onUnlockAllVaultPositions = onUnlockAllVaultPositions
            )
        }
    }
}

@Composable
private fun AudioDspLabTab(
    state: StudioWorkbenchUiState,
    localWavExports: List<AudioConversionResult>,
    onInspectLocalWav: (path: String) -> Unit,
    onInspectSafWavUri: (Uri) -> Unit
) {
    var calcRate by rememberSaveable { mutableIntStateOf(48_000) }
    var calcBits by rememberSaveable { mutableIntStateOf(16) }
    var calcChannels by rememberSaveable { mutableIntStateOf(2) }
    var calcDurationInput by rememberSaveable { mutableStateOf("180") }

    val wavPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onInspectSafWavUri(uri)
    }

    val sizeEstimate = remember(calcRate, calcBits, calcChannels, calcDurationInput) {
        val secs = calcDurationInput.toIntOrNull()?.coerceAtLeast(1) ?: 180
        StudioWorkbenchEngine.calculatePcmMasterSize(secs, calcRate, calcBits, calcChannels).getOrNull()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workbench_audio_dsp_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "GARCIA SOUNDS DSP & WAV INSPECTOR",
                subtitle = "RIFF/WAVE header parser, Peak/RMS dBFS meter, clipping scan & waveform envelope",
                trailing = { StatusPill(label = "PCM16 DSP", tone = StatusTone.SUCCESS) }
            )
        }

        item {
            TerminalCard(highlightBorder = true) {
                Text(
                    text = "INSPECT WAV MASTER (LOCAL OR SAF PICKER)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { wavPicker.launch(arrayOf("audio/wav", "audio/x-wav", "audio/*")) },
                    enabled = !state.isInspectingWav,
                    modifier = Modifier.fillMaxWidth().testTag("btn_dsp_pick_wav")
                ) {
                    if (state.isInspectingWav) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ANALYZING PCM FRAMES...")
                    } else {
                        Icon(Icons.Filled.AudioFile, contentDescription = "Pick WAV file for DSP inspection", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("PICK WAV FILE VIA SYSTEM PICKER")
                    }
                }

                if (localWavExports.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Or tap a Garcia Sounds export:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        localWavExports.forEach { export ->
                            FilterChip(
                                selected = state.wavDspReport?.fileName == export.outputFileName,
                                onClick = { onInspectLocalWav(export.absolutePath) },
                                label = { Text(export.outputFileName) }
                            )
                        }
                    }
                }

                if (!state.wavDspError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(state.wavDspError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                val report = state.wavDspReport
                if (report != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = report.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val barColor = MaterialTheme.colorScheme.primary
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .testTag("canvas_dsp_waveform")
                    ) {
                        val count = report.waveformEnvelope.size.coerceAtLeast(1)
                        val slotW = size.width / count
                        val barW = (slotW * 0.65f).coerceAtLeast(2f)
                        report.waveformEnvelope.forEachIndexed { idx, amp ->
                            val h = (amp.coerceIn(0.05f, 1f)) * size.height
                            val left = idx * slotW + (slotW - barW) / 2f
                            val top = (size.height - h) / 2f
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(left, 0f),
                                size = Size(barW, size.height),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(left, top),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(label = "PEAK dBFS", value = String.format(Locale.US, "%.1f", report.peakDbfs), modifier = Modifier.weight(1f))
                        MetricTile(label = "RMS dBFS", value = String.format(Locale.US, "%.1f", report.rmsDbfs), modifier = Modifier.weight(1f))
                        MetricTile(label = "CLIPS", value = report.clippedSamples.toString(), modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(label = "FORMAT", value = "${report.sampleRateHz}Hz/${report.bitsPerSample}b", modifier = Modifier.weight(1f))
                        MetricTile(label = "DURATION", value = GarciaSoundsAudioEngine.formatDurationMs(report.durationMs), modifier = Modifier.weight(1f))
                        MetricTile(label = "BITRATE", value = "${report.bitrateKbps} kbps", modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // PCM Master Size & Bandwidth Calculator
        item {
            TerminalCard {
                Text(
                    text = "PCM WAV MASTER SIZE CALCULATOR",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(44_100, 48_000, 96_000).forEach { r ->
                        FilterChip(
                            selected = calcRate == r,
                            onClick = { calcRate = r },
                            label = { Text("${r / 1000.0} kHz") },
                            modifier = Modifier.testTag("chip_dsp_calc_rate_$r")
                        )
                    }
                    listOf(16, 24).forEach { b ->
                        FilterChip(
                            selected = calcBits == b,
                            onClick = { calcBits = b },
                            label = { Text("${b}-bit") },
                            modifier = Modifier.testTag("chip_dsp_calc_bits_$b")
                        )
                    }
                    listOf(1 to "Mono", 2 to "Stereo").forEach { (ch, name) ->
                        FilterChip(
                            selected = calcChannels == ch,
                            onClick = { calcChannels = ch },
                            label = { Text(name) },
                            modifier = Modifier.testTag("chip_dsp_calc_ch_$ch")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = calcDurationInput,
                    onValueChange = { calcDurationInput = it },
                    label = { Text("Track Duration (seconds)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_dsp_calc_duration")
                )
                if (sizeEstimate != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            label = "WAV SIZE",
                            value = InternalStorageToolsEngine.formatByteSize(sizeEstimate.totalWavFileBytes),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "MB / MIN",
                            value = String.format(Locale.US, "%.2f MB", sizeEstimate.megabytesPerMinute),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "BITRATE",
                            value = "${sizeEstimate.bitrateKbps.toInt()} kbps",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BaseAndGsmc2Tab(
    state: StudioWorkbenchUiState,
    activeNetwork: BaseNetworkEnvironment,
    liveGasGwei: BigDecimal?,
    onEstimateGas: (BaseL2GasOperation, String, String, String) -> Unit,
    onSelectAction: (Gsmc2CalldataAction) -> Unit,
    onEncodeCalldata: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    var gasGweiInput by rememberSaveable { mutableStateOf(liveGasGwei?.toPlainString() ?: "0.02") }
    var ethUsdInput by rememberSaveable { mutableStateOf("3200") }
    var calldataBytesInput by rememberSaveable { mutableStateOf(state.selectedGasOp.defaultCalldataBytes.toString()) }

    var arg1Input by rememberSaveable { mutableStateOf("10000") }
    var arg2Input by rememberSaveable { mutableStateOf("150000") }
    var arg3Input by rememberSaveable { mutableStateOf("ipfs://anika-garcia-sounds-master-01") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workbench_base_gsmc2_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "BASE L2 GAS & GSMC2 CALLDATA LAB",
                subtitle = "Active chain: ${activeNetwork.networkName} (${activeNetwork.chainId}) · Non-custodial offline/read-only",
                trailing = { StatusPill(label = activeNetwork.shortLabel.uppercase(), tone = StatusTone.VOLT) }
            )
        }

        // Gas Simulator
        item {
            TerminalCard(highlightBorder = true) {
                Text(
                    text = "1. BASE L2 GAS & L1 DATA FEE ESTIMATOR",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BaseL2GasOperation.entries.forEach { op ->
                        FilterChip(
                            selected = state.selectedGasOp == op,
                            onClick = {
                                calldataBytesInput = op.defaultCalldataBytes.toString()
                                onEstimateGas(op, gasGweiInput, ethUsdInput, op.defaultCalldataBytes.toString())
                            },
                            label = { Text(op.label) },
                            modifier = Modifier.testTag("chip_gas_op_${op.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = gasGweiInput,
                        onValueChange = { gasGweiInput = it },
                        label = { Text("Gas (Gwei)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ethUsdInput,
                        onValueChange = { ethUsdInput = it },
                        label = { Text("ETH ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = calldataBytesInput,
                        onValueChange = { calldataBytesInput = it },
                        label = { Text("Bytes") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onEstimateGas(state.selectedGasOp, gasGweiInput, ethUsdInput, calldataBytesInput) },
                    modifier = Modifier.fillMaxWidth().testTag("btn_estimate_l2_fee")
                ) {
                    Text("CALCULATE BASE L2 + L1 CALLDATA FEE")
                }

                val fee = state.gasFeeEstimate
                if (fee != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(label = "GAS LIMIT", value = fee.gasLimit.toString(), modifier = Modifier.weight(1f))
                        MetricTile(label = "TOTAL ETH", value = fee.totalFeeEth.stripTrailingZeros().toPlainString(), modifier = Modifier.weight(1f))
                        MetricTile(label = "EST USD", value = "$${fee.totalFeeUsd.toPlainString()}", modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // GSMC2 Calldata Builder
        item {
            TerminalCard {
                Text(
                    text = "2. GSMC2 ERC-1155 CALLDATA BUILDER",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Encodes ABI hex calldata locally for external wallet signing; GSMC2.sol is source-only until compiled & deployed.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Gsmc2CalldataAction.entries.forEach { act ->
                        FilterChip(
                            selected = state.selectedGsmc2Action == act,
                            onClick = {
                                onSelectAction(act)
                                when (act) {
                                    Gsmc2CalldataAction.ISSUE -> {
                                        arg1Input = "10000"; arg2Input = "150000"; arg3Input = "ipfs://anika-garcia-sounds-master-01"
                                    }
                                    Gsmc2CalldataAction.SET_ALLOWLIST -> {
                                        arg1Input = "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF"; arg2Input = "true"; arg3Input = ""
                                    }
                                    Gsmc2CalldataAction.ENCUMBER,
                                    Gsmc2CalldataAction.RELEASE -> {
                                        arg1Input = "1"; arg2Input = "1000"; arg3Input = ""
                                    }
                                }
                            },
                            label = { Text(act.name.lowercase().replace('_', ' ')) },
                            modifier = Modifier.testTag("chip_gsmc2_${act.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.selectedGsmc2Action.helperHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = arg1Input,
                    onValueChange = { arg1Input = it },
                    label = { Text("Argument 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = arg2Input,
                    onValueChange = { arg2Input = it },
                    label = { Text("Argument 2") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.selectedGsmc2Action == Gsmc2CalldataAction.ISSUE) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = arg3Input,
                        onValueChange = { arg3Input = it },
                        label = { Text("Proof URI (Argument 3)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onEncodeCalldata(arg1Input, arg2Input, arg3Input) },
                    modifier = Modifier.fillMaxWidth().testTag("btn_encode_gsmc2")
                ) {
                    Icon(Icons.Filled.Code, contentDescription = "Encode GSMC2 calldata", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ENCODE GSMC2 CALLDATA")
                }

                if (!state.gsmc2Error.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(state.gsmc2Error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                val payload = state.gsmc2EncodedPayload
                if (payload != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Selector ${payload.selectorHex} · ${payload.signature}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = payload.calldataHex,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { copyText(context, "GSMC2 Calldata", payload.calldataHex) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy calldata hex", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Calldata Hex")
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceAndAuditTab(
    uiState: AnikaUiState,
    state: StudioWorkbenchUiState,
    activeNetwork: BaseNetworkEnvironment,
    onRefreshDeviceTelemetry: () -> Unit
) {
    val hw = state.hardwareSnapshot
    val appCheckReady = !uiState.chain.googleBackendTools.appCheckTokenPreview.isNullOrBlank()
    val auditChecks = remember(hw, uiState.chain.firebaseUser, appCheckReady, activeNetwork) {
        StudioWorkbenchEngine.runComplianceAndDeviceAudit(
            hardware = hw,
            isFirebaseSignedIn = uiState.chain.firebaseUser != null,
            appCheckReady = appCheckReady,
            activeNetwork = activeNetwork
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workbench_device_audit_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "ANDROID 16 TELEMETRY & PLAY AUDIT",
                subtitle = "Runtime Build, StatFs storage, ActivityManager RAM & MediaCodecList scan",
                trailing = { StatusPill(label = "API ${hw?.sdkInt ?: 36}", tone = StatusTone.SUCCESS) }
            )
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = "Device telemetry", tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = hw?.let { "${it.manufacturer} ${it.model}" } ?: "Scanning Device...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onRefreshDeviceTelemetry,
                        enabled = !state.isScanningDevice,
                        modifier = Modifier.testTag("btn_refresh_device_telemetry")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh telemetry", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Scan")
                    }
                }
                if (hw != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Android ${hw.androidRelease} (SDK ${hw.sdkInt}) · Patch ${hw.securityPatch} · ABIs: ${hw.supportedAbis.joinToString()}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            label = "FREE STORAGE",
                            value = String.format(Locale.US, "%.1f / %.1f GB", hw.internalFreeGb, hw.internalTotalGb),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "RAM AVAIL",
                            value = "${hw.ramAvailMb} / ${hw.ramTotalMb} MB",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "AUDIO CODECS",
                            value = hw.audioCodecs.size.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (hw.internalTotalGb > 0.0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val usedFraction = ((hw.internalTotalGb - hw.internalFreeGb) / hw.internalTotalGb)
                            .toFloat()
                            .coerceIn(0f, 1f)
                        LinearProgressIndicator(progress = { usedFraction }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        items(auditChecks, key = { it.id }) { check ->
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (check.passed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = if (check.passed) "Passed check" else "Attention check",
                            tint = if (check.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(check.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    StatusPill(
                        label = if (check.passed) "PASS" else "CHECK",
                        tone = if (check.passed) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(check.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (hw != null && hw.audioCodecs.isNotEmpty()) {
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = "Audio codecs", tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "DEVICE AUDIO CODECS (${hw.audioCodecs.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    hw.audioCodecs.take(14).forEach { codec ->
                        Text(
                            text = "${if (codec.isEncoder) "ENC" else "DEC"} · ${codec.mimeType} · ${codec.codecName}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}
