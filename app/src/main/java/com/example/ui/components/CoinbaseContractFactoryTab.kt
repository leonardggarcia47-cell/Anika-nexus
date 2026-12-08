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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CdpContractKind
import com.example.domain.CdpDeploymentStatus
import com.example.domain.CdpTargetNetwork
import com.example.domain.CoinbaseContractFactoryEngine
import com.example.ui.CoinbaseFactoryUiActions
import com.example.ui.MainnetExecutionUiState
import com.example.util.DriveDocumentCategory

@Composable
fun CoinbaseContractFactoryTab(
    state: MainnetExecutionUiState,
    defaultWalletAddress: String,
    actions: CoinbaseFactoryUiActions,
    onOpenPortfolioTab: () -> Unit,
    onSaveReportToDrive: (String, DriveDocumentCategory, String) -> Unit
) {
    var workspace by rememberSaveable { mutableIntStateOf(0) }
    val workspaces = listOf(
        "A. Builder",
        "B. Token Gen",
        "C. NFT Studio",
        "D. Gasless Deploy",
        "E. Smart Wallet",
        "F. Paymaster",
        "G. Security Lab",
        "H. Explorer",
        "I. Registry",
        "J. History",
        "K. Treasury",
        "L. AI Assistant"
    )

    // Shared draft editor state across A, B, C, D, G
    var draftKindName by rememberSaveable { mutableStateOf(CdpContractKind.ERC721_NFT.name) }
    var draftName by rememberSaveable { mutableStateOf("AnikaOceanPearlDeed") }
    var draftSymbol by rememberSaveable { mutableStateOf("OAFPRL") }
    var draftMaxSupply by rememberSaveable { mutableStateOf("1000000") }
    var draftRoyaltyBps by rememberSaveable { mutableStateOf("500") }
    var draftNetworkName by rememberSaveable { mutableStateOf(CdpTargetNetwork.BASE_SEPOLIA.name) }
    var draftLinkedAssetId by rememberSaveable { mutableStateOf<String?>(null) }
    var draftSource by rememberSaveable {
        mutableStateOf(
            CoinbaseContractFactoryEngine.generateSoliditySource(
                kind = CdpContractKind.ERC721_NFT,
                contractName = "AnikaOceanPearlDeed",
                symbol = "OAFPRL",
                ownerWallet = defaultWalletAddress
            )
        )
    }

    val draftKind = runCatching { CdpContractKind.valueOf(draftKindName) }.getOrDefault(CdpContractKind.ERC721_NFT)
    val draftNetwork = runCatching { CdpTargetNetwork.valueOf(draftNetworkName) }.getOrDefault(CdpTargetNetwork.BASE_SEPOLIA)
    val cfg = state.cdpFactoryConfig
    val confirmedCount = state.cdpDeployments.count {
        it.status == CdpDeploymentStatus.DEPLOYED_CONFIRMED || it.status == CdpDeploymentStatus.VERIFIED_BASESCAN
    }
    val totalUserGas = state.cdpDeployments.sumOf { it.userGasExpenseUsd }
    val totalSponsorGas = state.cdpDeployments.sumOf { it.sponsorGasExpenseUsd }
    val linkedAsset = remember(state.portfolioAssets, draftLinkedAssetId) {
        state.portfolioAssets.firstOrNull { it.digitalIdentityId == draftLinkedAssetId }
    }

    fun regenerateSource(kind: CdpContractKind, name: String, sym: String, supply: String, bpsStr: String) {
        draftKindName = kind.name
        draftName = name
        draftSymbol = sym
        draftMaxSupply = supply
        draftRoyaltyBps = bpsStr
        draftSource = CoinbaseContractFactoryEngine.generateSoliditySource(
            kind = kind,
            contractName = name,
            symbol = sym,
            ownerWallet = defaultWalletAddress,
            maxSupply = supply,
            royaltyBps = bpsStr.toIntOrNull() ?: 500,
            linkedDigitalIdentityId = linkedAsset?.digitalIdentityId.orEmpty(),
            linkedSerialNumber = linkedAsset?.identitySpec?.serialNumber.orEmpty()
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tab_content_cdp_factory"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = stringResource(R.string.cdp_factory_title),
                subtitle = stringResource(R.string.cdp_factory_subtitle)
            )
        }

        // Honest Status + Gas Sponsorship Distinction Banner
        item {
            TerminalCard(highlightBorder = !cfg.emergencyPauseActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = cfg.liveStatusLabel().uppercase(),
                        tone = StatusTone.WARNING,
                        modifier = Modifier.weight(1f, fill = false).testTag("pill_cdp_live_status")
                    )
                    if (cfg.emergencyPauseActive) {
                        StatusPill(label = "PAUSED", tone = StatusTone.ERROR)
                    } else {
                        StatusPill(label = "ERC-4337 v0.7", tone = StatusTone.VOLT)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = CoinbaseContractFactoryEngine.GAS_SPONSORSHIP_DISTINCTION,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetricTile("USER GAS", formatUsd(totalUserGas), modifier = Modifier.weight(1f), valueColor = MaterialTheme.colorScheme.primary)
                    MetricTile("SPONSOR GAS", formatUsd(totalSponsorGas), modifier = Modifier.weight(1f))
                    MetricTile("CREDITS", formatUsd(cfg.remainingCreditsUsd), modifier = Modifier.weight(1f))
                    MetricTile("CONFIRMED", confirmedCount.toString(), modifier = Modifier.weight(1f))
                }
            }
        }

        state.cdpStatusMessage?.let { msg ->
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss CDP status")
                        }
                    }
                }
            }
        }
        state.cdpErrorMessage?.let { err ->
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss CDP error")
                        }
                    }
                }
            }
        }

        // 12 Toolbox Workspaces Selector (A–L)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                workspaces.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = workspace == idx,
                        onClick = { workspace = idx },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_cdp_ws_$idx")
                    )
                }
            }
        }

        when (workspace) {
            // A. Contract Builder
            0 -> item {
                TerminalCard {
                    Text("A. CONTRACT BUILDER & CUSTOM SOLIDITY EDITOR", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CdpContractKind.entries.forEach { k ->
                            FilterChip(
                                selected = draftKind == k,
                                onClick = { regenerateSource(k, draftName, draftSymbol, draftMaxSupply, draftRoyaltyBps) },
                                label = { Text(k.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = draftName, onValueChange = { draftName = it }, label = { Text("Contract Name") }, singleLine = true, modifier = Modifier.weight(1.4f))
                        OutlinedTextField(value = draftSymbol, onValueChange = { draftSymbol = it }, label = { Text("Symbol") }, singleLine = true, modifier = Modifier.weight(0.8f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("OpenZeppelin refs: ${draftKind.defaultOpenZeppelinImports.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = draftSource,
                        onValueChange = { draftSource = it },
                        label = { Text("Solidity ^0.8.23 Source") },
                        minLines = 8,
                        maxLines = 14,
                        textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth().testTag("input_cdp_solidity_source")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { regenerateSource(draftKind, draftName, draftSymbol, draftMaxSupply, draftRoyaltyBps) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Regenerate") }
                        Button(
                            onClick = {
                                actions.onRunSecurityLab(draftName, draftKind, draftSource, draftRoyaltyBps.toIntOrNull() ?: 500)
                                workspace = 6
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_cdp_analyze_draft")
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Security Lab")
                        }
                    }
                }
            }

            // B. Token Generator
            1 -> item {
                TerminalCard {
                    Text("B. ERC-20 & FRACTIONAL TOKEN GENERATOR", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Text("Generate capped, Ownable, Pausable OpenZeppelin ERC-20 or fractional participation token contracts.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = draftName, onValueChange = { draftName = it }, label = { Text("Token Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = draftSymbol, onValueChange = { draftSymbol = it }, label = { Text("Ticker Symbol") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = draftMaxSupply, onValueChange = { draftMaxSupply = it }, label = { Text("Max Supply") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                regenerateSource(CdpContractKind.ERC20_TOKEN, draftName, draftSymbol, draftMaxSupply, "0")
                                workspace = 3
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Build ERC-20") }
                        OutlinedButton(
                            onClick = {
                                regenerateSource(CdpContractKind.FRACTIONAL_OWNERSHIP, draftName, draftSymbol, draftMaxSupply, "0")
                                workspace = 3
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Fractional Vault") }
                    }
                }
            }

            // C. NFT Studio (linked 1:1:1 with Universal Asset Portfolio)
            2 -> item {
                TerminalCard {
                    Text("C. NFT STUDIO (1:1:1 PORTFOLIO LINKED)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Text(CoinbaseContractFactoryEngine.LEGAL_TITLE_NOTICE, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(8.dp))
                    Text("Link Universal Asset Portfolio Record (${state.portfolioAssets.size} available):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = draftLinkedAssetId == null,
                            onClick = { draftLinkedAssetId = null },
                            label = { Text("Collection (Unbound)") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        state.portfolioAssets.forEach { a ->
                            FilterChip(
                                selected = draftLinkedAssetId == a.digitalIdentityId,
                                onClick = { draftLinkedAssetId = a.digitalIdentityId },
                                label = { Text("${a.identitySpec.serialNumber} (${a.assetClass.code})") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    if (state.portfolioAssets.isEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = onOpenPortfolioTab, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Register Pearl / Asset in Portfolio")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = draftName, onValueChange = { draftName = it }, label = { Text("NFT Contract Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = draftSymbol, onValueChange = { draftSymbol = it }, label = { Text("Symbol") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = draftRoyaltyBps, onValueChange = { draftRoyaltyBps = it }, label = { Text("EIP-2981 bps (<=2500)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                regenerateSource(CdpContractKind.ASSET_PROVENANCE_REGISTRY, draftName, draftSymbol, "1", draftRoyaltyBps)
                                workspace = 3
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("1:1:1 Asset NFT") }
                        OutlinedButton(
                            onClick = {
                                regenerateSource(CdpContractKind.ERC1155_MULTI, draftName, draftSymbol, draftMaxSupply, draftRoyaltyBps)
                                workspace = 3
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("ERC-1155 Multi") }
                    }
                }
            }

            // D. Gasless Deployment Center (12-Step Pipeline)
            3 -> item {
                GaslessDeploymentCenterCard(
                    state = state,
                    draftKind = draftKind,
                    draftName = draftName,
                    draftSymbol = draftSymbol,
                    draftSource = draftSource,
                    draftRoyaltyBps = draftRoyaltyBps.toIntOrNull() ?: 500,
                    draftNetwork = draftNetwork,
                    linkedAssetId = draftLinkedAssetId,
                    defaultWallet = defaultWalletAddress,
                    onSelectNetwork = { draftNetworkName = it.name },
                    actions = actions
                )
            }

            // E. Coinbase Smart Wallet
            4 -> item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Wallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("E. COINBASE SMART WALLET & ERC-4337", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Owner Wallet: $defaultWalletAddress", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    Text("EntryPoint v0.7: ${cfg.entryPointAddress}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("CREATE2 Factory: ${cfg.create2FactoryAddress}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(CoinbaseContractFactoryEngine.CREATE2_INFRA_COST_NOTE, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(6.dp))
                    Text(CoinbaseContractFactoryEngine.CDP_BOUNDARY_NOTICE, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { actions.onSimulateCdpRpc("cdp_createSmartWallet", draftNetwork) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Simulate Smart Account") }
                        OutlinedButton(
                            onClick = { actions.onSimulateCdpRpc("eth_estimateUserOperationGas", draftNetwork) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Estimate UserOp") }
                    }
                    state.cdpRpcLogs.firstOrNull()?.let { latest ->
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(6.dp))
                        Text("Latest Simulated RPC (${latest.rpcMethod}):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(latest.responseJson.take(700), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // F. Paymaster Control Center
            5 -> item {
                PaymasterControlCenterCard(state = state, actions = actions, draftNetwork = draftNetwork)
            }

            // G–L in companion file for modularity
            6 -> item {
                CdpSecurityLabPanel(
                    state = state,
                    draftName = draftName,
                    draftKind = draftKind,
                    draftSource = draftSource,
                    royaltyBps = draftRoyaltyBps.toIntOrNull() ?: 500,
                    actions = actions
                )
            }
            7 -> item {
                CdpBaseExplorerPanel(state = state, draftNetwork = draftNetwork, actions = actions)
            }
            8 -> item {
                CdpContractRegistryPanel(state = state, actions = actions, onSaveReportToDrive = onSaveReportToDrive)
            }
            9 -> item {
                CdpDeploymentHistoryPanel(state = state)
            }
            10 -> item {
                CdpTreasuryAndRoyaltyPanel(
                    state = state,
                    onGenerateTreasury = {
                        regenerateSource(CdpContractKind.TREASURY_PAYMENT, "AnikaPolicyTreasury", "ANKT", "0", "0")
                        workspace = 0
                    },
                    onGenerateRoyalty = {
                        regenerateSource(CdpContractKind.ROYALTY_SPLITTER, "AnikaRoyaltySplitter", "ANKR", "0", draftRoyaltyBps)
                        workspace = 0
                    },
                    onGenerateVault = {
                        regenerateSource(CdpContractKind.STAKING_LIQUIDITY_VAULT, "AnikaLiquidityVault", "ANKV", "0", "0")
                        workspace = 0
                    }
                )
            }
            11 -> item {
                CdpAiAssistantPanel(
                    state = state,
                    draftName = draftName,
                    draftKind = draftKind,
                    actions = actions
                )
            }
        }
    }
}

@Composable
private fun GaslessDeploymentCenterCard(
    state: MainnetExecutionUiState,
    draftKind: CdpContractKind,
    draftName: String,
    draftSymbol: String,
    draftSource: String,
    draftRoyaltyBps: Int,
    draftNetwork: CdpTargetNetwork,
    linkedAssetId: String?,
    defaultWallet: String,
    onSelectNetwork: (CdpTargetNetwork) -> Unit,
    actions: CoinbaseFactoryUiActions
) {
    var gasPriceGwei by rememberSaveable { mutableStateOf("0.05") }
    var founderApproved by rememberSaveable { mutableStateOf(false) }
    var walletSigRef by rememberSaveable { mutableStateOf("") }
    var runInSandbox by rememberSaveable { mutableStateOf(true) }

    val gasEval = remember(state.cdpFactoryConfig, draftKind, gasPriceGwei) {
        CoinbaseContractFactoryEngine.evaluateGasSponsorship(
            config = state.cdpFactoryConfig,
            kind = draftKind,
            securityPassed = true,
            gasPriceGwei = gasPriceGwei.toDoubleOrNull() ?: 0.05
        )
    }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("D. GASLESS DEPLOYMENT CENTER (12-STEP)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CdpTargetNetwork.entries.forEach { net ->
                FilterChip(
                    selected = draftNetwork == net,
                    onClick = { onSelectNetwork(net) },
                    label = { Text(net.shortLabel) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Draft: $draftName ($draftSymbol) · ${draftKind.standard}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        if (linkedAssetId != null) {
            Text("Linked 1:1:1 Identity: $linkedAssetId (no auto legal title transfer)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = gasPriceGwei,
            onValueChange = { gasPriceGwei = it },
            label = { Text("Estimated Gas Price (gwei)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        StatusPill(label = gasEval.mode.label.uppercase(), tone = if (gasEval.eligible) StatusTone.SUCCESS else StatusTone.WARNING)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "User Gas: ${formatUsd(gasEval.userGasExpenseUsd)} · Sponsor Gas: ${formatUsd(gasEval.sponsorGasExpenseUsd)} · Remaining Credits: ${formatUsd(gasEval.remainingCreditsAfterUsd)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(gasEval.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = founderApproved, onCheckedChange = { founderApproved = it }, modifier = Modifier.testTag("chk_cdp_founder_approve"))
            Text("Step 7: Founder Admin approval (MFA: ${if (state.mfaVerified) "VERIFIED" else "OFF — toggle in AI Lab"})", style = MaterialTheme.typography.labelSmall)
        }
        OutlinedTextField(
            value = walletSigRef,
            onValueChange = { walletSigRef = it },
            label = { Text("Step 8: Owner Wallet Signature / Hardware Auth Ref *") },
            placeholder = { Text("sig_owner_authorized_base") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("input_cdp_wallet_sig")
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Run in Simulated CDP Sandbox (safe)", style = MaterialTheme.typography.labelSmall)
            Switch(checked = runInSandbox, onCheckedChange = { runInSandbox = it })
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                actions.onStageTwelveStepDeployment(
                    draftName, draftSymbol, draftKind, draftNetwork, draftSource, defaultWallet,
                    draftRoyaltyBps, gasPriceGwei.toDoubleOrNull() ?: 0.05, founderApproved, walletSigRef, linkedAssetId, runInSandbox
                )
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_cdp_stage_deploy")
        ) { Text(if (runInSandbox) "Run 12-Step Sponsored Simulation" else "Stage Live Sponsored UserOp") }

        state.cdpDeployments.firstOrNull()?.let { latest ->
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text("Latest Pipeline (${latest.deploymentId} · ${latest.status.label}):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            latest.pipelineSteps.forEach { st ->
                Text(
                    text = "${st.stepNumber}. ${if (st.completed) "[OK]" else "[..]"} ${st.title} — ${st.statusNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (st.completed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PaymasterControlCenterCard(
    state: MainnetExecutionUiState,
    actions: CoinbaseFactoryUiActions,
    draftNetwork: CdpTargetNetwork
) {
    val cfg = state.cdpFactoryConfig
    var projectId by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.cdpProjectId) }
    var bundlerUrl by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.bundlerRpcUrl) }
    var paymasterUrl by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.paymasterRpcUrl) }
    var budgetUsd by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.sponsorshipBudgetUsd.toString()) }
    var perTxCapUsd by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.perTxMaxSponsorGasUsd.toString()) }
    var autoFallback by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.autoFallbackToUserPays) }
    var cdpKeyInput by rememberSaveable { mutableStateOf("") }
    var baseScanKeyInput by rememberSaveable { mutableStateOf("") }

    TerminalCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("F. PAYMASTER CONTROL CENTER", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            OutlinedButton(
                onClick = { actions.onToggleEmergencyPause(!cfg.emergencyPauseActive) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_cdp_emergency_pause")
            ) {
                Icon(Icons.Filled.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (cfg.emergencyPauseActive) "Resume" else "Pause")
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("API keys are sealed in Android Keystore (cdp_api_key.enc) separate from JSON snapshots. Leave blank until CDP access is active.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = projectId, onValueChange = { projectId = it }, label = { Text("CDP Project ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = bundlerUrl, onValueChange = { bundlerUrl = it }, label = { Text("Bundler RPC URL (HTTPS only)") }, placeholder = { Text("https://api.developer.coinbase.com/rpc/v1/base/...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = paymasterUrl, onValueChange = { paymasterUrl = it }, label = { Text("Paymaster RPC URL (HTTPS only)") }, placeholder = { Text("https://api.developer.coinbase.com/rpc/v1/base/...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = budgetUsd, onValueChange = { budgetUsd = it }, label = { Text("Sponsor Budget ($)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = perTxCapUsd, onValueChange = { perTxCapUsd = it }, label = { Text("Per-Tx Max ($)") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(
                value = cdpKeyInput,
                onValueChange = { cdpKeyInput = it },
                label = { Text(if (cfg.hasSealedCdpApiKey) "CDP API Key (sealed — enter to rotate)" else "CDP API Key (min 16 chars, optional)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = baseScanKeyInput,
                onValueChange = { baseScanKeyInput = it },
                label = { Text(if (cfg.hasSealedBaseScanKey) "BaseScan Key (sealed — rotate)" else "BaseScan API Key (optional)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Auto-fallback to user-pays gas if sponsor unavailable", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                Switch(checked = autoFallback, onCheckedChange = { autoFallback = it })
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    actions.onSavePaymasterConfig(
                        projectId, bundlerUrl, paymasterUrl,
                        budgetUsd.toDoubleOrNull() ?: 250.0,
                        perTxCapUsd.toDoubleOrNull() ?: 25.0,
                        autoFallback, cdpKeyInput, baseScanKeyInput
                    )
                    cdpKeyInput = ""; baseScanKeyInput = ""
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_cdp_save_config")
            ) { Text("Save Config") }
            if (cfg.hasSealedCdpApiKey) {
                OutlinedButton(onClick = actions.onClearCdpApiKey, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Clear CDP API Key", modifier = Modifier.size(16.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { actions.onSimulateCdpRpc("pm_getPaymasterStubData", draftNetwork) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Test Stub RPC")
            }
            OutlinedButton(
                onClick = actions.onProbeLiveCdpBundler,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Probe Live CDP") }
        }
    }
}
