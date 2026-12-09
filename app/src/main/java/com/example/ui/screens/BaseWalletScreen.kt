package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackedTransactionEntity
import com.example.domain.AgentWalletGuardrails
import com.example.domain.AnikaConstants
import com.example.domain.CoinbaseWalletLinks
import com.example.network.ContractInspectionResult
import com.example.ui.AnikaUiState
import com.example.ui.components.CoinbaseEip6963DiagnosticCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp

@Composable
fun BaseWalletScreen(
    uiState: AnikaUiState,
    onAddressChanged: (String) -> Unit,
    onCustomContractChanged: (String) -> Unit,
    onRefreshWalletAndContracts: () -> Unit,
    onGenerateEip191: () -> Unit,
    onCaptureTransaction: (txHash: String?, coinbaseUuid: String?, note: String) -> Unit,
    onEvaluateGuardrails: (orderUsd: Double, slippageBps: Int, router: String, approved: Boolean) -> Unit,
    onGenerateNativeWallet: () -> Unit,
    onImportNativeWallet: (String) -> Unit,
    onRefreshNativeWallet: () -> Unit,
    onSendNativeTransfer: (String, Double) -> Unit,
    onDeployNativeContract: (String) -> Unit,
    onRunDiagnosticProbe: () -> Unit,
    onSyncUiToSdkAddress: () -> Unit,
    onClearEip6963Logs: () -> Unit,
    onLaunchCoinbaseWallet: () -> Unit,
    onOpenWeb3Tools: () -> Unit = {}
) {
    val context = LocalContext.current
    val chain = uiState.chain
    var captureHashInput by remember { mutableStateOf("") }
    var coinbaseUuidInput by remember { mutableStateOf("") }
    var captureNoteInput by remember { mutableStateOf("") }

    var orderUsdInput by remember { mutableStateOf("150") }
    var slippageInput by remember { mutableStateOf("50") }
    var routerInput by remember { mutableStateOf(AnikaConstants.GARCIA_CONTRACT_ADDRESS) }
    var humanApproved by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                SectionHeader(
                    title = "WEB3 DEVELOPER TOOLKIT",
                    subtitle = "ABI Calldata & eth_call Simulator, Live ERC-20 Inspector, Wei/Gwei/ETH, Keccak-256, EIP-191 Sign/Recover & Base Block Explorer"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onOpenWeb3Tools,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("btn_open_web3_tools_from_wallet")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Build,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("OPEN WEB3 DEVELOPER TOOLS", fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            NativeWeb3jWalletCard(
                session = chain.nativeWalletSession,
                onGenerate = onGenerateNativeWallet,
                onImport = onImportNativeWallet,
                onRefresh = onRefreshNativeWallet,
                onSendTransfer = onSendNativeTransfer,
                onDeployContract = onDeployNativeContract
            )
        }
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = "Coinbase Wallet Base Mainnet",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = " COINBASE WALLET · BASE 8453",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                StatusPill(
                    label = if (chain.coinbaseSessionAddress != null) {
                        "COINBASE SESSION LINKED"
                    } else {
                        "OPTION B NON-CUSTODIAL"
                    },
                    tone = if (chain.coinbaseSessionAddress != null) {
                        StatusTone.SUCCESS
                    } else {
                        StatusTone.VOLT
                    }
                )
                if (chain.coinbaseSessionAddress != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Connected: ${chain.coinbaseSessionAddress}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("coinbase_connected_address_text")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Non-custodial Coinbase Wallet connection & EIP-191 personal_sign identity verification. No private keys or seed phrases stored.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = chain.activeWalletAddress,
                    onValueChange = onAddressChanged,
                    label = { Text("Active Base Wallet Address") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_address_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                val matchingSnapshot = chain.walletSnapshot?.takeIf { snap ->
                    snap.address.equals(chain.activeWalletAddress.trim(), ignoreCase = true)
                }
                if (chain.isRefreshingWallet) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.padding(end = 10.dp))
                        Text("Querying Base Mainnet RPCs...", style = MaterialTheme.typography.bodyLarge)
                    }
                } else if (matchingSnapshot != null) {
                    Text(
                        text = "${matchingSnapshot.ethBalance.toPlainString()} ETH",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Wei: ${matchingSnapshot.weiBalance}\nNonce: ${matchingSnapshot.transactionCount} · Block #${matchingSnapshot.latestBlockNumber}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "RPC: ${matchingSnapshot.endpointUsed}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (chain.walletError != null) {
                    Text(
                        text = "RPC Error: ${chain.walletError}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        onLaunchCoinbaseWallet()
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(CoinbaseWalletLinks.buildCoinbaseDappDeepLink()))
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("connect_coinbase_wallet_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = "Open Coinbase Wallet",
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("CONNECT COINBASE WALLET")
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onGenerateEip191,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("eip191_challenge_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "EIP-191 Challenge",
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("EIP-191 Sign")
                    }
                    OutlinedButton(
                        onClick = onRefreshWalletAndContracts,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("refresh_wallet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh RPC",
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("Refresh")
                    }
                }
                chain.eip191Challenge?.let { msg ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            CoinbaseEip6963DiagnosticCard(
                diagnostic = chain.walletDiagnostic,
                onRunDiagnosticProbe = onRunDiagnosticProbe,
                onSyncUiToSdkAddress = onSyncUiToSdkAddress,
                onClearEventLogs = onClearEip6963Logs,
                onLaunchCoinbaseWallet = {
                    onLaunchCoinbaseWallet()
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(CoinbaseWalletLinks.buildCoinbaseDappDeepLink()))
                        )
                    }
                }
            )
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Code,
                            contentDescription = "Smart Contract Evaluator",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = " SMART CONTRACT EVALUATOR",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Live Base Mainnet (Chain 8453) bytecode, ETH balance, nonce, and Factory initcode gas estimation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = chain.customContractAddress,
                    onValueChange = onCustomContractChanged,
                    label = { Text("Inspect Contract Address (0x...)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_contract_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                ContractEvalBlock(
                    fallbackTitle = "Garcia Technology · Anika Inc",
                    fallbackAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
                    result = chain.garciaContract,
                    onOpenBaseScan = {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://basescan.org/address/${AnikaConstants.GARCIA_CONTRACT_ADDRESS}")
                            )
                        )
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
                ContractEvalBlock(
                    fallbackTitle = "EntryPoint v0.6.0",
                    fallbackAddress = AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS,
                    result = chain.entryPointContract,
                    onOpenBaseScan = {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://basescan.org/address/${AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS}")
                            )
                        )
                    }
                )
                if (!chain.customContractAddress.equals(AnikaConstants.GARCIA_CONTRACT_ADDRESS, ignoreCase = true) &&
                    chain.customContractResult != null
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    ContractEvalBlock(
                        fallbackTitle = "Custom Contract",
                        fallbackAddress = chain.customContractAddress,
                        result = chain.customContractResult,
                        onOpenBaseScan = {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://basescan.org/address/${chain.customContractAddress}")
                                )
                            )
                        }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                val preflight = chain.factoryPreflight
                Text(
                    text = "GUA FACTORY INITCODE PREFLIGHT",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (preflight != null) {
                    if (preflight.isReady) {
                        StatusPill(label = "DEPLOY READY · ${preflight.bytecodeBytes} BYTES", tone = StatusTone.SUCCESS)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Estimated Gas: ${preflight.estimatedGas} · Gas Price: ${preflight.gasPriceGwei.toPlainString()} Gwei\nEstimated Cost: ${preflight.estimatedFeeEth.toPlainString()} ETH",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        StatusPill(label = "PREFLIGHT CHECK FAILED", tone = StatusTone.ERROR)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = preflight.errorMessage ?: "Unable to estimate gas",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Text(
                        text = "Tap Evaluate Contracts below to run live eth_getCode & eth_estimateGas on Base Mainnet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRefreshWalletAndContracts,
                    enabled = !chain.isEvaluatingContracts,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("evaluate_contracts_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Evaluate Smart Contracts",
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(if (chain.isEvaluatingContracts) "EVALUATING ON BASE..." else "EVALUATE CONTRACTS ON BASE")
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(CoinbaseWalletLinks.buildProtocolBroadcastEip681()))
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("broadcast_protocol_wallet_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RocketLaunch,
                        contentDescription = "Broadcast Protocol TX via Wallet",
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("SIGN & BROADCAST IN WALLET")
                }
            }
        }

        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = "AgentWallet Guardrails",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = " AGENTWALLET GUARDRAILS",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Max \$250/trade · \$500/day · <=100 bps slippage · Router Allowlist · Mandatory Human-Approval Hold (${AgentWalletGuardrails.defaultConfig.coinbaseWalletMode})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = orderUsdInput,
                        onValueChange = { orderUsdInput = it },
                        label = { Text("Order USD") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("guardrail_order_input")
                    )
                    OutlinedTextField(
                        value = slippageInput,
                        onValueChange = { slippageInput = it },
                        label = { Text("Slippage bps") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("guardrail_slippage_input")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = routerInput,
                    onValueChange = { routerInput = it },
                    label = { Text("Target Router Address") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guardrail_router_input")
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = humanApproved,
                        onCheckedChange = { humanApproved = it },
                        modifier = Modifier.testTag("guardrail_approval_checkbox")
                    )
                    Text("Human-approval hold satisfied", style = MaterialTheme.typography.bodyLarge)
                }
                Button(
                    onClick = {
                        onEvaluateGuardrails(
                            orderUsdInput.toDoubleOrNull() ?: 0.0,
                            slippageInput.toIntOrNull() ?: 0,
                            routerInput,
                            humanApproved
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("evaluate_guardrail_button")
                ) {
                    Text("VALIDATE AGAINST GUARDRAILS")
                }
                chain.guardrailResult?.let { res ->
                    Spacer(modifier = Modifier.height(10.dp))
                    if (res.allowed) {
                        StatusPill(label = "GUARDRAIL PASS", tone = StatusTone.SUCCESS)
                    } else {
                        StatusPill(label = "GUARDRAIL BLOCKED", tone = StatusTone.ERROR)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = res.reasons.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        item {
            TerminalCard {
                Text(
                    text = "SEND-TIME TX CAPTURE & POLLING",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Persists send-time 0x txHash immediately in Room (separate from Coinbase UUIDs) and polls eth_getTransactionReceipt with backoff (2s, 4s, 8s, 15s, 30s).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = captureHashInput,
                    onValueChange = { captureHashInput = it },
                    label = { Text("Base Tx Hash (0x + 64 hex)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("capture_tx_hash_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = coinbaseUuidInput,
                    onValueChange = { coinbaseUuidInput = it },
                    label = { Text("Coinbase TX ID (UUID, kept separate)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("capture_coinbase_uuid_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = captureNoteInput,
                    onValueChange = { captureNoteInput = it },
                    label = { Text("Memo / Note (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("capture_note_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        onCaptureTransaction(
                            captureHashInput.ifBlank { null },
                            coinbaseUuidInput.ifBlank { null },
                            captureNoteInput
                        )
                        captureHashInput = ""
                        coinbaseUuidInput = ""
                        captureNoteInput = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("capture_tx_button")
                ) {
                    Text("CAPTURE & POLL RECEIPT")
                }
            }
        }

        item {
            SectionHeader(
                title = "Persisted Base Transactions",
                subtitle = "Live Room updates (PENDING -> CONFIRMED / REVERTED)"
            )
        }

        if (uiState.transactions.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "No captured transactions in Room yet.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(uiState.transactions, key = { it.id }) { tx ->
                TrackedTransactionRow(
                    tx = tx,
                    onOpenBasescan = {
                        val url = "https://basescan.org/tx/${tx.txHash}"
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun ContractEvalBlock(
    fallbackTitle: String,
    fallbackAddress: String,
    result: ContractInspectionResult?,
    onOpenBaseScan: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = result?.label ?: fallbackTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                label = when {
                    result == null -> "UNCHECKED"
                    result.isDeployed -> "DEPLOYED & RUNNING"
                    else -> "NO BYTECODE (0 B)"
                },
                tone = when {
                    result == null -> StatusTone.NEUTRAL
                    result.isDeployed -> StatusTone.SUCCESS
                    else -> StatusTone.WARNING
                }
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = result?.address ?: fallbackAddress,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        if (result != null) {
            Text(
                text = "Code Size: ${result.bytecodeBytes} bytes · Balance: ${result.ethBalance.toPlainString()} ETH · Nonce: ${result.nonce}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
            onClick = onOpenBaseScan,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Open contract on BaseScan",
                modifier = Modifier.padding(end = 6.dp)
            )
            Text("Inspect on BaseScan")
        }
    }
}

@Composable
private fun TrackedTransactionRow(
    tx: TrackedTransactionEntity,
    onOpenBasescan: () -> Unit
) {
    val tone = when (tx.status) {
        "CONFIRMED" -> StatusTone.SUCCESS
        "PENDING" -> StatusTone.WARNING
        else -> StatusTone.ERROR
    }
    TerminalCard(modifier = Modifier.testTag("tracked_tx_card_${tx.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(label = tx.status, tone = tone)
            Text(
                text = formatTimestamp(tx.createdAt),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "TxHash: ${tx.txHash}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (tx.coinbaseTxId != null) {
            Text(
                text = "Coinbase UUID: ${tx.coinbaseTxId}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "Chain ${tx.chainId} · Block: ${tx.receiptBlock?.toString() ?: "Pending"}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (tx.status != "HASH_MISSING") {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenBasescan,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("basescan_tx_link_${tx.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Open tx on BaseScan",
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text("https://basescan.org/tx/${tx.txHash.take(10)}...")
            }
        }
    }
}

@Composable
fun NativeWeb3jWalletCard(
    session: com.example.wallet.WalletSessionState,
    onGenerate: () -> Unit,
    onImport: (String) -> Unit,
    onRefresh: () -> Unit,
    onSendTransfer: (String, Double) -> Unit,
    onDeployContract: (String) -> Unit
) {
    var importKeyInput by remember { mutableStateOf("") }
    var transferToInput by remember { mutableStateOf("") }
    var transferAmountInput by remember { mutableStateOf("0.01") }
    var contractCodeInput by remember { mutableStateOf(AnikaConstants.FACTORY_INITCODE_BYTECODE) }

    TerminalCard(highlightBorder = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NATIVE WEB3J WALLET & SIGNER",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Base Mainnet (Chain 8453) · Local Private Key Management",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        StatusPill(
            label = if (session.hasPrivateKey) "ACTIVE PRIVATE KEY SIGNER" else "NO WALLET LOADED",
            tone = if (session.hasPrivateKey) StatusTone.SUCCESS else StatusTone.WARNING
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (session.hasPrivateKey) {
            Text(
                text = "Address: ${session.address}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Balance: ${session.ethBalance.toPlainString()} ETH (${session.weiBalance} Wei)\nNonce: ${session.nonce}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRefresh,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Refresh, contentDescription = "Refresh")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Refresh Balance")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Send Native ETH Transfer",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = transferToInput,
                onValueChange = { transferToInput = it },
                label = { Text("Recipient Address (0x...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = transferAmountInput,
                onValueChange = { transferAmountInput = it },
                label = { Text("Amount (ETH)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    val amt = transferAmountInput.toDoubleOrNull() ?: 0.0
                    if (transferToInput.isNotBlank() && amt > 0.0) {
                        onSendTransfer(transferToInput.trim(), amt)
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            ) {
                Icon(imageVector = Icons.Filled.Send, contentDescription = "Send ETH")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign & Broadcast ETH Transfer")
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Deploy Smart Contract on Base",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = contractCodeInput,
                onValueChange = { contractCodeInput = it },
                label = { Text("Initcode Bytecode (0x...)") },
                modifier = Modifier.fillMaxWidth().height(100.dp),
                maxLines = 4
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    if (contractCodeInput.isNotBlank()) {
                        onDeployContract(contractCodeInput.trim())
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                Icon(imageVector = Icons.Filled.RocketLaunch, contentDescription = "Deploy Contract")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Deploy Factory Contract via Signer")
            }
        } else {
            Text(
                text = "Generate a new cryptographic keypair or import an existing private key to sign transactions natively on Base Mainnet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onGenerate,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) {
                Icon(imageVector = Icons.Filled.VpnKey, contentDescription = "Generate Wallet")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate New Native Wallet")
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = importKeyInput,
                onValueChange = { importKeyInput = it },
                label = { Text("Import Private Key (Hex 64 chars)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    if (importKeyInput.isNotBlank()) {
                        onImport(importKeyInput.trim())
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Import Private Key")
            }
        }

        if (session.statusMessage != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = session.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (session.hasPrivateKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
        if (session.lastTxHash != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Last Tx: ${session.lastTxHash}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (session.deployedContractAddress != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Deployed Contract: ${session.deployedContractAddress}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
