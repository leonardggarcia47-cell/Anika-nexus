package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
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
import com.example.domain.AnikaConstants
import com.example.domain.AnikaIpLiquidatorConnectorEngine
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.CollateralHealthStatus
import com.example.domain.IpCollateralPosition
import com.example.domain.LoanAuditEvent
import com.example.domain.LoanCurrency
import com.example.domain.SunoCatalogBulkImporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class IpLiquidatorConnectorUiState(
    val catalogContractAddress: String = AnikaIpLiquidatorConnectorEngine.IP_CATALOG_CONTRACT_ADDRESS,
    val connectorContractAddress: String = "",
    val vaultAdminAddress: String = AnikaIpLiquidatorConnectorEngine.VAULT_ADMIN_ADDRESS,
    val vaultName: String = AnikaConstants.NEXUS_STELLAR_VAULT_NAME,
    val vaultDisplayId: String = AnikaConstants.NEXUS_STELLAR_VAULT_DISPLAY_ID,
    val vaultSessionNumber: Int = 1,
    val archivedSessions: List<com.example.domain.NexusVaultSessionArchive> = emptyList(),
    val ethUsdPrice: Double = AnikaIpLiquidatorConnectorEngine.DEFAULT_ETH_USD_PRICE,
    val selectedCurrency: LoanCurrency = LoanCurrency.USDC,
    val positions: List<IpCollateralPosition> = emptyList(),
    val auditEvents: List<LoanAuditEvent> = emptyList(),
    val isVerifyingOnChain: Boolean = false,
    val onChainVerificationResult: String? = null,
    val lastEncodedCalldata: String? = null,
    val lastEncodedAction: String? = null,
    val lastEip681Uri: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isBulkImporting: Boolean = false,
    val bulkImportSummary: String? = null,
    val isSyncingAllVaultAndTxs: Boolean = false,
    val lastVaultSyncSummary: String? = null,
    val lovableEndpointUrl: String = "",
    val lovableMaskedToken: String = "Not connected",
    val lovableStatusLabel: String = "Awaiting Lovable credentials",
    val lovableMcpTools: List<String> = emptyList(),
    val lovableLastSyncSummary: String? = null,
    val isSyncingLovable: Boolean = false
)

@Composable
fun IpLiquidatorConnectorSection(
    assets: List<AssetEntity>,
    connectorState: IpLiquidatorConnectorUiState,
    activeNetwork: BaseNetworkEnvironment,
    connectedWalletAddress: String?,
    onUpdateConnectorAddress: (String) -> Unit,
    onSelectCurrency: (LoanCurrency) -> Unit,
    onVerifyOnChain: (AssetEntity) -> Unit,
    onLockCollateral: (asset: AssetEntity, valuationUsd: String, txHash: String) -> Unit,
    onDrawLoan: (recordId: String, amountUsd: String) -> Unit,
    onRepayLoan: (recordId: String, amountUsd: String) -> Unit,
    onReleaseCollateral: (recordId: String) -> Unit,
    onLiquidateCollateral: (recordId: String, beneficiary: String) -> Unit,
    onCaptureReceiptTx: (txHash: String, assetId: Long?, note: String) -> Unit,
    onSyncPublicSunoCatalog: () -> Unit,
    onBulkImportCatalog: (rawPayload: String, defaultValuationUsd: String) -> Unit,
    modifier: Modifier = Modifier,
    trackedTransactions: List<com.example.data.local.TrackedTransactionEntity> = emptyList(),
    livePlaybackState: com.example.audio.LivePlaybackState = com.example.audio.LivePlaybackState(),
    livePlayCounts: Map<String, Int> = emptyMap(),
    onStartFreshVault: () -> Unit = {},
    onSyncAllAssetsAndSongs: () -> Unit = {},
    onConnectAndSyncLovable: (endpointUrl: String, token: String, toolName: String) -> Unit = { _, _, _ -> },
    onDisconnectLovable: () -> Unit = {},
    onPlayOrToggleTrack: (com.example.domain.SunoTrack) -> Unit = {},
    onPauseTrack: () -> Unit = {},
    onStopTrack: () -> Unit = {},
    onUnlockAllVaultPositions: () -> Unit = {}
) {
    val context = LocalContext.current
    var connectorAddrInput by rememberSaveable(connectorState.connectorContractAddress) {
        mutableStateOf(connectorState.connectorContractAddress)
    }
    var selectedAssetId by rememberSaveable { mutableStateOf<Long?>(null) }
    var valuationInput by rememberSaveable { mutableStateOf("5000") }
    var lockTxHashInput by rememberSaveable { mutableStateOf("") }
    var drawAmountInput by rememberSaveable { mutableStateOf("1000") }
    var repayAmountInput by rememberSaveable { mutableStateOf("500") }
    var beneficiaryInput by rememberSaveable { mutableStateOf(AnikaConstants.FOUNDER_WALLET_ADDRESS) }
    var bulkTextInput by rememberSaveable { mutableStateOf("") }
    var defaultTrackValInput by rememberSaveable { mutableStateOf("250") }
    var showBulkBox by rememberSaveable { mutableStateOf(false) }

    val selectedAsset = remember(assets, selectedAssetId) {
        assets.firstOrNull { it.id == selectedAssetId } ?: assets.firstOrNull()
    }
    val summary = remember(connectorState.positions) {
        AnikaIpLiquidatorConnectorEngine.reconcileTreasury(connectorState.positions)
    }
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val musicAssetCount = remember(assets) {
        assets.count {
            val c = it.category.lowercase(Locale.US)
            "music" in c || "suno" in c || "audio" in c || "master" in c
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NexusStellarVaultAndLovableCard(
            assets = assets,
            connectorState = connectorState,
            trackedTransactions = trackedTransactions,
            activeWalletAddress = connectedWalletAddress ?: AnikaConstants.FOUNDER_WALLET_ADDRESS,
            livePlaybackState = livePlaybackState,
            livePlayCounts = livePlayCounts,
            onStartFreshVault = onStartFreshVault,
            onSyncAllAssetsAndSongs = onSyncAllAssetsAndSongs,
            onConnectAndSyncLovable = onConnectAndSyncLovable,
            onDisconnectLovable = onDisconnectLovable,
            onPlayOrToggleTrack = onPlayOrToggleTrack,
            onPauseTrack = onPauseTrack,
            onStopTrack = onStopTrack
        )

        // 4. On-Chain Base 8453 Vault Connector & Treasury Reconciliation
        TerminalCard(highlightBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalance,
                        contentDescription = "IP-Liquidator Vault Connector",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "4. BASE 8453 IP-LIQUIDATOR CONNECTOR",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(
                    label = if (AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(connectorState.connectorContractAddress)) "BOUND" else "READY TO DEPLOY",
                    tone = if (AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(connectorState.connectorContractAddress)) StatusTone.SUCCESS else StatusTone.WARNING
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "AnikaIPCatalog: ${connectorState.catalogContractAddress}\nVault Admin: ${connectorState.vaultAdminAddress} · Network: ${activeNetwork.networkName} (${activeNetwork.chainId})",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Treasury Reconciliation KPI strip
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile(label = "AVAILABLE", value = "${summary.unlockedAvailablePositions}/${summary.unlockedAvailablePositions + summary.totalLockedPositions}", modifier = Modifier.weight(1f))
                MetricTile(label = "ON-CHAIN", value = summary.totalLockedPositions.toString(), modifier = Modifier.weight(1f))
                MetricTile(label = "COLLATERAL", value = formatUsd(summary.totalCollateralValuationUsd), modifier = Modifier.weight(1f))
                MetricTile(label = "DEBT", value = formatUsd(summary.totalOutstandingUsd), modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "GLOBAL ASSET UNLOCK ACTIVE · NO AUTO-LOCK · Portfolio LTV ${summary.portfolioLtvPct}% · Avail Credit (50%): ${formatUsd(summary.availableCreditUsd)} · USDC ${formatUsd(summary.totalOutstandingUsdc)} · ETH ${summary.totalOutstandingEth.toPlainString()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (summary.totalLockedPositions > 0 || connectorState.positions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onUnlockAllVaultPositions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_unlock_all_vault_positions")
                ) {
                    Icon(Icons.Filled.LockOpen, contentDescription = "Unlock all off-chain IP positions", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Unlock All Off-Chain (${summary.totalLockedPositions} locked -> UNLOCKED · AVAILABLE)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            // Deployed connector contract address binder
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = connectorAddrInput,
                    onValueChange = { connectorAddrInput = it },
                    label = { Text("Deployed Connector 0x Address") },
                    placeholder = { Text("Paste after Foundry deploy") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_connector_address")
                )
                OutlinedButton(
                    onClick = { onUpdateConnectorAddress(connectorAddrInput.trim()) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_save_connector_address")
                ) {
                    Text("Bind")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            // Loan Currency selector (USDC / ETH)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LoanCurrency.entries.forEach { cur ->
                    FilterChip(
                        selected = connectorState.selectedCurrency == cur,
                        onClick = { onSelectCurrency(cur) },
                        label = { Text(cur.label) },
                        modifier = Modifier.testTag("chip_loan_currency_${cur.symbol.lowercase(Locale.US)}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            // Asset selector chips
            if (assets.isEmpty()) {
                Text(
                    text = "No registered IP assets yet. Sync the 44 public Suno tracks or bulk-import your 1,000-song catalog below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "Select Registered IP Asset (${assets.size} total · $musicAssetCount music):",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    assets.take(25).forEach { asset ->
                        val isSel = selectedAsset?.id == asset.id
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                selectedAssetId = asset.id
                                valuationInput = if (asset.valuationUsd > 0.0) {
                                    String.format(Locale.US, "%.2f", asset.valuationUsd)
                                } else {
                                    "250.00"
                                }
                            },
                            label = {
                                Text(
                                    "${asset.tokenSymbol.ifBlank { "IP" }} · ${asset.title.take(18)}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }

            if (selectedAsset != null) {
                val recId = remember(selectedAsset) {
                    if (AnikaIpLiquidatorConnectorEngine.isValidBytes32(selectedAsset.assetId)) {
                        selectedAsset.assetId
                    } else {
                        AnikaIpLiquidatorConnectorEngine.computeRecordId("anika", selectedAsset.id.toString(), selectedAsset.title)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "recordId: ${recId.take(18)}…${recId.takeLast(8)} · owner: ${(connectedWalletAddress ?: selectedAsset.signerAddress ?: AnikaConstants.FOUNDER_WALLET_ADDRESS).take(12)}…",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = valuationInput,
                        onValueChange = { valuationInput = it },
                        label = { Text("Valuation (USD)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_connector_valuation_usd")
                    )
                    OutlinedTextField(
                        value = lockTxHashInput,
                        onValueChange = { lockTxHashInput = it },
                        label = { Text("Tx Hash (optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("input_connector_tx_hash")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onVerifyOnChain(selectedAsset) },
                        enabled = !connectorState.isVerifyingOnChain,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_connector_verify_rpc")
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = "Verify on Base", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (connectorState.isVerifyingOnChain) "Checking…" else "Verify RPC", maxLines = 1)
                    }
                    Button(
                        onClick = { onLockCollateral(selectedAsset, valuationInput, lockTxHashInput) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_connector_lock_ip")
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = "Evaluate Unlocked IP Collateral", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Evaluate & Stage", maxLines = 1)
                    }
                }
                if (lockTxHashInput.trim().startsWith("0x") && lockTxHashInput.trim().length == 66) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            onCaptureReceiptTx(
                                lockTxHashInput.trim(),
                                selectedAsset.id,
                                "IP-Liquidator tx for ${selectedAsset.tokenSymbol}"
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_connector_verify_receipt")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Verify Receipt", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verify Base Mainnet Receipt")
                    }
                }
            }

            connectorState.onChainVerificationResult?.let { rpcMsg ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = rpcMsg,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            connectorState.statusMessage?.let { msg ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            connectorState.errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            connectorState.lastEncodedCalldata?.let { calldata ->
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "ABI Calldata (${connectorState.lastEncodedAction ?: "connector"}):",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${calldata.take(66)}… (${(calldata.removePrefix("0x").length / 2)} bytes)",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { copyToClipboard(context, "IP-Liquidator Calldata", calldata) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_copy_connector_calldata")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Calldata", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Calldata", maxLines = 1)
                    }
                    connectorState.lastEip681Uri?.let { uri ->
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
                                }.onFailure {
                                    copyToClipboard(context, "EIP-681 URI", uri)
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_open_wallet_eip681")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Wallet", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Send to Wallet", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Active Locked Positions, Draw/Repay, Repayment Schedule & Liquidation Monitor
        if (connectorState.positions.isNotEmpty()) {
            TerminalCard {
                Text(
                    text = "5. LOAN POSITIONS · DOUBLE-ENTRY LEDGER & LIQUIDATION MONITOR",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Every lock, draw, repayment, release, and liquidation posts balanced DR/CR entries to Finance General Ledger. 14-day grace period protects borrowers past maturity.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = drawAmountInput,
                        onValueChange = { drawAmountInput = it },
                        label = { Text("Draw ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_loan_draw_usd")
                    )
                    OutlinedTextField(
                        value = repayAmountInput,
                        onValueChange = { repayAmountInput = it },
                        label = { Text("Repay ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_loan_repay_usd")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                connectorState.positions.forEachIndexed { idx, pos ->
                    val eval = AnikaIpLiquidatorConnectorEngine.evaluateLiquidationStatus(pos)
                    val tone = when (eval.status) {
                        CollateralHealthStatus.HEALTHY,
                        CollateralHealthStatus.UNLOCKED -> StatusTone.SUCCESS
                        CollateralHealthStatus.WARNING_HIGH_LTV,
                        CollateralHealthStatus.IN_GRACE_PERIOD -> StatusTone.WARNING
                        CollateralHealthStatus.LIQUIDATABLE_OVERDUE,
                        CollateralHealthStatus.LIQUIDATABLE_LTV,
                        CollateralHealthStatus.LIQUIDATED -> StatusTone.ERROR
                    }
                    if (idx > 0) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pos.assetTitle} [${pos.currency.symbol}]",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Val: ${formatUsd(pos.valuationUsd)} · Max 50%: ${formatUsd(AnikaIpLiquidatorConnectorEngine.computeLoanToValueLimit(pos.valuationUsd))} · Debt: ${formatUsd(pos.loanDrawnUsd)} (LTV ${String.format(Locale.US, "%.1f", eval.ltvBps / 100.0)}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (pos.dueAtMillis > 0L) {
                                Text(
                                    text = "Due: ${dateFmt.format(Date(pos.dueAtMillis))} · Grace Ends: ${dateFmt.format(Date(pos.graceEndsAtMillis))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        StatusPill(label = eval.status.label, tone = tone)
                    }

                    if (pos.loanDrawnUsd > 0.0) {
                        val schedule = remember(pos.loanDrawnUsd, pos.annualInterestBps) {
                            AnikaIpLiquidatorConnectorEngine.buildRepaymentSchedule(
                                principalUsd = pos.loanDrawnUsd,
                                annualInterestBps = pos.annualInterestBps,
                                installments = 3
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "90-Day Schedule (8% APR): " + schedule.joinToString(" | ") {
                                "#${it.installmentNumber} ${formatUsd(it.totalPaymentUsd)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!pos.isLiquidated) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { onDrawLoan(pos.recordId, drawAmountInput) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Payments, contentDescription = "Draw loan", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Draw", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onRepayLoan(pos.recordId, repayAmountInput) },
                                enabled = pos.loanDrawnUsd > 0.0,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Repay", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onReleaseCollateral(pos.recordId) },
                                enabled = pos.loanDrawnUsd <= 0.004,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.LockOpen, contentDescription = "Stage on-chain release", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (pos.isLocked) "Release" else "On-Chain Rel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (eval.eligible) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { onLiquidateCollateral(pos.recordId, beneficiaryInput) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Gavel, contentDescription = "Liquidate eligible position", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Liquidate Eligible Position (${eval.reason})")
                            }
                        }
                    }
                }
            }
        }

        // 6. Garcia Sounds / Suno 1,000-Song Bulk Catalog Import Shortcut
        TerminalCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.LibraryMusic,
                        contentDescription = "Music Catalog Importer",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "6. SUNO / GARCIA SOUNDS BULK IMPORT (1,000+)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(label = "$musicAssetCount IN VAULT", tone = StatusTone.VOLT)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Generates unique keccak256 recordId & audioHash per track, tracks royalty % and licensing rights, and blocks duplicate collateral registration.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onSyncPublicSunoCatalog,
                    enabled = !connectorState.isBulkImporting,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_sync_44_suno")
                ) {
                    Text("Sync 44 Public Suno", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { showBulkBox = !showBulkBox },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_toggle_bulk_suno")
                ) {
                    Text(if (showBulkBox) "Hide CSV/JSON" else "Import CSV / JSON", maxLines = 1)
                }
            }
            if (showBulkBox) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = defaultTrackValInput,
                        onValueChange = { defaultTrackValInput = it },
                        label = { Text("Default Val ($/track)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { copyToClipboard(context, "Suno CSV Template", SunoCatalogBulkImporter.CSV_TEMPLATE) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Copy Template")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = bulkTextInput,
                    onValueChange = { bulkTextInput = it },
                    label = { Text("Paste CSV, JSON array, or song titles (up to 5,000 rows)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("input_bulk_suno_payload")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = {
                        onBulkImportCatalog(bulkTextInput, defaultTrackValInput)
                        bulkTextInput = ""
                    },
                    enabled = bulkTextInput.isNotBlank() && !connectorState.isBulkImporting,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_run_bulk_suno_import")
                ) {
                    Text(if (connectorState.isBulkImporting) "Importing Batch…" else "Import Catalog into Asset Registry")
                }
            }
            connectorState.bulkImportSummary?.let { info ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        // Recent Loan Audit Trail
        if (connectorState.auditEvents.isNotEmpty()) {
            TerminalCard {
                Text(
                    text = "RECENT VAULT AUDIT EVENTS (${connectorState.auditEvents.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                connectorState.auditEvents.take(8).forEach { ev ->
                    Text(
                        text = "[${ev.eventType}] ${ev.assetTitle.take(22)} · ${ev.amountDisplay} · ${ev.detail}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}
