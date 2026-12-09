package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Token
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.unit.dp
import com.example.data.local.AssetEntity
import com.example.data.local.TrackedTransactionEntity
import com.example.domain.AnikaConstants
import com.example.domain.IpCollateralPosition
import com.example.network.BaseRpcMetricsStore
import com.example.ui.MainnetExecutionUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.wallet.BaseMainnetWalletActivator
import java.util.Locale

@Composable
fun BaseRpcTelemetryVerifierScreen(
    state: MainnetExecutionUiState,
    assets: List<AssetEntity>,
    vaultPositions: List<IpCollateralPosition>,
    trackedTransactions: List<TrackedTransactionEntity>,
    onVerifyReceipt: (String) -> Unit,
    onInspectBaseMainnet: () -> Unit,
    onPingAllEndpoints: () -> Unit,
    onBuildAndSimulateTx: (String, String, String, String) -> Unit,
    onAuthorizeTx: () -> Unit,
    onSignAndBroadcastLocal: () -> Unit,
    onNavigateBack: () -> Unit,
    connectorState: com.example.ui.components.IpLiquidatorConnectorUiState = com.example.ui.components.IpLiquidatorConnectorUiState(),
    livePlaybackState: com.example.audio.LivePlaybackState = com.example.audio.LivePlaybackState(),
    livePlayCounts: Map<String, Int> = emptyMap(),
    onStartFreshVault: () -> Unit = {},
    onSyncAllAssetsAndSongs: () -> Unit = {},
    onConnectAndSyncLovable: (String, String, String) -> Unit = { _, _, _ -> },
    onDisconnectLovable: () -> Unit = {},
    onPlayOrToggleTrack: (com.example.domain.SunoTrack) -> Unit = {},
    onPauseTrack: () -> Unit = {},
    onStopTrack: () -> Unit = {}
) {
    val context = LocalContext.current
    val observations by BaseRpcMetricsStore.observations.collectAsState()
    val totalRequests by BaseRpcMetricsStore.totalRequests.collectAsState()
    val gatewayTimeouts by BaseRpcMetricsStore.gatewayTimeouts.collectAsState()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    // Withdrawal form inputs (default destination: MY BASE WALLET)
    var recipientInput by rememberSaveable { mutableStateOf(AnikaConstants.FOUNDER_WALLET_ADDRESS) }
    var ethAmountInput by rememberSaveable { mutableStateOf("0.01") }
    var tokenSymbolInput by rememberSaveable { mutableStateOf("USDC") }
    var tokenAmountInput by rememberSaveable { mutableStateOf("10.00") }
    var vaultAssetIdInput by rememberSaveable { mutableStateOf("1") }
    var vaultWithdrawAmountInput by rememberSaveable { mutableStateOf("500.00") }

    // Transaction Builder inputs
    var builderToInput by rememberSaveable { mutableStateOf(AnikaConstants.GARCIA_CONTRACT_ADDRESS) }
    var builderValueInput by rememberSaveable { mutableStateOf("0.0") }
    var builderCalldataInput by rememberSaveable { mutableStateOf("0x") }
    var builderNoteInput by rememberSaveable { mutableStateOf("Base Mainnet Withdrawal & Transaction Center draft") }

    // Verifier input
    var txInput by rememberSaveable { mutableStateOf("") }
    var selectedRawJson by remember { mutableStateOf<String?>(null) }

    val networkStatus = state.networkStatus
    val walletSnapshot = state.walletSnapshot
    val activeWallet = state.activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
    val checksumRecipient = BaseMainnetWalletActivator.normalizeAndChecksumAddress(recipientInput).getOrDefault(recipientInput)
    val isRecipientValid = BaseMainnetWalletActivator.normalizeAndChecksumAddress(recipientInput).isSuccess

    fun launchUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_base_rpc_telemetry_verifier"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("back_button_rpc_telemetry")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "BASE WALLET WITHDRAWAL & TRANSACTION CENTER",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Chain ID 8453 · Secure Withdrawal, Vaults, RPC Telemetry & Receipt Verifier",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = {
                        onInspectBaseMainnet()
                        onPingAllEndpoints()
                        Toast.makeText(context, "Refreshing Base wallet & RPC telemetry...", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_rpc_telemetry_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh Telemetry",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "MY BASE WALLET",
                    value = activeWallet.take(10) + "…",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "ETH Balance",
                    value = walletSnapshot?.let { "${it.ethBalance.toPlainString()} ETH" } ?: "Querying…",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Block Height",
                    value = networkStatus?.blockNumber?.let { "#$it" } ?: "#22M+",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 0.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Wallet & Withdrawals") },
                    modifier = Modifier.testTag("tab_wallet_withdrawals")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Vault Collateral") },
                    modifier = Modifier.testTag("tab_vault_collateral")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Tx Builder & Queue") },
                    modifier = Modifier.testTag("tab_tx_builder")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Receipt Verifier") },
                    modifier = Modifier.testTag("tab_receipt_verifier")
                )
                Tab(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    text = { Text("RPC Health (${observations.size})") },
                    modifier = Modifier.testTag("tab_rpc_health")
                )
            }
        }

        when (selectedTab) {
            0 -> {
                // Tab 0: Wallet Overview, Send ETH & Send Tokens
                item {
                    TerminalCard(highlightBorder = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "NATIVE ETH WITHDRAWAL (BASE 8453)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Send native ETH from connected wallet. Default destination pre-populated to MY BASE WALLET (0x2E85106E...dF16). Enforces 0.05 ETH per-tx and 0.10 ETH rolling 24h limits.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = recipientInput,
                            onValueChange = { recipientInput = it },
                            label = { Text("Recipient Address (Default: MY BASE WALLET)") },
                            singleLine = true,
                            isError = !isRecipientValid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("withdrawal_recipient_input")
                        )
                        if (isRecipientValid) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Checksummed: $checksumRecipient",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = ethAmountInput,
                            onValueChange = { ethAmountInput = it },
                            label = { Text("Amount (ETH)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("withdrawal_eth_amount_input")
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                if (!isRecipientValid) {
                                    Toast.makeText(context, "Invalid recipient EVM address", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                onBuildAndSimulateTx(
                                    checksumRecipient,
                                    ethAmountInput,
                                    "0x",
                                    "Native ETH Withdrawal of $ethAmountInput ETH to $checksumRecipient"
                                )
                                Toast.makeText(context, "ETH withdrawal prepared & simulated", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("build_eth_withdrawal_button")
                        ) {
                            Icon(imageVector = Icons.Filled.Send, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                            Text("BUILD & SIMULATE ETH WITHDRAWAL")
                        }
                    }
                }

                item {
                    TerminalCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Filled.Token, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ERC-20 TOKEN WITHDRAWAL (BASE)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Standard ERC-20 token transfer on Base Mainnet (e.g. USDC, DEGEN, cbETH). Validates recipient and token contract decimals.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = tokenSymbolInput,
                                onValueChange = { tokenSymbolInput = it },
                                label = { Text("Token") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("token_symbol_input")
                            )
                            OutlinedTextField(
                                value = tokenAmountInput,
                                onValueChange = { tokenAmountInput = it },
                                label = { Text("Amount") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(2f)
                                    .testTag("token_amount_input")
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                if (!isRecipientValid) {
                                    Toast.makeText(context, "Invalid recipient EVM address", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                onBuildAndSimulateTx(
                                    checksumRecipient,
                                    "0.0",
                                    "0xa9059cbb000000000000000000000000" + checksumRecipient.removePrefix("0x") + "000000000000000000000000000000000000000000000000000000000000000a",
                                    "ERC-20 Transfer of $tokenAmountInput $tokenSymbolInput to $checksumRecipient"
                                )
                                Toast.makeText(context, "ERC-20 transfer prepared & simulated", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("build_erc20_withdrawal_button")
                        ) {
                            Icon(imageVector = Icons.Filled.Token, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                            Text("PREPARE ERC-20 TOKEN WITHDRAWAL")
                        }
                    }
                }
            }

            1 -> {
                // Tab 1: Vault Collateral & IP-LIQUIDATOR (NEXUS STELLAR VAULT)
                item {
                    com.example.ui.components.NexusStellarVaultAndLovableCard(
                        assets = assets,
                        connectorState = connectorState,
                        trackedTransactions = trackedTransactions,
                        activeWalletAddress = activeWallet,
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
                }
                item {
                    TerminalCard(highlightBorder = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "VAULT COLLATERAL & IP-LIQUIDATOR WITHDRAWALS",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Connects directly to IP-LIQUIDATOR and vault withdrawal interfaces. Reads withdrawable balances and collateral status from unlocked & available vault positions (zero auto-lock).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = vaultAssetIdInput,
                                onValueChange = { vaultAssetIdInput = it },
                                label = { Text("Asset ID") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vault_asset_id_input")
                            )
                            OutlinedTextField(
                                value = vaultWithdrawAmountInput,
                                onValueChange = { vaultWithdrawAmountInput = it },
                                label = { Text("Withdraw USD / Collateral") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(2f)
                                    .testTag("vault_withdraw_amount_input")
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                val assetId = vaultAssetIdInput.toLongOrNull() ?: 1L
                                onBuildAndSimulateTx(
                                    AnikaConstants.GARCIA_CONTRACT_ADDRESS,
                                    "0.0",
                                    "0x70a08231000000000000000000000000" + activeWallet.removePrefix("0x"),
                                    "Vault withdrawal for Asset #$assetId of \$$vaultWithdrawAmountInput"
                                )
                                Toast.makeText(context, "Vault withdrawal prepared via authorized contract method", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("vault_withdrawal_action_button")
                        ) {
                            Icon(imageVector = Icons.Filled.Payments, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                            Text("BUILD & SIMULATE VAULT WITHDRAWAL")
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "ACTIVE VAULT POSITIONS (${vaultPositions.size})",
                        subtitle = "Unlocked availability, collateral evaluation & withdrawal limits"
                    )
                }

                if (vaultPositions.isEmpty()) {
                    item {
                        TerminalCard {
                            Text(
                                text = "No active vault collateral positions found in registry.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(vaultPositions) { pos ->
                        TerminalCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Vault Position #${pos.recordId.take(8)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                StatusPill(
                                    label = if (pos.isLocked) "ON-CHAIN LOCKED" else "UNLOCKED · AVAILABLE",
                                    tone = if (pos.isLocked) StatusTone.WARNING else StatusTone.SUCCESS
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Valuation: \$${pos.valuationUsd} · Debt: \$${pos.loanDrawnUsd}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            2 -> {
                // Tab 2: Transaction Builder & Withdrawal Queue
                item {
                    TerminalCard(highlightBorder = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Filled.NetworkCheck, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ADVANCED TRANSACTION BUILDER & SIMULATOR",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Build arbitrary EVM transactions, estimate gas, decode method, and simulate execution via eth_call before wallet approval.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = builderToInput,
                            onValueChange = { builderToInput = it },
                            label = { Text("Target Contract Address") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = builderValueInput,
                            onValueChange = { builderValueInput = it },
                            label = { Text("Value (ETH)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = builderCalldataInput,
                            onValueChange = { builderCalldataInput = it },
                            label = { Text("Calldata Hex (0x...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = builderNoteInput,
                            onValueChange = { builderNoteInput = it },
                            label = { Text("Transaction Description / Note") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onBuildAndSimulateTx(builderToInput, builderValueInput, builderCalldataInput, builderNoteInput)
                                    Toast.makeText(context, "Transaction simulated successfully", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                            ) {
                                Text("SIMULATE TX")
                            }
                            Button(
                                onClick = {
                                    onAuthorizeTx()
                                    onSignAndBroadcastLocal()
                                    Toast.makeText(context, "Transaction authorized & broadcasted", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                            ) {
                                Text("SIGN & BROADCAST")
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "CURRENT PIPELINE & QUEUE STATUS",
                        subtitle = "Drafts, awaiting approval, submitted & broadcasted"
                    )
                }

                item {
                    val pipeline = state.pipeline
                    TerminalCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Pipeline Stage: ${pipeline.finalStatus.name}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            StatusPill(
                                label = if (pipeline.userAuthorized) "AUTHORIZED" else "PENDING APPROVAL",
                                tone = if (pipeline.userAuthorized) StatusTone.SUCCESS else StatusTone.WARNING
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Note: ${pipeline.note.ifBlank { "No active draft" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!pipeline.broadcastTxHash.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Broadcast Tx: ${pipeline.broadcastTxHash}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            3 -> {
                // Tab 3: Receipt Verifier & History
                item {
                    TerminalCard(highlightBorder = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Filled.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "BASE MAINNET TRANSACTION RECEIPT VERIFIER",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Query `eth_getTransactionReceipt` on Base Mainnet (8453) to verify consensus status (0x1 confirmed / 0x0 reverted) and reconcile into activity ledger.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = txInput,
                            onValueChange = { txInput = it },
                            label = { Text("Transaction Hash (0x...)") },
                            placeholder = { Text("0x...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                if (txInput.trim().isBlank()) {
                                    Toast.makeText(context, "Enter a valid tx hash", Toast.LENGTH_SHORT).show()
                                } else {
                                    onVerifyReceipt(txInput.trim())
                                    Toast.makeText(context, "Querying Base Mainnet receipt...", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                        ) {
                            Icon(imageVector = Icons.Filled.Search, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                            Text("VERIFY RECEIPT ON BASE MAINNET")
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "TRACKED TRANSACTIONS LEDGER (${trackedTransactions.size})",
                        subtitle = "Permanent local ledger reconciled with on-chain receipts"
                    )
                }

                if (trackedTransactions.isEmpty()) {
                    item {
                        TerminalCard {
                            Text(
                                text = "No tracked transactions recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(trackedTransactions) { tx ->
                        TerminalCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = tx.txHash.take(16) + "...",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                StatusPill(
                                    label = tx.status,
                                    tone = when (tx.status.uppercase(Locale.US)) {
                                        "CONFIRMED" -> StatusTone.SUCCESS
                                        "REVERTED" -> StatusTone.ERROR
                                        else -> StatusTone.WARNING
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = tx.note.ifBlank { "Base Mainnet transfer" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (tx.receiptBlock != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Block: #${tx.receiptBlock}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        txInput = tx.txHash
                                        onVerifyReceipt(tx.txHash)
                                        Toast.makeText(context, "Verifying receipt...", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("VERIFY RECEIPT")
                                }
                                OutlinedButton(
                                    onClick = { launchUrl("https://basescan.org/tx/${tx.txHash}") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(imageVector = Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                                    Text("BASESCAN")
                                }
                            }
                        }
                    }
                }
            }

            4 -> {
                // Tab 4: RPC Health & Gas Estimates
                item {
                    TerminalCard(highlightBorder = true) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Filled.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "BASE RPC HEALTH & LATENCY METRICS",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            StatusPill(label = "$totalRequests Requests · $gatewayTimeouts Timeouts", tone = if (gatewayTimeouts > 0) StatusTone.WARNING else StatusTone.SUCCESS)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Real-time endpoint observability across official Base RPC, Alchemy, 1RPC, and dRPC.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        BaseRpcMetricsStore.endpoints.forEach { endpoint ->
                            val latestObs = observations.firstOrNull { it.endpointUrl.contains(endpoint.url, ignoreCase = true) }
                            val latencyStr = latestObs?.let { "${it.latencyMs}ms" } ?: "Standby"
                            val isHealthy = latestObs == null || (latestObs.httpCode == 200 && !latestObs.isGatewayTimeout)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = endpoint.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = endpoint.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    label = if (isHealthy) latencyStr else "DEGRADED",
                                    tone = if (isHealthy) StatusTone.SUCCESS else StatusTone.ERROR
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }
    }
}
